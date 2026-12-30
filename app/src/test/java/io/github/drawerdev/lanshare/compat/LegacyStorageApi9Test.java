// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.drawerdev.lanshare.compat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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
    public void receivedFolderIsTheNewOneWhenOnlyItHasFiles() throws IOException {
        File current = temp.newFolder("new");
        new File(current, "a.txt").createNewFile();
        assertEquals(current, LegacyStorageApi9.pickReceivedFolder(current, new File(temp.getRoot(), "old")));
    }

    @Test
    public void receivedFolderIsTheOldOneWhenOnlyItHasFiles() throws IOException {
        File old = temp.newFolder("old");
        new File(old, "a.txt").createNewFile();
        assertEquals(old, LegacyStorageApi9.pickReceivedFolder(new File(temp.getRoot(), "new"), old));
    }

    @Test
    public void receivedFolderIsTheNewOneWhenBothHaveFiles() throws IOException {
        File current = temp.newFolder("new");
        File old = temp.newFolder("old");
        new File(current, "a.txt").createNewFile();
        new File(old, "b.txt").createNewFile();
        assertEquals(current, LegacyStorageApi9.pickReceivedFolder(current, old));
    }

    @Test
    public void noReceivedFolderWhenNeitherHasFiles() throws IOException {
        assertNull(LegacyStorageApi9.pickReceivedFolder(temp.newFolder("new"), new File(temp.getRoot(), "old")));
    }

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
