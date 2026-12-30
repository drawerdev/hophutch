// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MimeTypesTest {

    private static final String FALLBACK = "application/octet-stream";

    @Test
    public void keepsNormalValues() {
        assertEquals("image/jpeg", MimeTypes.clean("image/jpeg"));
        assertEquals("application/vnd.android.package-archive",
                MimeTypes.clean("application/vnd.android.package-archive"));
        assertEquals("image/svg+xml", MimeTypes.clean("  image/svg+xml  "));
    }

    @Test
    public void dropsParameters() {
        assertEquals("text/plain", MimeTypes.clean("text/plain; charset=utf-8"));
        assertEquals("text/plain", MimeTypes.clean("text/plain ;x=\r\nSet-Cookie: a=b"));
    }

    @Test
    public void rejectsLineBreaks() {
        assertEquals(FALLBACK, MimeTypes.clean("text/plain\r\nSet-Cookie: a=b"));
        assertEquals(FALLBACK, MimeTypes.clean("text\n/plain"));
    }

    @Test
    public void rejectsWhatIsNotTypeSlashSubtype() {
        String[] bad = {null, "", "   ", ";", "text", "text/", "/plain", "a/b/c", "*/*", "image/*",
                "te xt/plain", ".a/b", "a/-b"};
        for (int i = 0; i < bad.length; i++) {
            assertEquals(String.valueOf(bad[i]), FALLBACK, MimeTypes.clean(bad[i]));
        }
    }

    @Test
    public void limitsEachNameTo127Characters() {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < 127; i++) {
            name.append('a');
        }
        assertEquals("a/" + name, MimeTypes.clean("a/" + name));
        assertEquals(FALLBACK, MimeTypes.clean("a/" + name + "a"));
        assertEquals(FALLBACK, MimeTypes.clean(name + "a/b"));
    }
}
