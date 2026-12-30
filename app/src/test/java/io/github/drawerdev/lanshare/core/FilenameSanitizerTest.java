// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.core;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

public class FilenameSanitizerTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void testSanitizeNormal() {
        Assert.assertEquals("vacation_photo.jpg", FilenameSanitizer.sanitize("vacation_photo.jpg"));
        Assert.assertEquals("document (1).pdf", FilenameSanitizer.sanitize("document (1).pdf"));
    }

    @Test
    public void testPathTraversalStripped() {
        Assert.assertEquals("passwd", FilenameSanitizer.sanitize("../../etc/passwd"));
        Assert.assertEquals("cmd.exe", FilenameSanitizer.sanitize("..\\..\\Windows\\System32\\cmd.exe"));
        Assert.assertEquals("secret.txt", FilenameSanitizer.sanitize("/var/log/secret.txt"));
        Assert.assertEquals("photo.png", FilenameSanitizer.sanitize("C:\\Users\\Desktop\\photo.png"));
    }

    @Test
    public void testNullBytesAndControlChars() {
        Assert.assertEquals("foo bar.txt", FilenameSanitizer.sanitize("foo\0bar.txt"));
        Assert.assertEquals("test.txt", FilenameSanitizer.sanitize("test\u0001\u001F.txt"));
    }

    @Test
    public void testReservedCharactersReplaced() {
        Assert.assertEquals("my_video_1.mp4", FilenameSanitizer.sanitize("my:video?1.mp4"));
        Assert.assertEquals("data___info.csv", FilenameSanitizer.sanitize("data<|>info.csv"));
        Assert.assertEquals("_star_test_.txt", FilenameSanitizer.sanitize("\"star*test\".txt"));
    }

    @Test
    public void testTrailingDotsAndSpacesStripped() {
        Assert.assertEquals("report.pdf", FilenameSanitizer.sanitize("report.pdf. . ."));
        Assert.assertEquals("archive.tar.gz", FilenameSanitizer.sanitize("archive.tar.gz   "));
    }

    @Test
    public void testEmptyOrInvalidFallback() {
        Assert.assertEquals(FilenameSanitizer.DEFAULT_FILENAME, FilenameSanitizer.sanitize(""));
        Assert.assertEquals(FilenameSanitizer.DEFAULT_FILENAME, FilenameSanitizer.sanitize(null));
        Assert.assertEquals(FilenameSanitizer.DEFAULT_FILENAME, FilenameSanitizer.sanitize("..."));
        Assert.assertEquals(FilenameSanitizer.DEFAULT_FILENAME, FilenameSanitizer.sanitize("///"));
        Assert.assertEquals(FilenameSanitizer.DEFAULT_FILENAME, FilenameSanitizer.sanitize("   "));
    }

    @Test
    public void testDosReservedNames() {
        Assert.assertEquals("_CON.txt", FilenameSanitizer.sanitize("CON.txt"));
        Assert.assertEquals("_nul", FilenameSanitizer.sanitize("nul"));
        Assert.assertEquals("_com1.png", FilenameSanitizer.sanitize("com1.png"));
    }

    @Test
    public void testResolveCollision() throws IOException {
        File dir = tempFolder.newFolder("downloads");
        String name = "photo.jpg";

        // No collision initially
        Assert.assertEquals("photo.jpg", FilenameSanitizer.resolveCollision(dir, name));

        // Create photo.jpg
        Assert.assertTrue(new File(dir, "photo.jpg").createNewFile());
        Assert.assertEquals("photo (1).jpg", FilenameSanitizer.resolveCollision(dir, name));

        // Create photo (1).jpg
        Assert.assertTrue(new File(dir, "photo (1).jpg").createNewFile());
        Assert.assertEquals("photo (2).jpg", FilenameSanitizer.resolveCollision(dir, name));

        // Test file without extension
        Assert.assertTrue(new File(dir, "README").createNewFile());
        Assert.assertEquals("README (1)", FilenameSanitizer.resolveCollision(dir, "README"));
    }
}
