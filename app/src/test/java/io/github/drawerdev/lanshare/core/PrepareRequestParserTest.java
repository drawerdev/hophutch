// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.io.IOException;

public class PrepareRequestParserTest {

    @Test
    public void testPocketHopTwoFiles() throws IOException {
        PrepareRequestParser.Result r = PrepareRequestParser.parsePocketHop(
                "{\"alias\":\"Phone\",\"files\":[{\"name\":\"a.txt\",\"size\":12,\"mimeType\":\"text/plain\"},"
                + "{\"name\":\"b.bin\",\"size\":34}]}");
        Assert.assertEquals("Phone", r.alias);
        Assert.assertEquals(2, r.files.size());
        Assert.assertEquals("a.txt", r.files.get(0).name);
        Assert.assertEquals(12L, r.files.get(0).size);
        Assert.assertEquals("text/plain", r.files.get(0).mimeType);
        Assert.assertEquals("b.bin", r.files.get(1).name);
        Assert.assertEquals(34L, r.files.get(1).size);
        Assert.assertEquals("application/octet-stream", r.files.get(1).mimeType);
    }

    @Test
    public void testPocketHopNoFiles() throws IOException {
        PrepareRequestParser.Result r = PrepareRequestParser.parsePocketHop("{}");
        Assert.assertEquals("Remote Device", r.alias);
        Assert.assertEquals(0, r.files.size());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testPocketHopFilesString() throws IOException {
        PrepareRequestParser.parsePocketHop("{\"files\":\"oops\"}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testPocketHopFilesNumber() throws IOException {
        PrepareRequestParser.parsePocketHop("{\"files\":5}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testPocketHopElementString() throws IOException {
        PrepareRequestParser.parsePocketHop("{\"files\":[\"a.txt\"]}");
    }

    @Test
    public void testPocketHopSizeAsString() throws IOException {
        PrepareRequestParser.Result r = PrepareRequestParser.parsePocketHop(
                "{\"files\":[{\"name\":\"a\",\"size\":\"99\"}]}");
        Assert.assertEquals(99L, r.files.get(0).size);
    }

    @Test
    public void testPocketHopNameSanitized() throws IOException {
        PrepareRequestParser.Result r = PrepareRequestParser.parsePocketHop(
                "{\"files\":[{\"name\":\"../../etc/passwd\"}]}");
        Assert.assertEquals("passwd", r.files.get(0).name);
    }

    @Test
    public void testLocalSendNormal() throws IOException {
        PrepareRequestParser.Result r = PrepareRequestParser.parseLocalSend(
                "{\"info\":{\"alias\":\"Laptop\"},\"files\":{\"id1\":{\"fileName\":\"x.png\",\"size\":5,\"fileType\":\"image/png\"},"
                + "\"id2\":{\"fileName\":\"y.txt\"}}}");
        Assert.assertEquals("Laptop", r.alias);
        Assert.assertEquals(2, r.files.size());
        Assert.assertEquals("id1", r.files.get(0).id);
        Assert.assertEquals("x.png", r.files.get(0).name);
        Assert.assertEquals(5L, r.files.get(0).size);
        Assert.assertEquals("image/png", r.files.get(0).mimeType);
        Assert.assertEquals("id2", r.files.get(1).id);
        Assert.assertEquals("application/octet-stream", r.files.get(1).mimeType);
    }

    @Test
    public void testLocalSendNoInfo() throws IOException {
        PrepareRequestParser.Result r = PrepareRequestParser.parseLocalSend("{\"files\":{}}");
        Assert.assertEquals("LocalSend Peer", r.alias);
        Assert.assertEquals(0, r.files.size());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testLocalSendFilesArray() throws IOException {
        PrepareRequestParser.parseLocalSend("{\"files\":[]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testLocalSendValueString() throws IOException {
        PrepareRequestParser.parseLocalSend("{\"files\":{\"id1\":\"x\"}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void testLocalSendValueNull() throws IOException {
        PrepareRequestParser.parseLocalSend("{\"files\":{\"id1\":null}}");
    }

    @Test(expected = JsonMini.JsonSyntaxException.class)
    public void testSyntaxError() throws IOException {
        PrepareRequestParser.parsePocketHop("{not json");
    }

    @Test(expected = JsonMini.JsonSyntaxException.class)
    public void testLocalSendSyntaxError() throws IOException {
        PrepareRequestParser.parseLocalSend("{\"files\":");
    }
}
