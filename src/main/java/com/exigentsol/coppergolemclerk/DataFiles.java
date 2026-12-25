package com.exigentsol.coppergolemclerk;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Logger;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Reading and writing the plugin's own files (config.yml, groups.yml, stats.yml, golems.yml,
 * golem-sightings.yml) so that neither a crash nor a full disk loses what they held.
 *
 * YamlConfiguration.save empties the file and then writes it, so a write that fails part way
 * leaves it cut short; and loadConfiguration reads a file it can't parse as empty, after which
 * the next periodic save writes that empty state over it. Here a file is written to a temporary
 * one and moved over the old one, and a file that can't be read is copied aside first.
 */
final class DataFiles {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private DataFiles() {
    }

    /**
     * Read a YAML file. If it can't be read or parsed, a copy is kept as name.broken-time
     * (the next save overwrites the file itself), one warning says so, and an empty
     * configuration is returned.
     */
    static YamlConfiguration load(File file, Logger log) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            String why = e instanceof InvalidConfigurationException ? "it isn't valid YAML" : e.getMessage();
            String base = file.getName() + ".broken-" + LocalDateTime.now().format(STAMP);
            File copy = new File(file.getParentFile(), base);
            for (int n = 2; copy.exists(); n++) {
                copy = new File(file.getParentFile(), base + "-" + n); // two in the same second
            }
            try {
                Files.copy(file.toPath(), copy.toPath());
                log.warning("Couldn't read " + file.getName() + " (" + why + "), so it starts empty; the old file is kept as "
                        + copy.getName() + ".");
            } catch (IOException | SecurityException copyFailed) {
                log.warning("Couldn't read " + file.getName() + " (" + why + "), so it starts empty; and couldn't keep a copy of it ("
                        + copyFailed.getMessage() + "), so the next save replaces it.");
            }
            return new YamlConfiguration();
        }
    }

    /**
     * Write a file through a temporary one renamed over it, so a crash never leaves it cut short.
     * The temporary file is made the ordinary way (the server's umask, not createTempFile's
     * owner-only 600), and an existing file's permissions and group are copied onto it first, so
     * a config.yml an admin's account can edit (664, say) stays that way. A new file (groups.yml
     * on its first start) gets config.yml's permissions and group, so the same account can edit it.
     */
    static void writeAtomically(File target, String text) throws IOException {
        Path dest = followLink(target.toPath());
        Path tmp = dest.resolveSibling("." + target.getName() + "-" + System.nanoTime() + ".tmp");
        try {
            Files.createDirectories(dest.toAbsolutePath().getParent());
            Files.writeString(tmp, text, StandardOpenOption.CREATE_NEW);
            Path config = dest.resolveSibling("config.yml");
            if (Files.exists(dest)) {
                keepAttributes(dest, tmp);
            } else if (Files.isRegularFile(config)) {
                keepAttributes(config, tmp); // a new file can be edited by whoever edits config.yml
            }
            try {
                Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /**
     * Write a file an admin edits by hand (config.yml, groups.yml) so that it's never left cut
     * short, and keeps its owner where that can be done.
     *
     * The whole text goes to a temporary file first. If that file has the same owner as the old
     * one (the server's account owns both, the usual case), it's moved over the old one, as
     * writeAtomically does. If the old file belongs to someone else (an admin's account, with the
     * server allowed to write it through its group), a rename would hand it to the server's
     * account, so it's written in place instead, with the full copy kept until that write is done.
     * If the in-place write fails part way (a full disk), the full copy is moved over it after
     * all: the right settings matter more than who owns the file. The log says so.
     *
     * A symbolic link (one config.yml shared by several servers, say) is followed: the file it
     * points to is written, and the link stays. If the rename can't be done at all (a config.yml
     * mounted on its own into a container can't be replaced: "device or resource busy"), the
     * file is written in place, as 3.4.1 and earlier always did.
     */
    static void writeKeepingOwner(File target, String text, Logger log) throws IOException {
        Path dest = followLink(target.toPath());
        if (!Files.exists(dest)) {
            writeAtomically(dest.toFile(), text);
            return;
        }
        Path tmp = dest.resolveSibling("." + dest.getFileName() + "-" + System.nanoTime() + ".tmp");
        try {
            Files.writeString(tmp, text, StandardOpenOption.CREATE_NEW);
            keepAttributes(dest, tmp);
            if (sameOwner.test(dest, tmp)) {
                try {
                    rename.move(tmp, dest);
                    return;
                } catch (IOException renameFailed) {
                    // can't be replaced (a mount point, say): write it in place below
                }
            }
            try {
                Files.writeString(dest, text); // in place: its owner stays
            } catch (IOException e) {
                rename.move(tmp, dest);
                log.warning("Couldn't write " + target.getName() + " in place (" + e.getMessage() + "), so it was replaced"
                        + " with a new copy instead: its settings are right, but it now belongs to the server's account.");
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Whether two files have the same owner; tests swap it to act out an admin-owned file. */
    static java.util.function.BiPredicate<Path, Path> sameOwner = DataFiles::ownersMatch;

    private static boolean ownersMatch(Path a, Path b) {
        try {
            return Files.getOwner(a).equals(Files.getOwner(b));
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            return true; // no owners to keep (or can't tell): the rename is the safe write
        }
    }

    /** Moves the full copy over the file; tests swap it to act out a file that can't be replaced. */
    interface Rename {
        void move(Path tmp, Path dest) throws IOException;
    }

    static Rename rename = DataFiles::replace;

    /** The file a symbolic link points to (followed to the end), so writing it keeps the link; else the path itself. */
    static Path followLink(Path path) {
        Path at = path;
        for (int hops = 0; hops < 40 && Files.isSymbolicLink(at); hops++) {
            try {
                Path to = Files.readSymbolicLink(at);
                at = at.toAbsolutePath().getParent().resolve(to).normalize();
            } catch (IOException | UnsupportedOperationException | SecurityException e) {
                return at;
            }
        }
        return at;
    }

    private static void replace(Path tmp, Path dest) throws IOException {
        try {
            Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Copy a file's POSIX permissions and group (where the system has them and allows it). */
    static void keepAttributes(Path from, Path to) {
        try {
            var view = Files.getFileAttributeView(from, PosixFileAttributeView.class);
            if (view == null) {
                return; // not a POSIX file system (Windows): nothing to keep
            }
            var attrs = view.readAttributes();
            Files.setPosixFilePermissions(to, attrs.permissions());
            try {
                Files.getFileAttributeView(to, PosixFileAttributeView.class).setGroup(attrs.group());
            } catch (IOException | SecurityException e) {
                // only a member of the group may give a file to it: the permissions still hold
            }
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            // keep going with the defaults rather than not saving at all
        }
    }
}
