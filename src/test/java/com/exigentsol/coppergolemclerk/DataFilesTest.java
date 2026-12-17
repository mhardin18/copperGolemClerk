package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** config.yml and groups.yml writes: never cut short, owner kept where it can be. */
class DataFilesTest {

    @TempDir
    Path dir;

    private final List<String> warnings = new ArrayList<>();
    private final Logger log = Logger.getAnonymousLogger();

    {
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
    }

    private final java.util.function.BiPredicate<Path, Path> realOwners = DataFiles.sameOwner;

    @AfterEach
    void restore() {
        DataFiles.sameOwner = realOwners;
    }

    private File config(String text) throws IOException {
        Path p = dir.resolve("config.yml");
        Files.writeString(p, text);
        Files.setPosixFilePermissions(p, PosixFilePermissions.fromString("rw-rw-r--"));
        return p.toFile();
    }

    private Object inode(File f) throws IOException {
        return Files.getAttribute(f.toPath(), "unix:ino");
    }

    private void noTemporaryFilesLeft() throws IOException {
        try (var files = Files.list(dir)) {
            assertEquals(List.of("config.yml"), files.map(p -> p.getFileName().toString()).toList());
        }
    }

    @Test
    void theServersOwnFileIsReplacedWholeKeepingItsPermissions() throws IOException {
        File file = config("debug: false\n");
        Object before = inode(file);
        DataFiles.writeKeepingOwner(file, "debug: true\n", log);
        assertEquals("debug: true\n", Files.readString(file.toPath()));
        assertTrue(!before.equals(inode(file)), "a new file moved over the old one");
        assertEquals("rw-rw-r--", PosixFilePermissions.toString(Files.getPosixFilePermissions(file.toPath())));
        noTemporaryFilesLeft();
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void someoneElsesFileIsWrittenInPlaceSoItKeepsItsOwner() throws IOException {
        File file = config("debug: false\n");
        Object before = inode(file);
        DataFiles.sameOwner = (a, b) -> false; // an admin's account owns it
        DataFiles.writeKeepingOwner(file, "debug: true\n", log);
        assertEquals("debug: true\n", Files.readString(file.toPath()));
        assertEquals(before, inode(file), "the same file, written in place");
        noTemporaryFilesLeft();
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void aFailedInPlaceWriteIsReplacedByTheFullCopy() throws IOException {
        File file = config("debug: false\nlong: list\n");
        DataFiles.sameOwner = (a, b) -> false;
        Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("r--r--r--")); // the in-place write fails
        DataFiles.writeKeepingOwner(file, "debug: true\nlong: list\n", log);
        assertEquals("debug: true\nlong: list\n", Files.readString(file.toPath()), "the settings are right, never cut short");
        noTemporaryFilesLeft();
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("belongs to the server's account"), warnings.get(0));
    }

    @Test
    void aNewFileIsWritten() throws IOException {
        File file = dir.resolve("config.yml").toFile();
        DataFiles.writeKeepingOwner(file, "a: 1\n", log);
        assertEquals("a: 1\n", Files.readString(file.toPath()));
        noTemporaryFilesLeft();
        assertFalse(warnings.stream().anyMatch(w -> w.contains("couldn't")));
    }
}
