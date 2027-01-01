package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** /cgc config: one setting's line changed in config.yml, applied, and put back when the reload refuses it. */
class ConfigCommandPaperTest extends PaperTest {

    @AfterEach
    void restoreStaticSettings() {
        HomeFinder.setDestinations(java.util.Set.of(Material.CHEST, Material.TRAPPED_CHEST));
        HomeFinder.setSearchDistance(HomeFinder.VANILLA_DISTANCE);
    }

    private File config() {
        return new File(plugin.getDataFolder(), "config.yml");
    }

    private String text() throws Exception {
        return Files.readString(config().toPath(), StandardCharsets.UTF_8);
    }

    private String run(CommandSender who, String line) {
        assertTrue(server.dispatchCommand(who, line));
        return String.join("\n", CommandDispatchPaperTest.drain(who));
    }

    private ConsoleCommandSenderMock console() {
        return server.getConsoleSender();
    }

    /** The lines that differ between two texts of the same length in lines. */
    private static List<String> changedLines(String a, String b) {
        String[] x = a.split("\n", -1);
        String[] y = b.split("\n", -1);
        assertEquals(x.length, y.length, "no lines added or removed");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < x.length; i++) {
            if (!x[i].equals(y[i])) {
                out.add(y[i]);
            }
        }
        return out;
    }

    // ---- the file edit

    @Test
    void onlyTheSettingsLineChangesAndItsCommentStays() {
        String text = "# about a\na: true  # keep me\nb: 3\n";
        assertEquals("# about a\na: false  # keep me\nb: 3\n", ConfigCommand.withValue(text, "a", "false", List.of()));
        assertEquals("ab: 1\na: 2\n", ConfigCommand.withValue("ab: 1\na: 1\n", "a", "2", List.of()), "not a longer name");
        assertEquals("a: 1\r\nb: 9\r\n", ConfigCommand.withValue("a: 1\r\nb: 2\r\n", "b", "9", List.of()), "CRLF kept");
    }

    @Test
    void aBlockListIsReplacedByTheNewList() {
        String text = "fuel:\n  - coal\n  - charcoal\n\n# next\nb: 1\n";
        assertEquals("fuel: [coal]\n\n# next\nb: 1\n", ConfigCommand.withValue(text, "fuel", "[coal]", List.of()));
        String flush = "fuel:\n- coal\n- charcoal\nb: 1\n";
        assertEquals("fuel: [coal]\nb: 1\n", ConfigCommand.withValue(flush, "fuel", "[coal]", List.of()));
    }

    @Test
    void aSettingNotInTheFileIsAddedWithItsExplanation() {
        assertEquals("a: 1\n\n# What b does.\n#\n# More.\nb: 2\n",
                ConfigCommand.withValue("a: 1", "b", "2", List.of("What b does.", "", "More.")));
    }

    @Test
    void valuesAreCheckedAgainstTheDefaultsType() {
        assertEquals("false", ConfigCommand.yamlValue(true, "off"));
        assertEquals("true", ConfigCommand.yamlValue(false, "YES"));
        assertThrows(IllegalArgumentException.class, () -> ConfigCommand.yamlValue(true, "maybe"));
        assertEquals("12", ConfigCommand.yamlValue(4, "12"));
        assertThrows(IllegalArgumentException.class, () -> ConfigCommand.yamlValue(4, "1.5"));
        assertEquals("0.5", ConfigCommand.yamlValue(5.0, ".5"));
        assertEquals("1000", ConfigCommand.yamlValue(5.0, "1e3"), "plain, not 1.0E3");
        assertThrows(IllegalArgumentException.class, () -> ConfigCommand.yamlValue(5.0, "NaN"));
        for (String key : ConfigCommand.DECIMAL) {
            assertTrue(plugin.shippedConfig().get(key) instanceof Number, key + " is a number setting in config.yml");
        }
        assertEquals("[coal, lava_bucket]", ConfigCommand.yamlValue(List.of("x"), "coal, lava_bucket"));
        assertEquals("[coal, lava_bucket]", ConfigCommand.yamlValue(List.of("x"), "[coal lava_bucket]"));
        assertEquals("[]", ConfigCommand.yamlValue(List.of("x"), "none"));
        assertEquals("[My_World]", ConfigCommand.yamlValue(List.of(), "My_World"), "world names keep their case");
        assertEquals("any", ConfigCommand.yamlValue("all", "any"));
        assertThrows(IllegalArgumentException.class, () -> ConfigCommand.yamlValue("all", "a: b"), "nothing YAML reads as more");
        assertThrows(IllegalArgumentException.class, () -> ConfigCommand.yamlValue(List.of(), "a]#"));
    }

    // ---- the command

    @Test
    void settingAValueChangesOneLineAndAppliesIt() throws Exception {
        assertTrue(plugin.tidyChests());
        String before = text();
        String out = run(console(), "cgc config tidy-chests false");
        assertTrue(out.contains("Set tidy-chests to false"), out);
        assertFalse(plugin.tidyChests(), "applied without /cgc reload");
        assertEquals(List.of("tidy-chests: false"), changedLines(before, text()));
        out = run(console(), "cgc config tidy-chests default");
        assertTrue(out.contains("Set tidy-chests to true (was false)"), out);
        assertTrue(plugin.tidyChests());
        assertEquals(before, text());
    }

    @Test
    void cooldownsTakeDecimalsThoughTheirDefaultsAreWhole() throws Exception {
        String out = run(console(), "cgc config greet-cooldown-minutes 0.5");
        assertTrue(out.contains("Set greet-cooldown-minutes to 0.5"), out);
        assertEquals(30_000L, plugin.greetCooldownMillis());
        out = run(console(), "cgc config alert-cooldown-minutes 1.5");
        assertTrue(out.contains("Set alert-cooldown-minutes to 1.5"), out);
        assertEquals(90_000L, plugin.alertCooldownMillis());
        assertTrue(text().contains("alert-cooldown-minutes: 1.5"));
        assertTrue(run(console(), "cgc config alert-cooldown-minutes lots").contains("Use a number"));
        assertTrue(run(console(), "cgc config carry-amount 1.5").contains("whole number"), "whole-number settings still are");
    }

    @Test
    void valuesThePluginWouldCorrectAreRefused() throws Exception {
        String before = text();
        assertTrue(run(console(), "cgc config homeless-retry-minutes 0").contains("It must be 1 or more."));
        assertTrue(run(console(), "cgc config overflow-alert-percent 150").contains("It must be 0 to 100."));
        assertTrue(run(console(), "cgc config alert-cooldown-minutes 0").contains("It must be 0.1 or more."));
        String out = run(console(), "cgc config golem-toggle-item null");
        assertTrue(out.contains("'null'"), out);
        assertFalse(out.contains("Set golem-toggle-item"), out);
        assertTrue(run(console(), "cgc config disabled-worlds null").contains("'null'"));
        assertEquals(before, text());
    }

    @Test
    void aNumberTooBigForAWholeNumberIsRefusedNotCutDown() throws Exception {
        String before = text();
        String out = run(console(), "cgc config search-distance 4294967328");
        assertTrue(out.contains("search-distance wasn't changed"), out);
        assertTrue(run(console(), "cgc config carry-amount 4294967297").contains("It must be 1 to 64."));
        assertEquals(before, text());
    }

    @Test
    void theSameValueAgainChangesNothing() throws Exception {
        String before = text();
        assertTrue(run(console(), "cgc config tidy-chests on").contains("already true"));
        assertEquals(before, text());
    }

    @Test
    void aValueTheReloadRefusesIsPutBack() throws Exception {
        int carry = plugin.carryAmount();
        String before = text();
        String out = run(console(), "cgc config carry-amount 99");
        assertTrue(out.contains("carry-amount wasn't changed (it's still " + carry + ")"), out);
        assertTrue(out.contains("  It must be 1 to 64."), out);
        assertFalse(out.contains("99"), "the value just typed isn't repeated: " + out);
        assertFalse(out.contains("using 64"), "the refused value's fallback isn't used, so isn't mentioned: " + out);
        assertEquals(before, text());
        assertEquals(carry, plugin.carryAmount());
        assertTrue(plugin.settingWarnings().isEmpty(), "the warning went with the value: " + plugin.settingWarnings());
    }

    /** What reaches the server console (the plugin logger's parent) while running a command. */
    private List<String> console(String line) {
        List<String> seen = new ArrayList<>();
        java.util.logging.Handler h = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord r) {
                seen.add(r.getLevel() + " " + r.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        java.util.logging.Logger parent = plugin.getLogger().getParent();
        parent.addHandler(h);
        try {
            run(console(), line);
        } finally {
            parent.removeHandler(h);
        }
        return seen;
    }

    @Test
    void aRefusedValuesWarningIsNotLoggedAsIfItWereUsed() {
        List<String> seen = console("cgc config carry-amount -1");
        assertFalse(seen.stream().anyMatch(l -> l.contains("using 1")), "nothing used 1: " + seen);
        assertTrue(seen.stream().anyMatch(l -> l.startsWith("INFO ") && l.contains("carry-amount")
                && l.contains("wasn't changed")), seen.toString());
        seen = console("cgc config disabled-worlds future_world");
        assertTrue(seen.stream().anyMatch(l -> l.startsWith("WARNING disabled-worlds: no world named 'future_world'")),
                "a value kept with a warning still logs it: " + seen);
        assertTrue(seen.stream().anyMatch(l -> l.contains("set disabled-worlds to")), seen.toString());
    }

    @Test
    void aRefusedChoiceDoesNotSayWhatWouldBeUsedInstead() throws Exception {
        String before = text();
        String out = run(console(), "cgc config match-mode some");
        assertTrue(out.contains("match-mode wasn't changed (it's still all)"), out);
        assertTrue(out.contains("  It must be 'all' or 'any'."), out);
        assertFalse(out.contains("using"), out);
        assertEquals(before, text());
    }

    @Test
    void aListWithABadEntryIsRefusedWholeNotPartlyIgnored() throws Exception {
        String before = text();
        String out = run(console(), "cgc config furnace-fuel coal, dirt");
        assertTrue(out.contains("furnace-fuel wasn't changed (it's still "), out);
        assertTrue(out.contains("  dirt doesn't burn in a furnace."), out);
        assertFalse(out.contains("ignored"), "the whole list was put back, not just dirt: " + out);
        assertEquals(before, text());
    }

    @Test
    void refusedSaysWhyWithoutRepeatingTheNameOrTheValue() {
        assertEquals("It must be 1 to 64.",
                ConfigCommand.refused("carry-amount", "carry-amount must be 1 to 64 (it's 99); using 64."));
        assertEquals("It must be 0 (no limit) or more.", ConfigCommand.refused("fetchers-per-overflow-chest",
                "fetchers-per-overflow-chest must be 0 (no limit) or more (it's -1); using 4."));
        assertEquals("It must be 2 to 5 (chest rows).",
                ConfigCommand.refused("deliver-reach", "deliver-reach must be 2 to 5 (chest rows); using 5."));
        assertEquals("'box' isn't one of chest, trapped_chest, barrel, shulker_box.",
                ConfigCommand.refused("destination-containers",
                        "destination-containers: 'box' isn't one of chest, trapped_chest, barrel, shulker_box; ignored."));
        assertEquals("It's empty: golems won't put items anywhere.", ConfigCommand.refused("destination-containers",
                "destination-containers is empty: golems won't put items anywhere."));
        assertEquals("config.yml has a mistake.", ConfigCommand.refused("carry-amount", "config.yml has a mistake."));
    }

    @Test
    void aWorldThatDoesNotExistYetIsKeptWithTheWarning() throws Exception {
        String out = run(console(), "cgc config disabled-worlds future_world");
        assertTrue(out.contains("Set disabled-worlds to [future_world]"), out);
        assertTrue(out.contains("no world named 'future_world'"), out);
        assertTrue(text().contains("disabled-worlds: [future_world]"));
    }

    @Test
    void wrongNamesAndTypesAreRefusedWithoutTouchingTheFile() throws Exception {
        String before = text();
        assertTrue(run(console(), "cgc config tidy-chest false").contains("did you mean tidy-chests?"));
        assertTrue(run(console(), "cgc config groups x").contains("groups.yml"));
        assertTrue(run(console(), "cgc config tidy-chests maybe").contains("true or false"));
        assertTrue(run(console(), "cgc config carry-amount lots").contains("whole number"));
        assertEquals(before, text());
    }

    @Test
    void aConfigWithAMistakeIsLeftAlone() throws Exception {
        Files.writeString(config().toPath(), text() + "\nbroken: [unclosed\n", StandardCharsets.UTF_8);
        String before = text();
        assertTrue(run(console(), "cgc config tidy-chests false").contains("has a mistake"));
        assertEquals(before, text());
    }

    @Test
    void aConfigThatIsNotUtf8IsLeftAloneAndSaysWhy() throws Exception {
        byte[] start = "# caf".getBytes(StandardCharsets.UTF_8);
        byte[] rest = ("\n" + text()).getBytes(StandardCharsets.UTF_8);
        byte[] before = new byte[start.length + 1 + rest.length];
        System.arraycopy(start, 0, before, 0, start.length);
        before[start.length] = (byte) 0xE9; // é in Windows-1252
        System.arraycopy(rest, 0, before, start.length + 1, rest.length);
        Files.write(config().toPath(), before);
        String out = run(console(), "cgc config tidy-chests false");
        assertTrue(out.contains("config.yml isn't saved as UTF-8"), out);
        assertTrue(java.util.Arrays.equals(before, Files.readAllBytes(config().toPath())));
        assertTrue(plugin.tidyChests());
    }

    @Test
    void withoutAValueItShowsTheSetting() {
        String out = run(console(), "cgc config carry-amount");
        assertTrue(out.contains("carry-amount: "), out);
        assertTrue(out.contains("/cgc config carry-amount <value>"), out);
    }

    @Test
    void onlyAdminsMayUseIt() throws Exception {
        PlayerMock player = server.addPlayer();
        String before = text();
        assertFalse(run(player, "cgc config tidy-chests false").contains("Set tidy-chests"));
        assertEquals(before, text());
        PlayerMock admin = server.addPlayer();
        admin.addAttachment(plugin, "coppergolemclerk.admin", true);
        assertTrue(run(admin, "cgc config tidy-chests false").contains("Set tidy-chests to false"));
    }

    @Test
    void tabCompletionOffersSettingsThenValues() {
        ConfigCommand c = new ConfigCommand(plugin);
        assertTrue(c.suggest(new String[] {"config", "tidy-"}).contains("tidy-chests"));
        assertFalse(c.suggest(new String[] {"config", ""}).contains("groups"));
        assertEquals(List.of("true", "false", "default"), c.suggest(new String[] {"config", "tidy-chests", ""}));
        List<String> carry = c.suggest(new String[] {"config", "carry-amount", ""});
        assertEquals(List.of(Integer.toString(plugin.carryAmount()), "default"), carry);
    }

    @Test
    void valuesYamlWouldMisreadAreQuoted() throws Exception {
        for (String raw : new String[] {"#any", "*stick", "-", ":", "stick:", "yes", "Off"}) {
            String text = ConfigCommand.yamlValue("text", raw);
            org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
            y.loadFromString("k: " + text + "\n");
            assertEquals(raw, y.getString("k"), raw + " written as " + text);
        }
        String list = ConfigCommand.yamlValue(java.util.List.of("chest"), "#barrel, barrel");
        org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
        y.loadFromString("k: " + list + "\n");
        assertEquals(java.util.List.of("#barrel", "barrel"), y.getStringList("k"));
        assertEquals("barrel", ConfigCommand.yamlValue("text", "barrel"), "ordinary words stay unquoted");
        assertEquals("minecraft:stone", ConfigCommand.yamlValue("text", "minecraft:stone"));
    }

    @Test
    void worldNamesYamlWouldReadAsNumbersOrDatesStayText() throws Exception {
        // Written bare, YAML read these back as 7, 31, 1000, 90 and a date (dropped by getStringList);
        // "._" (found by a longer fuzz run) wasn't valid YAML at all.
        String[] names = {"007", "0x1f", "1_000", "1:30", "2026-12-20", "16", ".inf", "1.5", "._"};
        String list = ConfigCommand.yamlValue(java.util.List.of(), String.join(" ", names));
        org.bukkit.configuration.file.YamlConfiguration y = new org.bukkit.configuration.file.YamlConfiguration();
        y.loadFromString("k: " + list + "\n");
        assertEquals(java.util.List.of(names), y.getStringList("k"), "written as " + list);
        assertEquals("world_nether", ConfigCommand.yamlValue("text", "world_nether"), "ordinary names stay unquoted");
        assertEquals("[world, world_the_end]", ConfigCommand.yamlValue(java.util.List.of(), "world world_the_end"));
    }

    // ---- a config.yml the server can't read or write

    /** Root ignores file permissions, so there's nothing to see then. */
    private static boolean isRoot() {
        return "root".equals(System.getProperty("user.name"));
    }

    @Test
    void aReadOnlyConfigIsRefusedAndTheSettingStays() throws Exception {
        String before = text();
        assertTrue(config().setWritable(false));
        String out = run(console(), "cgc config find-radius 20");
        config().setWritable(true);
        if (!isRoot()) {
            assertTrue(out.contains("config.yml can't be written (check its permissions), so find-radius wasn't changed."), out);
            assertEquals(before, text());
            assertEquals(32, plugin.findRadius());
        }
    }

    @Test
    void aConfigThatCantBeReadIsReported() throws Exception {
        assertTrue(config().setReadable(false));
        String out = run(console(), "cgc config find-radius 20");
        config().setReadable(true);
        if (!isRoot()) {
            assertTrue(out.contains("config.yml couldn't be read ("), out);
            assertEquals(32, plugin.findRadius());
        }
    }

    @Test
    void aFailedWriteIsReportedAndTheOldFileStays() throws Exception {
        String before = text();
        File folder = plugin.getDataFolder();
        assertTrue(folder.setWritable(false)); // as on a full disk: the new copy can't be made
        String out = run(console(), "cgc config find-radius 20");
        folder.setWritable(true);
        if (!isRoot()) {
            assertTrue(out.contains("config.yml couldn't be written ("), out);
            assertEquals(before, text());
            assertEquals(32, plugin.findRadius());
        }
    }
}
