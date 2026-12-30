// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class TextExchangeTest {

    private static final class FakeClipboard implements TextExchange.Clipboard {
        String content = "device clipboard";
        int reads;

        @Override
        public String read() {
            reads++;
            return content;
        }
    }

    private static final class FakeAsker implements TextExchange.Asker {
        final ConsentQueue.Result answer;
        int asks;
        String alias;
        String text;

        FakeAsker(ConsentQueue.Result answer) {
            this.answer = answer;
        }

        @Override
        public ConsentQueue.Result ask(String alias, String text) {
            asks++;
            this.alias = alias;
            this.text = text;
            return answer;
        }
    }

    @Test
    public void approvalAnswersOk() {
        FakeAsker asker = new FakeAsker(ConsentQueue.Result.APPROVED);
        TextExchange.Reply r = TextExchange.receive("hello", asker);
        Assert.assertEquals(1, asker.asks);
        Assert.assertEquals(200, r.status);
        Assert.assertEquals("{\"success\":true}", r.json);
    }

    @Test
    public void declineTimeoutAndBusyAreRefused() {
        Object[][] cases = {
            {ConsentQueue.Result.DECLINED, 403, "declined"},
            {ConsentQueue.Result.TIMED_OUT, 403, "timeout"},
            {ConsentQueue.Result.BUSY, 429, "busy"},
        };
        for (int i = 0; i < cases.length; i++) {
            FakeAsker asker = new FakeAsker((ConsentQueue.Result) cases[i][0]);
            TextExchange.Reply r = TextExchange.receive("hello", asker);
            Assert.assertEquals(((Integer) cases[i][1]).intValue(), r.status);
            Assert.assertEquals("{\"success\":false,\"result\":\"" + cases[i][2] + "\"}", r.json);
        }
    }

    @Test
    public void nullAskerIsTreatedAsDeclined() {
        TextExchange.Reply r = TextExchange.receive("hello", null);
        Assert.assertEquals(403, r.status);
        Assert.assertEquals("{\"success\":false,\"result\":\"declined\"}", r.json);
    }

    @Test
    public void emptyTextIsRejectedWithoutAsking() {
        FakeAsker asker = new FakeAsker(ConsentQueue.Result.APPROVED);
        String[] bodies = {"", null, "{\"text\":\"\"}"};
        for (int i = 0; i < bodies.length; i++) {
            TextExchange.Reply r = TextExchange.receive(bodies[i], asker);
            Assert.assertEquals(400, r.status);
            Assert.assertEquals("{\"success\":false,\"error\":\"Empty text\"}", r.json);
        }
        Assert.assertEquals(0, asker.asks);
    }

    @Test
    public void jsonBodyGivesTextAndAlias() {
        FakeAsker asker = new FakeAsker(ConsentQueue.Result.APPROVED);
        TextExchange.receive("{\"alias\":\"Laptop\",\"text\":\"line1\\nline2\"}", asker);
        Assert.assertEquals("Laptop", asker.alias);
        Assert.assertEquals("line1\nline2", asker.text);
    }

    @Test
    public void jsonWithoutAliasUsesTheDefaultName() {
        FakeAsker asker = new FakeAsker(ConsentQueue.Result.APPROVED);
        TextExchange.receive("{\"text\":\"hi\"}", asker);
        Assert.assertEquals("Remote Device", asker.alias);
        Assert.assertEquals("hi", asker.text);
    }

    @Test
    public void plainTextAndNonStringTextAreTakenAsTheWholeBody() {
        FakeAsker asker = new FakeAsker(ConsentQueue.Result.APPROVED);
        TextExchange.receive("just some text", asker);
        Assert.assertEquals("just some text", asker.text);
        Assert.assertEquals("Remote Device", asker.alias);

        TextExchange.receive("{\"text\":5}", asker);
        Assert.assertEquals("{\"text\":5}", asker.text);
    }

    @Test
    public void pinOffNeverReadsTheDeviceClipboard() {
        FakeClipboard cb = new FakeClipboard();
        Assert.assertEquals("shared in app", TextExchange.textForClients(false, cb, "shared in app"));
        Assert.assertEquals("", TextExchange.textForClients(false, cb, ""));
        Assert.assertEquals(0, cb.reads);
    }

    @Test
    public void pinOnReturnsTheDeviceClipboard() {
        FakeClipboard cb = new FakeClipboard();
        Assert.assertEquals("device clipboard", TextExchange.textForClients(true, cb, "shared in app"));
        Assert.assertEquals(1, cb.reads);
        cb.content = null;
        Assert.assertEquals("", TextExchange.textForClients(true, cb, "x"));
    }

    @Test
    public void oneLineTurnsLineBreaksAndControlsIntoSpaces() {
        Assert.assertEquals("a b  c d", TextExchange.oneLine("a\nb\r\nc\u0007d", 100));
        Assert.assertEquals("a  b", TextExchange.oneLine("a\r\nb", 100));
        Assert.assertEquals("hello", TextExchange.oneLine("  hello \n", 100));
        Assert.assertEquals("", TextExchange.oneLine(null, 10));
    }

    @Test
    public void oneLineDropsBidiControls() {
        Assert.assertEquals("abc", TextExchange.oneLine("\u202aa\u202eb\u2066c\u2069\u200e\u200f", 100));
        Assert.assertEquals("abc", TextExchange.oneLine("\u202eabc", 100));
    }

    @Test
    public void oneLineCutsLongTextWithAnEllipsis() {
        Assert.assertEquals("abcde\u2026", TextExchange.oneLine("abcdefghij", 5));
        Assert.assertEquals("abcde", TextExchange.oneLine("abcde", 5));
    }

    @Test
    public void oneLineDoesNotSplitASurrogatePair() {
        String pair = new String(Character.toChars(0x1F600));
        String s = "a" + pair + pair + "b";
        // A cut at 2 chars would fall between the two halves of the first emoji.
        Assert.assertEquals("a\u2026", TextExchange.oneLine(s, 2));
        Assert.assertEquals("a" + pair + "\u2026", TextExchange.oneLine(s, 3));
    }

    @Test
    public void previewKeepsLineBreaksButCleansTheRest() {
        Assert.assertEquals("a\nb\nc", TextExchange.preview("a\r\nb\rc", 100));
        Assert.assertEquals("a b", TextExchange.preview("a\u0007b", 100));
        Assert.assertEquals("ab", TextExchange.preview("a\u202eb", 100));
        Assert.assertEquals("a\n\nb", TextExchange.preview("a\n\nb", 100));
    }

    @Test
    public void previewCutsAndKeepsSurrogatesWhole() {
        Assert.assertEquals("abc\u2026", TextExchange.preview("abcdef", 3));
        String pair = new String(Character.toChars(0x1F600));
        Assert.assertEquals(pair + "\u2026", TextExchange.preview(pair + pair, 2));
        String s = "a" + pair + "b";
        Assert.assertEquals("a\u2026", TextExchange.preview(s, 2));
        Assert.assertEquals(s, TextExchange.preview(s, 4));
    }
}
