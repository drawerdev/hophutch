// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class BodyCopierTest {

    private static byte[] data(int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) {
            b[i] = (byte) i;
        }
        return b;
    }

    @Test
    public void exactLengthIsComplete() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Assert.assertTrue(BodyCopier.copy(new ByteArrayInputStream(data(70000)), out, 70000));
        Assert.assertEquals(70000, out.size());
    }

    @Test
    public void shortBodyIsIncomplete() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Assert.assertFalse(BodyCopier.copy(new ByteArrayInputStream(data(100)), out, 200));
        Assert.assertEquals(100, out.size());
    }

    @Test
    public void extraBytesAreNotConsumed() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayInputStream in = new ByteArrayInputStream(data(50));
        Assert.assertTrue(BodyCopier.copy(in, out, 30));
        Assert.assertEquals(30, out.size());
        Assert.assertEquals(20, in.available());
    }

    @Test
    public void unknownLengthReadsUntilEof() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Assert.assertTrue(BodyCopier.copy(new ByteArrayInputStream(data(1234)), out, -1));
        Assert.assertEquals(1234, out.size());
        Assert.assertTrue(BodyCopier.copy(new ByteArrayInputStream(new byte[0]), new ByteArrayOutputStream(), 0));
    }
}
