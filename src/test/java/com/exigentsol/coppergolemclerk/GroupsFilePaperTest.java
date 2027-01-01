package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** groups.yml on a running server: created, moved into from an older config.yml, reloaded. */
class GroupsFilePaperTest extends PaperTest {

    private final List<String> log = new ArrayList<>();
    private final Handler catcher = new Handler() {
        @Override
        public void publish(LogRecord record) {
            log.add(record.getMessage());
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    @BeforeEach
    void listen() {
        plugin.getLogger().addHandler(catcher);
    }

    @AfterEach
    void stopListening() {
        plugin.getLogger().removeHandler(catcher);
    }

    private File file(String name) {
        return new File(plugin.getDataFolder(), name);
    }

    private static final String OWN = "group-aliases:\n  stones: stone-stuff\n\ngroups:\n  # mine\n  stone-stuff:\n"
            + "    - STONE\n    - COBBLESTONE\n  wood: [OAK_LOG]\n";

    /** A server upgraded from 3.2.0: config.yml has the groups, there's no groups.yml yet. */
    private void oldServer(String config) throws Exception {
        Files.delete(file("groups.yml").toPath());
        Files.writeString(file("config.yml").toPath(), config);
    }

    private boolean logged(String text) {
        return log.stream().anyMatch(m -> m != null && m.contains(text));
    }

    @Test
    void aFreshInstallGetsBothFiles() throws Exception {
        assertEquals(plugin.shippedGroupsText(), Files.readString(file("groups.yml").toPath()));
        assertFalse(GroupsFile.hasGroups(Files.readString(file("config.yml").toPath())));
        assertEquals(plugin.shippedGroups().getConfigurationSection("groups").getKeys(false).size(),
                plugin.groups().groupCount(), "the built-in groups are loaded from groups.yml");
        assertEquals("groups.yml", plugin.groupsFileName());
        assertNotNull(plugin.loadedGroups());
    }

    @Test
    void theFirstStartMovesTheGroupsFromConfigYml() throws Exception {
        String config = plugin.shippedConfigText() + "\n# old words\n" + OWN;
        oldServer(config);
        assertNull(plugin.loadSettings());
        String groups = Files.readString(file("groups.yml").toPath());
        assertTrue(groups.contains("group-aliases:\n  stones: stone-stuff\n"), groups);
        assertTrue(groups.endsWith("groups:\n  # mine\n  stone-stuff:\n    - STONE\n    - COBBLESTONE\n  wood: [OAK_LOG]\n"),
                "the owner's groups, line for line:\n" + groups);
        assertEquals(plugin.shippedConfigText(), Files.readString(file("config.yml").toPath()),
                "config.yml keeps everything else");
        assertEquals(config, Files.readString(file("config-before-" + plugin.getPluginMeta().getVersion() + ".yml").toPath()),
                "the old config.yml is kept");
        assertEquals(2, plugin.groups().groupCount());
        assertTrue(plugin.groups().signRule("stones").test().test(Material.COBBLESTONE), "the alias works");
        assertTrue(logged("Moved group-aliases and groups from config.yml to groups.yml, unchanged"), log.toString());
    }

    @Test
    void windowsLineEndingsSurviveTheMove() throws Exception {
        oldServer((plugin.shippedConfigText() + OWN).replace("\n", "\r\n"));
        assertNull(plugin.loadSettings());
        String groups = Files.readString(file("groups.yml").toPath());
        String config = Files.readString(file("config.yml").toPath());
        assertTrue(groups.contains("wood: [OAK_LOG]\r\n") && !groups.replace("\r\n", "").contains("\n"), "groups.yml uses CRLF");
        assertFalse(config.replace("\r\n", "").contains("\n"), "config.yml still uses CRLF");
        assertEquals(2, plugin.groups().groupCount());
    }

    @Test
    void aBrokenConfigYmlIsLeftAloneUntilItIsFixed() throws Exception {
        String broken = plugin.shippedConfigText() + OWN + "  broken: [unclosed\n";
        oldServer(broken);
        String problem = plugin.loadSettings();
        assertTrue(problem != null && problem.startsWith("config.yml could not be read"), String.valueOf(problem));
        assertFalse(file("groups.yml").exists(), "nothing is moved out of a file the owner is fixing");
        assertEquals(broken, Files.readString(file("config.yml").toPath()));
        Files.writeString(file("config.yml").toPath(), plugin.shippedConfigText() + OWN);
        assertNull(plugin.loadSettings());
        assertTrue(file("groups.yml").isFile(), "fixed: the groups are moved on the next reload");
        assertEquals(2, plugin.groups().groupCount());
    }

    @Test
    void aMistakeInGroupsYmlChangesNothing() throws Exception {
        int before = plugin.groups().groupCount();
        boolean mode = plugin.matchModeAll();
        Files.writeString(file("config.yml").toPath(),
                Files.readString(file("config.yml").toPath()).replace("match-mode: all", "match-mode: any"));
        Files.writeString(file("groups.yml").toPath(), "groups:\n  broken: [unclosed\n");
        String problem = plugin.loadSettings();
        assertTrue(problem != null && problem.startsWith("groups.yml could not be read"), String.valueOf(problem));
        assertEquals(before, plugin.groups().groupCount(), "the previous groups stay");
        assertEquals(mode, plugin.matchModeAll(), "and so do the settings: nothing changed");
        assertTrue(logged("Keeping the previous settings and groups"), log.toString());
    }

    @Test
    void groupsLeftInConfigYmlAreIgnoredWithAWarning() throws Exception {
        Files.writeString(file("config.yml").toPath(), plugin.shippedConfigText() + OWN);
        assertNull(plugin.loadSettings());
        assertEquals(plugin.shippedGroups().getConfigurationSection("groups").getKeys(false).size(),
                plugin.groups().groupCount(), "groups.yml's groups are used");
        assertTrue(logged("config.yml has groups or group-aliases, which are ignored"), log.toString());
    }

    @Test
    void aDeletedGroupsYmlComesBackWithTheBuiltInGroups() throws Exception {
        Files.delete(file("groups.yml").toPath());
        assertNull(plugin.loadSettings());
        assertEquals(plugin.shippedGroupsText(), Files.readString(file("groups.yml").toPath()));
    }

    /** config.yml's text with a comment saved in Windows-1252 (é is the byte E9, not UTF-8). */
    private static byte[] notUtf8(String text) {
        byte[] start = "# caf".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] rest = ("\n" + text).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] out = new byte[start.length + 1 + rest.length];
        System.arraycopy(start, 0, out, 0, start.length);
        out[start.length] = (byte) 0xE9;
        System.arraycopy(rest, 0, out, start.length + 1, rest.length);
        return out;
    }

