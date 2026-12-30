// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class HttpStatusTest {

    @Test
    public void testKnownCodes() {
        Assert.assertEquals("OK", HttpStatus.reasonPhrase(200));
        Assert.assertEquals("Partial Content", HttpStatus.reasonPhrase(206));
        Assert.assertEquals("Bad Request", HttpStatus.reasonPhrase(400));
        Assert.assertEquals("Unauthorized", HttpStatus.reasonPhrase(401));
        Assert.assertEquals("Forbidden", HttpStatus.reasonPhrase(403));
        Assert.assertEquals("Not Found", HttpStatus.reasonPhrase(404));
        Assert.assertEquals("Conflict", HttpStatus.reasonPhrase(409));
        Assert.assertEquals("Payload Too Large", HttpStatus.reasonPhrase(413));
        Assert.assertEquals("Range Not Satisfiable", HttpStatus.reasonPhrase(416));
        Assert.assertEquals("Too Many Requests", HttpStatus.reasonPhrase(429));
        Assert.assertEquals("Internal Server Error", HttpStatus.reasonPhrase(500));
        Assert.assertEquals("Service Unavailable", HttpStatus.reasonPhrase(503));
        Assert.assertEquals("Insufficient Storage", HttpStatus.reasonPhrase(507));
    }

    @Test
    public void testUnknownCode() {
        Assert.assertEquals("Unknown", HttpStatus.reasonPhrase(299));
        Assert.assertEquals("Unknown", HttpStatus.reasonPhrase(-1));
    }
}
