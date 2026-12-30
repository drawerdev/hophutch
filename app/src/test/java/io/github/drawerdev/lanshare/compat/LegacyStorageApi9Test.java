// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LegacyStorageApi9Test {

    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void missingFolderHasNoFiles() {
        assertFalse(LegacyStorageApi9.hasFiles(new File(temp.getRoot(), "missing")));
    }

    @Test
    public void emptyFolderHasNoFiles() {
        assertFalse(LegacyStorageApi9.hasFiles(temp.getRoot()));
    }

    @Test
    public void subFolderAloneDoesNotCount() throws IOException {
        temp.newFolder("sub");
        assertFalse(LegacyStorageApi9.hasFiles(temp.getRoot()));
    }

    @Test
    public void hiddenFileDoesNotCount() throws IOException {
        // A dot-file is hidden only where the separator is '/'
        Assume.assumeTrue(File.separatorChar == '/');
        temp.newFile(".hidden");
        assertFalse(LegacyStorageApi9.hasFiles(temp.getRoot()));
    }

    @Test
    public void oneFileCounts() throws IOException {
        temp.newFile("a.txt");
        assertTrue(LegacyStorageApi9.hasFiles(temp.getRoot()));
    }

    @Test
    public void plainFileAsFolderHasNoFiles() throws IOException {
        assertFalse(LegacyStorageApi9.hasFiles(temp.newFile("a.txt")));
    }
}
