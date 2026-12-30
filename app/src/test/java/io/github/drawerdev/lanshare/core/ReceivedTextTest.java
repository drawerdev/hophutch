// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.junit.Assert;
import org.junit.Test;

public class ReceivedTextTest {

    @Test
    public void textFileNeedsNameTypeAndSize() {
        Assert.assertTrue(ReceivedText.isTextFile("shared_text.txt", "text/plain", 1));
        Assert.assertTrue(ReceivedText.isTextFile("shared_text.txt", "text/plain", 262144));
        Assert.assertFalse(ReceivedText.isTextFile("notes.txt", "text/plain", 5));
        Assert.assertFalse(ReceivedText.isTextFile("shared_text.txt", "text/html", 5));
        Assert.assertFalse(ReceivedText.isTextFile("shared_text.txt", "text/plain", 0));
        Assert.assertFalse(ReceivedText.isTextFile("shared_text.txt", "text/plain", 262145));
    }

    @Test
    public void readingStopsAboveTheLimit() throws IOException {
        Assert.assertEquals(262144, ReceivedText.read(new ByteArrayInputStream(new byte[262144])).length);
        Assert.assertNull(ReceivedText.read(new ByteArrayInputStream(new byte[262145])));
    }

    @Test
    public void wholeHttpAndHttpsAddressesAreLinks() {
        Assert.assertEquals("http://example.com", ReceivedText.url("http://example.com"));
        Assert.assertEquals("https://example.com/a?b=1#c", ReceivedText.url("https://example.com/a?b=1#c"));
        Assert.assertEquals("https://Example.com/A", ReceivedText.url("HTTPS://Example.com/A"));
        Assert.assertEquals("http://192.168.1.5:8080/", ReceivedText.url("  http://192.168.1.5:8080/ \r\n"));
        Assert.assertEquals("http://[::1]:80/", ReceivedText.url("http://[::1]:80/"));
    }

    @Test
    public void everythingElseIsNotALink() {
        String[] texts = {
            null, "", "hello", "example.com", "see http://example.com",
            "http://exa mple.com", "http://example.com/a\nb", "http://example.com/\u0007a",
            "http://example.com/\u3000a", "javascript:alert(1)", "javascript://x/%0Aalert(1)",
            "file:///sdcard/a", "intent://scan/#Intent;end", "ftp://example.com",
            "http://", "http:///path", "http://:80/", "http://user@/", "http:example.com",
            "http://a.example http://b.example", "http://a.example\nhttp://b.example",
            "http://example.com/\u202egpj.exe", "http://exa\u200fmple.com",
        };
        for (int i = 0; i < texts.length; i++) {
            Assert.assertNull(texts[i], ReceivedText.url(texts[i]));
        }
    }
}
