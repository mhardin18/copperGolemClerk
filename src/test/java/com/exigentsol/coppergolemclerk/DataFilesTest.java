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
    private final DataFiles.Rename realRename = DataFiles.rename;

    @AfterEach
    void restore() {
        DataFiles.sameOwner = realOwners;
        DataFiles.rename = realRename;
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

    @Test
    void aLinkedConfigIsWrittenThroughTheLinkWhichStays() throws IOException {
        Path shared = Files.createDirectory(dir.resolve("shared"));
        Path real = shared.resolve("config.yml");
        Files.writeString(real, "debug: false\n");
        Path link = Files.createSymbolicLink(dir.resolve("config.yml"), Path.of("shared", "config.yml"));
        DataFiles.writeKeepingOwner(link.toFile(), "debug: true\n", log);
        assertTrue(Files.isSymbolicLink(link), "still a link");
        assertEquals("debug: true\n", Files.readString(real));
        try (var files = Files.list(shared)) {
            assertEquals(List.of("config.yml"), files.map(f -> f.getFileName().toString()).toList(), "no temporary files left");
        }
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void aLinkedDataFileIsWrittenThroughTheLink() throws IOException {
        Path real = dir.resolve("real-groups.yml");
        Files.writeString(real, "a: 1\n");
        Path link = Files.createSymbolicLink(dir.resolve("groups.yml"), real);
        DataFiles.writeAtomically(link.toFile(), "a: 2\n");
        assertTrue(Files.isSymbolicLink(link), "still a link");
        assertEquals("a: 2\n", Files.readString(real));
    }

    @Test
    void aFileThatCantBeReplacedIsWrittenInPlace() throws IOException {
        File file = config("debug: false\n");
        Object before = inode(file);
        DataFiles.rename = (tmp, dest) -> {
            throw new java.nio.file.FileSystemException(dest.toString(), null, "Device or resource busy");
        };
        DataFiles.writeKeepingOwner(file, "debug: true\n", log);
        assertEquals("debug: true\n", Files.readString(file.toPath()));
        assertEquals(before, inode(file), "the same file, written in place");
        noTemporaryFilesLeft();
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void neitherWayWorkingFailsAndLeavesTheFileAsItWas() throws IOException {
        File file = config("debug: false\n");
        Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("r--r--r--"));
        DataFiles.rename = (tmp, dest) -> {
            throw new java.nio.file.FileSystemException(dest.toString(), null, "Device or resource busy");
        };
        org.junit.jupiter.api.Assertions.assertThrows(IOException.class,
                () -> DataFiles.writeKeepingOwner(file, "debug: true\n", log));
        assertEquals("debug: false\n", Files.readString(file.toPath()));
        noTemporaryFilesLeft();
    }
}
