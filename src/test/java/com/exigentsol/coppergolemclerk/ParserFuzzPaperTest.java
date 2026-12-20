package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Fuzz tests for the text parsers: sign labels, enchantment labels, /cgc find and /cgc golems words,
 * /cgc config values, golem-toggle-item and groups.yml. Fixed seeds, so a failure repeats.
 *
 * A parser may return null or throw IllegalArgumentException (how commands report bad input);
 * anything else escaping, or a single case taking over SLOW_MS, is a failure. Each distinct
 * failure (exception type + top stack frame) is reported once, with the shortest input that hit it.
 */
class ParserFuzzPaperTest extends PaperTest {

    private static final int CASES = 3000;
    private static final long SLOW_MS = 500;

    private static final String[] NASTY = {
        "[", "]", "(", ")", "#", "*", ":", ",", "-", "_", " ", "  ", "\t", "\n", "é", "😀", "‏",
        "‮", "​", "﻿", "§", "§a", "§l", "&", "@", "\\", "\\E", "\\Q", "$", "^", ".", "?", "+", "|",
        "{", "}", "'", "\"", "%", "~", "/", "0", "1", "9", "13", "-1", "64", "2147483648", "٣", "a", "z", "A", "Z",
        "s", "es", "ies", "of", "the", "only", "books:", "bk:", "Bks:", "book", "books", "bk", "overflow",
        "no golems", "no-golems", "fuel", "furnace supply", "minecraft:", "#minecraft:", "null", "~", "yes", "no",
    };

    private Random random;
    private List<String> realNames;