    @Test
    void aDeletedGroupsYmlComesBackWhenConfigYmlIsNotUtf8() throws Exception {
        Files.delete(file("groups.yml").toPath());
        byte[] config = notUtf8(plugin.shippedConfigText());
        Files.write(file("config.yml").toPath(), config);
        assertNull(plugin.loadSettings());
        assertEquals(plugin.shippedGroupsText(), Files.readString(file("groups.yml").toPath()));
        assertTrue(java.util.Arrays.equals(config, Files.readAllBytes(file("config.yml").toPath())), "config.yml untouched");
    }

    @Test
    void groupsInAConfigYmlThatIsNotUtf8AreNotMovedAndSaySo() throws Exception {
        byte[] config = notUtf8(plugin.shippedConfigText() + "\n" + OWN);
        Files.delete(file("groups.yml").toPath());
        Files.write(file("config.yml").toPath(), config);
        assertNull(plugin.loadSettings());
        assertTrue(java.util.Arrays.equals(config, Files.readAllBytes(file("config.yml").toPath())), "config.yml untouched");
        assertFalse(file("groups.yml").exists());
        assertTrue(logged("config.yml isn't saved as UTF-8"), log.toString());
        assertEquals(2, plugin.groups().groupCount(), "the groups in config.yml are used");
    }

    @Test
    void aDeletedGroupsYmlComesBackWithConfigYmlsPermissions() throws Exception {
        java.nio.file.Path config = file("config.yml").toPath();
        var shared = java.nio.file.attribute.PosixFilePermissions.fromString("rw-rw-r--");
        Files.setPosixFilePermissions(config, shared);
        Files.delete(file("groups.yml").toPath());
        assertNull(plugin.loadSettings());
        assertEquals(shared, Files.getPosixFilePermissions(file("groups.yml").toPath()));
    }

