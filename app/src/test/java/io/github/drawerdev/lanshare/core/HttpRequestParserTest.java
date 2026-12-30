// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

public class HttpRequestParserTest {

    @Test
    public void testParseGetRequest() throws IOException {
        String raw = "GET /api/download?id=42&pin=9876 HTTP/1.1\r\n" +
                "Host: 192.168.1.100:8080\r\n" +
                "User-Agent: Mozilla/5.0\r\n" +
                "Cookie: ap_sid=deadbeef01234567; theme=dark\r\n" +
                "\r\n";

        HttpRequestParser.HttpRequest req = HttpRequestParser.parse(new ByteArrayInputStream(Utf8.encode(raw)));
        Assert.assertNotNull(req);
        Assert.assertEquals("GET", req.getMethod());
        Assert.assertEquals("/api/download", req.getPath());
        Assert.assertEquals("id=42&pin=9876", req.getQuery());
        Assert.assertEquals("42", req.getQueryParam("id"));
        Assert.assertEquals("9876", req.getQueryParam("pin"));
        Assert.assertEquals("HTTP/1.1", req.getHttpVersion());
        Assert.assertEquals("192.168.1.100:8080", req.getHeader("host"));
        Assert.assertEquals("deadbeef01234567", req.getCookie("ap_sid"));
        Assert.assertEquals("dark", req.getCookie("theme"));
    }

    @Test
    public void testParseRangeHeader() throws IOException {
        String raw1 = "GET /movie.mp4 HTTP/1.1\r\nHost: localhost:8080\r\nRange: bytes=0-1023\r\n\r\n";
        HttpRequestParser.HttpRequest req1 = HttpRequestParser.parseString(raw1);
        HttpRequestParser.Range r1 = req1.getRange();
        Assert.assertNotNull(r1);
        Assert.assertEquals(0, r1.getStart());
        Assert.assertEquals(1023, r1.getEnd());
        Assert.assertFalse(r1.isSuffix());
        Assert.assertEquals(1024, r1.resolveLength(5000));

        String raw2 = "GET /movie.mp4 HTTP/1.1\r\nHost: localhost:8080\r\nRange: bytes=2000-\r\n\r\n";
        HttpRequestParser.HttpRequest req2 = HttpRequestParser.parseString(raw2);
        HttpRequestParser.Range r2 = req2.getRange();
        Assert.assertNotNull(r2);
        Assert.assertEquals(2000, r2.getStart());
        Assert.assertEquals(4999, r2.resolveEnd(5000));
        Assert.assertEquals(3000, r2.resolveLength(5000));

        String raw3 = "GET /movie.mp4 HTTP/1.1\r\nHost: localhost:8080\r\nRange: bytes=-500\r\n\r\n";
        HttpRequestParser.HttpRequest req3 = HttpRequestParser.parseString(raw3);
        HttpRequestParser.Range r3 = req3.getRange();
        Assert.assertNotNull(r3);
        Assert.assertTrue(r3.isSuffix());
        Assert.assertEquals(4500, r3.resolveStart(5000));
        Assert.assertEquals(4999, r3.resolveEnd(5000));
        Assert.assertEquals(500, r3.resolveLength(5000));
    }

    @Test
    public void testHostValidationDnsRebinding() throws IOException {
        String raw = "POST /api/upload HTTP/1.1\r\nHost: attacker.example.com:8080\r\n\r\n";
        HttpRequestParser.HttpRequest req = HttpRequestParser.parseString(raw);

        // Attacker host must be rejected
        Assert.assertFalse(req.isHostAllowed("192.168.1.100", 8080));

        // Valid hosts
        Assert.assertTrue(HttpRequestParser.parseString("GET / HTTP/1.1\r\nHost: 192.168.1.100:8080\r\n\r\n")
                .isHostAllowed("192.168.1.100", 8080));
        Assert.assertTrue(HttpRequestParser.parseString("GET / HTTP/1.1\r\nHost: localhost:8080\r\n\r\n")
                .isHostAllowed("192.168.1.100", 8080));
        Assert.assertTrue(HttpRequestParser.parseString("GET / HTTP/1.1\r\nHost: 127.0.0.1:8080\r\n\r\n")
                .isHostAllowed("192.168.1.100", 8080));

        // Wrong port must be rejected
        Assert.assertFalse(HttpRequestParser.parseString("GET / HTTP/1.1\r\nHost: 192.168.1.100:9999\r\n\r\n")
                .isHostAllowed("192.168.1.100", 8080));
    }

    @Test
    public void testOriginValidationCsrf() throws IOException {
        HttpRequestParser.HttpRequest reqEvil = HttpRequestParser.parseString(
                "POST /api/upload HTTP/1.1\r\nHost: 192.168.1.100:8080\r\nOrigin: http://evil.com\r\n\r\n");
        Assert.assertFalse(reqEvil.isOriginAllowed("192.168.1.100", 8080));

        HttpRequestParser.HttpRequest reqGood = HttpRequestParser.parseString(
                "POST /api/upload HTTP/1.1\r\nHost: 192.168.1.100:8080\r\nOrigin: http://192.168.1.100:8080\r\n\r\n");
        Assert.assertTrue(reqGood.isOriginAllowed("192.168.1.100", 8080));
    }
}