    private String[] realNames() {
        if (realNames == null) {
            List<String> names = new ArrayList<>();
            for (Material m : Material.values()) {
                if (!m.isLegacy() && m.isItem()) {
                    names.add(m.name().toLowerCase(Locale.ROOT).replace('_', random.nextBoolean() ? ' ' : '_'));
                }
            }
            names.addAll(plugin.groups().groupNames());
            for (Enchantment e : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)) {
                names.add(ChestTidier.sortName(e));
            }
            names.addAll(List.of("logs", "#logs", "#planks", "@edible", "@fuel", "*_ore", "oak log", "stew", "rails",
                    "mending", "bane", "binding", "vanishing", "projectile", "curse", "curses", "a-z", "s*", "c-h",
                    "ri*-sw*", "so*-u", "f*", "fi*", "silk-touch"));
            realNames = names;
        }
        return realNames.toArray(new String[0]);
    }

    /** A random nasty string: tokens from NASTY and real names, sometimes empty or very long. */
    private String nasty() {
        int roll = random.nextInt(100);
        if (roll < 3) {
            return "";
        }
        int tokens = roll < 8 ? 100 + random.nextInt(400) : 1 + random.nextInt(8);
        String[] real = realNames();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < tokens; i++) {
            if (random.nextInt(3) == 0) {
                out.append(real[random.nextInt(real.length)]);
            } else {
                out.append(NASTY[random.nextInt(NASTY.length)]);
            }
        }
        return out.toString();
    }

    /** A label-ish string: like nasty(), often with a book-list prefix or an Only. */
    private String labelish() {
        String s = nasty();
        return switch (random.nextInt(6)) {
            case 0 -> (random.nextBoolean() ? "Books: " : "bk:") + s;
            case 1 -> "Only " + s;
            case 2 -> s + (random.nextBoolean() ? " books" : " bk");
            default -> s;
        };
    }

    /** Failures by "Exception at file:line", each with its shortest input. */
    private final Map<String, String> failures = new TreeMap<>();

    private <T> void fuzz(String what, long seed, int cases, Supplier<T> input, Consumer<T> parser) {
        random = new Random(seed);
        assertTimeoutPreemptively(Duration.ofSeconds(120), () -> {
            for (int i = 0; i < cases; i++) {
                T in = input.get();
                long start = System.nanoTime();
                try {
                    parser.accept(in);
                } catch (IllegalArgumentException e) {
                    if (e.getMessage() == null || e.getMessage().isBlank()) {
                        record(what + ": IllegalArgumentException without a message", in);
                    }
                } catch (Throwable t) {
                    StackTraceElement top = t.getStackTrace().length > 0 ? t.getStackTrace()[0] : null;
                    record(what + ": " + t.getClass().getSimpleName() + " at "
                            + (top == null ? "?" : top.getFileName() + ":" + top.getLineNumber()), in);
                }
                long ms = (System.nanoTime() - start) / 1_000_000;
                if (ms > SLOW_MS) {
                    record(what + ": slow (over " + SLOW_MS + " ms)", in);
                }
            }
        }, what + " didn't finish: an infinite loop or a regex catastrophe");
    }

    private void record(String failure, Object input) {
        String text = show(input);
        failures.merge(failure, text, (a, b) -> b.length() < a.length() ? b : a);
    }

    private static String show(Object input) {
        String s = input instanceof List<?> l ? l.toString() : String.valueOf(input);
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            out.append(c >= 0x20 && c < 0x7f ? String.valueOf(c) : String.format("\\u%04x", (int) c));
        }
        return out.append('"').toString();
    }

    /**
     * Failures already written up as a @Disabled bug test below: the fuzz test passes with them,
     * and fails on anything new. Remove a key here when its bug is fixed.
     */
    private static final Set<String> KNOWN = Set.of(); // all found so far are fixed: their tests are below // bugConfigValueIsNotValidYaml

    private void assertNoFailures() {
        StringBuilder msg = new StringBuilder();
        failures.forEach((k, v) -> {
            if (!KNOWN.contains(k)) {
                msg.append("\n  ").append(k).append(" <- ").append(v);
            }
        });
        assertTrue(msg.isEmpty(), "fuzz failures:" + msg);
    }

    @AfterEach
    void restoreStaticSettings() {
        HomeFinder.setDestinations(Set.of(Material.CHEST, Material.TRAPPED_CHEST));
        HomeFinder.setSearchDistance(HomeFinder.VANILLA_DISTANCE);
    }

    private int itemCount() {
        int n = 0;
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.isItem() && !m.isAir()) {
                n++;
            }
        }
        return n;
    }

    // ---- 1. ItemGroups.signRule ------------------------------------------------------------------

    /**
     * True if a label is [*] (every item, as documented), maybe after a namespace the plugin drops
     * ("x:*", as for "minecraft:*").
     */
    private static boolean everything(String text) {
        String t = text.trim();
        int colon = t.indexOf(':');
        String item = (colon >= 0 ? t.substring(colon + 1) : t).trim();
        return !item.isEmpty() && item.chars().allMatch(c -> c == '*');
    }

    @Test
    void signRuleFuzz() {
        int all = itemCount();
        fuzz("signRule", 1, CASES, this::labelish, text -> {
            ItemGroups.Rule rule = plugin.groups().signRule(text);
            if (rule != null && !rule.byEnchantment() && rule.size() >= all && !everything(text)) {
                record("signRule: label matches every item", text);
            }
        });
        assertNoFailures();
    }

    /** Item patterns with many stars: Pattern.quote + ".*" must not backtrack for ages on item names. */
    @Test
    void signRulePatternFuzz() {
        String letters = "abceilnorst_ *-";
        fuzz("signRule pattern", 13, CASES, () -> {
            StringBuilder out = new StringBuilder();
            for (int i = 2 + random.nextInt(60); i > 0; i--) {
                out.append(random.nextInt(3) == 0 ? '*' : letters.charAt(random.nextInt(letters.length())));
            }
            return out.toString(); // runs of stars included: they used to backtrack for seconds (bugStarRunBacktracksForever)
        }, text -> plugin.groups().signRule(text));
        assertNoFailures();
    }

    // ---- 2. ChestLabels.labelTexts and the sign read --------------------------------------------

    @Test
    void labelTextsFuzz() {
        fuzz("labelTexts", 2, CASES * 2, () -> {
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                String s = nasty();
                lines.add(switch (random.nextInt(5)) {
                    case 0 -> "[" + s + "]";
                    case 1 -> "[" + s;
                    case 2 -> s + "]";
                    default -> s;
                });
            }
            return lines;
        }, lines -> {
            List<String> unclosed = new ArrayList<>();
            for (String label : ChestLabels.labelTexts(lines, unclosed)) {
                if (label.contains("[") || label.contains("]")) {
                    record("labelTexts: a label with a bracket in it", lines);
                }
            }
        });
        assertNoFailures();
    }

    @Test
    void signReadFuzz() {
        org.bukkit.block.Block chest = chest(0, 0);
        int all = itemCount();
        fuzz("ChestLabels.of", 3, CASES / 2, () -> {
            String[] lines = new String[4];
            for (int i = 0; i < 4; i++) {
                String s = labelish();
                lines[i] = switch (random.nextInt(4)) {
                    case 0 -> "[" + s + "]";
                    case 1 -> "[" + s;
                    case 2 -> s + "]";
                    default -> s;
                };
            }
            return List.of(lines);
        }, lines -> {
            sign(chest, lines.toArray(new String[0]));
            ChestLabels.clearCache();
            ChestLabels.Labels labels = ChestLabels.of(inv(chest), plugin.groups(), false, true);
            for (ItemGroups.Rule r : labels.only()) {
                if (r.size() >= all) {
                    record("ChestLabels.of: [Only ...] filter matches every item", lines);
                }
            }
            for (ItemGroups.Rule r : labels.rules()) {
                if (!r.byEnchantment() && r.size() >= all && !String.join("\n", lines).matches("(?s).*[\\[:]\\s*\\*+\\s*\\].*")) {
                    record("ChestLabels.of: label matches every item", lines);
                }
            }
        });
        assertNoFailures();
    }

    // ---- 3. RadiusArgs ---------------------------------------------------------------------------

    private List<String> words() {
        int n = random.nextInt(8);
        List<String> words = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            words.add(switch (random.nextInt(4)) {
                case 0 -> Integer.toString(random.nextInt(200) - 50);
                case 1 -> NASTY[random.nextInt(NASTY.length)];
                case 2 -> random.nextBoolean() ? "all" : "world";
                default -> nasty();
            });
        }
        return words;
    }

    @Test
    void radiusArgsFuzz() {
        fuzz("parseFind", 4, CASES, this::words, w -> RadiusArgs.parseFind(w, s -> s.equals("music disc 13")));
        fuzz("parseGolems", 5, CASES, this::words, RadiusArgs::parseGolems);
        assertNoFailures();
    }

    // ---- 4. ConfigCommand.yamlValue --------------------------------------------------------------

    @Test
    void yamlValueFuzz() {
        Object[] defaults = {true, 4, 30_000L, 0.5, List.of("chest", "trapped_chest"), "bamboo"};
        fuzz("yamlValue", 6, CASES, () -> random.nextInt(4) == 0 ? "[" + nasty() + "]" : nasty(), raw -> {
            for (Object def : defaults) {
                String yaml;
                try {
                    yaml = ConfigCommand.yamlValue(def, raw);
                } catch (IllegalArgumentException e) {
                    if (e.getClass() != IllegalArgumentException.class) {
                        // A refusal is a plain IllegalArgumentException; a NumberFormatException
                        // (one is) escaping from a YAML parse is a crash the player sees as its message.
                        record("yamlValue(" + def.getClass().getSimpleName() + "): " + e.getClass().getSimpleName(), raw);
                    }
                    continue;
                }
                // What it returns is written as "key: <yaml>": YAML must read back the same type.
                YamlConfiguration y = new YamlConfiguration();
                try {
                    y.loadFromString("v: " + yaml);
                } catch (Exception e) {
                    record("yamlValue(" + def.getClass().getSimpleName() + "): result isn't valid YAML", raw);
                    continue;
                }
                Object back = y.get("v");
                // A string setting read back as a number or boolean ("9", "no") is fine: getString and
                // the reload's own checks see it. Only a value that vanishes (null) is wrong.
                boolean sameType = def instanceof List<?> ? back instanceof List<?>
                        : def instanceof String ? back != null
                        : def instanceof Boolean ? back instanceof Boolean
                        : back instanceof Number;
                if (!sameType) {
                    record("yamlValue(" + def.getClass().getSimpleName() + "): YAML reads it back as "
                            + (back == null ? "null" : back.getClass().getSimpleName()), raw);
                }
            }
        });
        assertNoFailures();
    }

    // ---- 5. golem-toggle-item, EnchantmentLabels, GroupsFile text functions ----------------------

    @Test
    void toggleItemFuzz() {
        java.util.logging.Logger quiet = java.util.logging.Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        fuzz("GolemModes.parseItem", 7, CASES, this::nasty, s -> GolemModes.parseItem(s, quiet));
        assertNoFailures();
    }

    @Test
    void enchantmentLabelsFuzz() {
        fuzz("EnchantmentLabels.rule", 8, CASES, this::labelish, EnchantmentLabels::rule);
        assertNoFailures();
    }

    @Test
    void groupsFileTextFuzz() {
        String shipped = plugin.shippedGroupsText().replace("\r\n", "\n");
        fuzz("GroupsFile.move", 9, CASES, this::yamlish, text -> {
            GroupsFile.hasGroups(text);
            GroupsFile.move(text, shipped);
        });
        assertNoFailures();
    }

    // ---- 6. groups.yml / config.yml garbage, then a reload ----------------------------------------

    /** YAML-ish garbage: keys, lists, flow lists, odd indents, and nasty strings. */
    private String yamlish() {
        StringBuilder out = new StringBuilder();
        int lines = random.nextInt(12);
        for (int i = 0; i < lines; i++) {
            String indent = random.nextInt(3) == 0 ? " ".repeat(random.nextInt(5)) : "";
            out.append(indent).append(switch (random.nextInt(9)) {
                case 0 -> "groups:";
                case 1 -> "group-aliases:";
                case 2 -> "- " + nasty();
                case 3 -> nasty() + ": [" + nasty() + ", " + nasty() + "]";
                case 4 -> nasty() + ":";
                case 5 -> "  " + nasty() + ": " + nasty();
                case 6 -> "# " + nasty();
                case 7 -> nasty();
                default -> "  - " + (random.nextBoolean() ? realNames()[random.nextInt(realNames().length)] : nasty());
            }).append(random.nextInt(10) == 0 ? "\r\n" : "\n");
        }
        return out.toString();
    }

    @Test
    void groupsYmlReloadFuzz() throws Exception {
        File file = new File(plugin.getDataFolder(), "groups.yml");
        fuzz("groups.yml reload", 10, 300, this::yamlish, text -> {
            try {
                Files.writeString(file.toPath(), text);
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            plugin.loadSettings();
            if (plugin.groups() == null) {
                record("groups.yml reload: no groups after reload", text);
            }
        });
        assertNoFailures();
    }

    /** A quoted YAML key: SnakeYAML refuses keys over 1024 characters, so nasty() is cut short. */
    private String key() {
        String k = nasty().replace("\n", " ");
        return (k.length() > 200 ? k.substring(0, 200) : k).replace("'", "''");
    }

    @Test
    void groupsYmlStructuredFuzz() throws Exception {
        File file = new File(plugin.getDataFolder(), "groups.yml");
        fuzz("groups.yml structured reload", 11, 300, () -> {
            StringBuilder out = new StringBuilder("group-aliases:\n");
            for (int i = random.nextInt(4); i > 0; i--) {
                out.append("  '").append(key()).append("': '")
                        .append(nasty().replace("'", "''").replace("\n", " ")).append("'\n");
            }
            out.append("groups:\n");
            for (int i = 1 + random.nextInt(4); i > 0; i--) {
                out.append("  '").append(key()).append("':\n");
                for (int j = random.nextInt(5); j > 0; j--) {
                    String entry = random.nextBoolean() ? realNames()[random.nextInt(realNames().length)] : nasty();
                    out.append("    - '").append(entry.replace("'", "''").replace("\n", " ")).append("'\n");
                }
            }
            return out.toString();
        }, text -> {
            try {
                Files.writeString(file.toPath(), text);
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            String problem = plugin.loadSettings();
            if (problem != null) {
                record("groups.yml structured reload: quoted YAML rejected (" + problem + ")", text);
            }
        });
        assertNoFailures();
    }

    @Test
    void configYmlReloadFuzz() throws Exception {
        File file = new File(plugin.getDataFolder(), "config.yml");
        String[] keys = {"golem-toggle-item", "destination-containers", "furnace-fuel", "carry-amount", "match-mode",
            "disabled-worlds", "search-distance", "hopper-fed-chests"};
        String base = Files.readString(file.toPath());
        fuzz("config.yml reload", 12, 400, () -> {
            String key = keys[random.nextInt(keys.length)];
            String v = nasty().replace("\n", " ");
            return switch (random.nextInt(3)) {
                case 0 -> key + ": '" + v.replace("'", "''") + "'";
                case 1 -> key + ": ['" + v.replace("'", "''") + "', '" + nasty().replace("'", "''").replace("\n", " ") + "']";
                default -> key + ": " + v;
            };
        }, line -> {
            String key = line.substring(0, line.indexOf(':'));
            try {
                Files.writeString(file.toPath(), base.replaceFirst("(?m)^" + key + ":.*$",
                        java.util.regex.Matcher.quoteReplacement(line)));
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            plugin.loadSettings();
        });
        assertNoFailures();
    }

    // ---- Bugs found by the fuzzing: each fails until fixed ----------------------------------------

    /**
     * [-] or [_] (a label that is only dashes, underscores or spaces) matches all 1657 items.
     * ItemGroups.words("-") is an empty array (split drops the empty strings), and the last try in
     * parseSignRule, containsWords(name, words), is true for every item when there are no words
     * (ItemGroups.java:319, the containsWords loop at :535). Same through a sign ("[" / "_]" joins to "[ _]").
     */
    @Test
    void bugSeparatorOnlyLabelMatchesEveryItem() {
        for (String label : List.of("-", "_", "- _ -")) {
            assertEquals(null, plugin.groups().signRule(label), "[" + label + "] names nothing");
        }
        org.bukkit.block.Block chest = chest(0, 0);
        sign(chest, "[_]");
        assertTrue(ChestLabels.of(inv(chest), plugin.groups(), false, true).rules().isEmpty(),
                "[_] on a sign is not a label for everything");
    }

    /**
     * /cgc config match-mode #any (or golem-toggle-item #stick) is accepted: yamlValue lets a leading #
     * through (ConfigCommand.WORD, ConfigCommand.java:31; word() at :188), so the line becomes
     * "match-mode: #any", a YAML comment: the value is null, the default is used without a warning,
     * and the reply says "Set match-mode to null ... and applied it." A later /cgc config of the same
     * key keeps "#any" as a trailing comment and reports the old value as "not in config.yml".
     */
    @Test
    void bugConfigValueStartingWithHashBecomesComment() throws Exception {
        String raw = "#any";
        try {
            String yaml = ConfigCommand.yamlValue("all", raw);
            YamlConfiguration y = new YamlConfiguration();
            y.loadFromString("v: " + yaml);
            assertNotNull(y.get("v"), "'" + raw + "' became '" + yaml + "', which YAML reads as a comment");
        } catch (IllegalArgumentException refused) {
            // refusing it is a fix too
        }
        server.dispatchCommand(server.getConsoleSender(), "cgc config match-mode #any");
        String reply = String.join("\n", CommandDispatchPaperTest.drain(server.getConsoleSender()));
        assertTrue(!reply.contains("to null"), reply);
        String text = Files.readString(new File(plugin.getDataFolder(), "config.yml").toPath());
        assertTrue(!text.contains("match-mode: #any"), "config.yml was left with a commented-out match-mode");
    }

    /**
     * yamlValue returns text that isn't valid YAML for values WORD allows: ":" and "-" (string
     * settings), "*stick" (an undefined alias), and "#barrel" or "barrel #chest" in a list setting
     * ("[#barrel]", "[barrel, #chest]"). The reload then fails and the value is put back, so nothing
     * breaks, but the player sees a parser error for config.yml, for "[#barrel]" even
     * "java.lang.ClassCastException: CommentEvent cannot be cast to NodeEvent" from SnakeYAML.
     * yamlValue should refuse these (IllegalArgumentException) or quote them.
     */
    @Test
    void bugConfigValueIsNotValidYaml() {
        Object[][] cases = {{"bamboo", ":"}, {"bamboo", "-"}, {"bamboo", "*stick"},
            {List.of("chest"), "#barrel"}, {List.of("chest"), "barrel #chest"}};
        for (Object[] c : cases) {
            String yaml;
            try {
                yaml = ConfigCommand.yamlValue(c[0], (String) c[1]);
            } catch (IllegalArgumentException refused) {
                continue;
            }
            YamlConfiguration y = new YamlConfiguration();
            String result = yaml;
            assertDoesNotThrow(() -> y.loadFromString("v: " + result), "'" + c[1] + "' -> '" + yaml + "'");
            assertNotEquals(null, y.get("v"), "'" + c[1] + "' -> '" + yaml + "'");
        }
    }

    /**
     * A sign label (or a groups.yml entry) with several stars in a row, like [*******q], takes the
     * server thread for over 20 seconds: parseEntry turns each * into ".*" (ItemGroups.java:218-220),
     * so "**" becomes ".*\\Q\\E.*", adjacent .* groups that backtrack exponentially on every one of the
     * 1657 item names when the match fails. Measured: 4 stars + q 0.24 s, 5 1.3 s, 6 4.8 s, 7 over 20 s.
     * The fuzz hit "*****st*ir" (0.9 s) and "******b****e***t***al  n* b-***lrol-*a" (over 2 s).
     * Collapsing runs of * before compiling (or matching without a regex) would fix it.
     */
    @Test
    void bugStarRunBacktracksForever() {
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> plugin.groups().signRule("*******q"),
                "[*******q] should be as quick as [*q]");
    }
}
