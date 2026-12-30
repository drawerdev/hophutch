// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MultipartStreamParserTest {

    @Test
    public void testParseMultipartStream() throws IOException {
        String boundary = "----WebKitFormBoundary7MA4YWxkTrZu0gW";
        String body = "--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"title\"\r\n\r\n" +
                "PocketHop Test Title\r\n" +
                "--" + boundary + "\r\n" +
                "Content-Disposition: form-data; name=\"file\"; filename=\"hello.txt\"\r\n" +
                "Content-Type: text/plain\r\n\r\n" +
                "Hello world from multipart parser!\r\n" +
                "--" + boundary + "--\r\n";

        byte[] inputBytes = Utf8.encode(body);
        ByteArrayInputStream bais = new ByteArrayInputStream(inputBytes);

        final Map<String, ByteArrayOutputStream> partBodies = new HashMap<String, ByteArrayOutputStream>();
        final List<String> partNames = new ArrayList<String>();
        final Map<String, String> partFilenames = new HashMap<String, String>();

        MultipartStreamParser parser = new MultipartStreamParser(4096);
        parser.parse(bais, boundary, new MultipartStreamParser.PartCallback() {
            @Override
            public OutputStream onPartStart(String name, String filename, String contentType) {
                partNames.add(name);
                if (filename != null) {
                    partFilenames.put(name, filename);
                }
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                partBodies.put(name, baos);
                return baos;
            }

            @Override
            public void onPartEnd(String name, String filename, long bytesWritten) {
                Assert.assertEquals(partBodies.get(name).size(), bytesWritten);
            }
        });

        Assert.assertEquals(2, partNames.size());
        Assert.assertEquals("PocketHop Test Title", Utf8.decode(partBodies.get("title").toByteArray()));
        Assert.assertEquals("hello.txt", partFilenames.get("file"));
        Assert.assertEquals("Hello world from multipart parser!", Utf8.decode(partBodies.get("file").toByteArray()));
    }

    @Test
    public void testLargePayloadCrossingSmallBuffer() throws IOException {
        String boundary = "Boundary12345";
        // Create 32KB of data
        byte[] largeData = new byte[32768];
        for (int i = 0; i < largeData.length; i++) {
            largeData[i] = (byte) ('A' + (i % 26));
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        baos.write(Utf8.encode("--" + boundary + "\r\n"));
        baos.write(Utf8.encode("Content-Disposition: form-data; name=\"largeFile\"; filename=\"big.bin\"\r\n"));
        baos.write(Utf8.encode("Content-Type: application/octet-stream\r\n\r\n"));
        baos.write(largeData);
        baos.write(Utf8.encode("\r\n--" + boundary + "--\r\n"));

        ByteArrayInputStream in = new ByteArrayInputStream(baos.toByteArray());
        final ByteArrayOutputStream collected = new ByteArrayOutputStream();

        // Use minimum buffer size (2048) so the 32KB payload forces many sliding window refills
        MultipartStreamParser parser = new MultipartStreamParser(2048);
        parser.parse(in, boundary, new MultipartStreamParser.PartCallback() {
            @Override
            public OutputStream onPartStart(String name, String filename, String contentType) {
                Assert.assertEquals("largeFile", name);
                Assert.assertEquals("big.bin", filename);
                return collected;
            }

            @Override
            public void onPartEnd(String name, String filename, long bytesWritten) {
                Assert.assertEquals(largeData.length, bytesWritten);
            }
        });

        byte[] result = collected.toByteArray();
        Assert.assertEquals(largeData.length, result.length);
        Assert.assertArrayEquals(largeData, result);
    }

    private static int parseCountingEnds(String body, String boundary, final List<String> ended) throws IOException {
        final int[] starts = new int[1];
        new MultipartStreamParser(4096).parse(new ByteArrayInputStream(Utf8.encode(body)), boundary,
                new MultipartStreamParser.PartCallback() {
                    @Override
                    public OutputStream onPartStart(String name, String filename, String contentType) {
                        starts[0]++;
                        return new ByteArrayOutputStream();
                    }

                    @Override
                    public void onPartEnd(String name, String filename, long bytesWritten) {
                        ended.add(name);
                    }
                });
        return starts[0];
    }

    @Test
    public void testTruncatedPartThrowsAndIsNotEnded() throws IOException {
        String boundary = "B0";
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"a\"; filename=\"a.txt\"\r\n\r\n"
                + "complete\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"b\"; filename=\"b.txt\"\r\n\r\n"
                + "cut off in the mid";
        List<String> ended = new ArrayList<String>();
        try {
            parseCountingEnds(body, boundary, ended);
            Assert.fail("Expected IOException for truncated part");
        } catch (IOException expected) {
            // ok
        }
        Assert.assertEquals(1, ended.size());
        Assert.assertEquals("a", ended.get(0));
    }

    @Test
    public void testTruncatedWithPartialDelimiterThrows() throws IOException {
        String boundary = "B0";
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"a\"; filename=\"a.txt\"\r\n\r\n"
                + "data\r\n--B";
        List<String> ended = new ArrayList<String>();
        try {
            parseCountingEnds(body, boundary, ended);
            Assert.fail("Expected IOException for truncated part");
        } catch (IOException expected) {
            // ok
        }
        Assert.assertEquals(0, ended.size());
    }

    @Test
    public void testCompleteStreamEndsAllParts() throws IOException {
        String boundary = "B0";
        String body = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"a\"; filename=\"a.txt\"\r\n\r\n"
                + "one\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"b\"; filename=\"b.txt\"\r\n\r\n"
                + "two\r\n"
                + "--" + boundary + "--\r\n";
        List<String> ended = new ArrayList<String>();
        Assert.assertEquals(2, parseCountingEnds(body, boundary, ended));
        Assert.assertEquals(2, ended.size());
    }
}