    @Test
    void groupsYmlWithoutAGroupsSectionIsReported() throws Exception {
        Files.writeString(file("groups.yml").toPath(), "group-aliases: {}\n");
        assertNull(plugin.loadSettings());
        assertEquals(0, plugin.groups().groupCount());
        assertTrue(logged("No 'groups' section in groups.yml"), log.toString());
    }

    @Test
    void anEmptyGroupsYmlCountsAsMissing() throws Exception {
        String config = plugin.shippedConfigText() + OWN;
        Files.writeString(file("config.yml").toPath(), config);
        Files.writeString(file("groups.yml").toPath(), ""); // a write cut short
        assertNull(plugin.loadSettings());
        assertEquals(2, plugin.groups().groupCount(), "the groups were moved after all");
        assertTrue(Files.readString(file("groups.yml").toPath()).contains("wood: [OAK_LOG]"));
    }

    @Test
    void groupsYmlAsAFolderIsReported() throws Exception {
        Files.delete(file("groups.yml").toPath());
        Files.createDirectory(file("groups.yml").toPath());
        assertNull(plugin.loadSettings());
        assertEquals(plugin.shippedGroups().getConfigurationSection("groups").getKeys(false).size(),
                plugin.groups().groupCount(), "the built-in groups");
        assertTrue(logged("groups.yml isn't a file"), log.toString());
    }

    @Test
    void noTemporaryFilesAreLeftBehind() throws Exception {
        oldServer(plugin.shippedConfigText() + OWN);
        assertNull(plugin.loadSettings());
        String[] left = plugin.getDataFolder().list((dir, name) -> name.endsWith(".tmp"));
        assertEquals(0, left.length, java.util.Arrays.toString(left));
    }

    @Test
    void theMissingGroupsWarningNamesTheFileTheyCameFrom() throws Exception {
        // groups.yml can't be written (here: a file of that name can't be created because the
        // folder is read-only), so config.yml's groups stay in use from there.
        oldServer(plugin.shippedConfigText() + "group-aliases:\n  rock: stone\n");
        java.io.File dir = plugin.getDataFolder();
        assertTrue(dir.setWritable(false));
        try {
            assertNull(plugin.loadSettings());
        } finally {
            dir.setWritable(true);
        }
        if (!file("groups.yml").exists()) { // root ignores folder permissions: then the move happened
            assertTrue(logged("No 'groups' section in config.yml"), log.toString());
            assertTrue(logged("can't be written"), log.toString());
        }
    }

    @Test
    void theMoveKeepsConfigYmlsPermissionsAndGivesThemToGroupsYml() throws Exception {
        oldServer(plugin.shippedConfigText() + OWN);
        java.nio.file.Path config = file("config.yml").toPath();
        var shared = java.nio.file.attribute.PosixFilePermissions.fromString("rw-rw-r--");
        Files.setPosixFilePermissions(config, shared); // an admin's account edits it (survival: 664)
        assertNull(plugin.loadSettings());
        assertEquals(shared, Files.getPosixFilePermissions(config), "config.yml keeps rw-rw-r--, not the temp file's rw-------");
        assertEquals(shared, Files.getPosixFilePermissions(file("groups.yml").toPath()),
                "groups.yml gets config.yml's permissions, so whoever edits config.yml can edit it too");
    }

    @Test
    void ifConfigYmlCantBeWrittenAfterGroupsYmlTheGroupsAreInBothAndNoneIsLost() throws Exception {
        oldServer(plugin.shippedConfigText() + OWN);
        String before = Files.readString(file("config.yml").toPath());
        DataFiles.Rename real = DataFiles.rename;
        DataFiles.rename = (tmp, dest) -> {
            if (dest.getFileName().toString().equals("config.yml")) {
                dest.toFile().setWritable(false); // neither replaced nor written in place
                throw new java.io.IOException("No space left on device");
            }
            real.move(tmp, dest);
        };
        try {
            assertNull(plugin.loadSettings());
        } finally {
            DataFiles.rename = real;
            file("config.yml").setWritable(true);
        }
        if ("root".equals(System.getProperty("user.name"))) {
            return; // root ignores file permissions
        }
        assertEquals(before, Files.readString(file("config.yml").toPath()), "left whole");
        assertTrue(GroupsFile.hasGroups(Files.readString(file("groups.yml").toPath())));
        assertTrue(logged("Couldn't finish moving the item groups to groups.yml"), log.toString());
        assertEquals(2, plugin.groups().groupCount(), "the server's own groups are in use");
    }
}
