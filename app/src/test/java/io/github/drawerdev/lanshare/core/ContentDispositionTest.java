// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Test;

public class ContentDispositionTest {

    private static final String PREFIX = "attachment; filename=\"";

    @Test
    public void plainAsciiHasNoExtendedName() {
        Assert.assertEquals("attachment; filename=\"report.pdf\"", ContentDisposition.attachment("report.pdf"));
    }

    @Test
    public void japaneseNameKeepsExtension() {
        Assert.assertEquals(PREFIX + "file.jpg\"; filename*=UTF-8''%E5%86%99%E7%9C%9F.jpg",
                ContentDisposition.attachment("写真.jpg"));
        Assert.assertEquals(PREFIX + "__1.jpg\"; filename*=UTF-8''%E5%86%99%E7%9C%9F1.jpg",
                ContentDisposition.attachment("写真1.jpg"));
    }

    @Test
    public void controlCharactersQuotesAndSeparatorsAreRemovedOrReplaced() {
        String v = ContentDisposition.attachment("a\r\nb\"c\\d\u0001e\u007F\u0085f\u2028g\u2029h%i;j/k.txt");
        Assert.assertEquals(PREFIX + "ab_c_defgh_i_j_k.txt\"; filename*=UTF-8''ab_c_defgh%25i%3Bj_k.txt", v);
    }

    @Test
    public void emojiAndLoneSurrogates() {
        String v = ContentDisposition.attachment("a😀b.txt");
        Assert.assertEquals(PREFIX + "a_b.txt\"; filename*=UTF-8''a%F0%9F%98%80b.txt", v);
        v = ContentDisposition.attachment("x\uD83Dy\uDE00z.txt");
        Assert.assertEquals(PREFIX + "x_y_z.txt\"; filename*=UTF-8''x_y_z.txt", v);
    }

    @Test
    public void nullEmptyAndBlankBecomeFile() {
        Assert.assertEquals("attachment; filename=\"file\"", ContentDisposition.attachment(null));
        Assert.assertEquals("attachment; filename=\"file\"", ContentDisposition.attachment(""));
        Assert.assertEquals("attachment; filename=\"file\"", ContentDisposition.attachment("   \t "));
    }

    @Test
    public void noExtension() {
        Assert.assertEquals(PREFIX + "file\"; filename*=UTF-8''%E5%86%99%E7%9C%9F", ContentDisposition.attachment("写真"));
        Assert.assertEquals("attachment; filename=\"README\"", ContentDisposition.attachment("README"));
    }

    @Test
    public void leadingDotNameIsAName() {
        Assert.assertEquals("attachment; filename=\".bashrc\"", ContentDisposition.attachment(".bashrc"));
    }

    @Test
    public void spacesAreKeptAndEncoded() {
        Assert.assertEquals("attachment; filename=\"my file.txt\"", ContentDisposition.attachment("  my file.txt "));
        Assert.assertEquals(PREFIX + "my file_.txt\"; filename*=UTF-8''my%20file%E5%86%99.txt",
                ContentDisposition.attachment("my file写.txt"));
    }

    @Test
    public void resultIsPrintableAsciiWithExactlyTwoQuotes() {
        String[] names = {"写真.jpg", "a\"b.txt", "\"\"\"", "a\r\nb", "😀", "x\uD83D", "100%;.bin", "日本語 ファイル.tar.gz"};
        for (int n = 0; n < names.length; n++) {
            String v = ContentDisposition.attachment(names[n]);
            int quotes = 0;
            for (int i = 0; i < v.length(); i++) {
                char c = v.charAt(i);
                Assert.assertTrue("char out of range in " + v, c >= 0x20 && c <= 0x7E);
                if (c == '"') {
                    quotes++;
                }
            }
            Assert.assertEquals("quotes in " + v, 2, quotes);
        }
    }
}
