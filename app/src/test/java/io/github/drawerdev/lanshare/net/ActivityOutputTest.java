// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.net;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import org.junit.Test;

public class ActivityOutputTest {

    private int reports;
    private final Runnable count = new Runnable() {
        @Override
        public void run() {
            reports++;
        }
    };

    @Test
    public void passesDataOnAndReportsEachWrite() throws IOException {
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        ActivityOutput out = new ActivityOutput(sink, count);
        out.write(new byte[]{9, 1, 2, 9}, 1, 2);
        out.write(3);
        assertArrayEquals(new byte[]{1, 2, 3}, sink.toByteArray());
        assertEquals(2, reports);
    }

    @Test
    public void failedWriteIsNotReported() {
        ActivityOutput out = new ActivityOutput(new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("gone");
            }
        }, count);
        try {
            out.write(new byte[8], 0, 8);
            fail();
        } catch (IOException expected) {
            assertEquals(0, reports);
        }
    }
}
