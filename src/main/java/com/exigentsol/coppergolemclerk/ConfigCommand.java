package com.exigentsol.coppergolemclerk;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.LogRecord;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * /cgc config <setting> <value> (admins and the console): changes one setting in config.yml
 * and reloads. Only that setting's line changes; comments and every other line stay as they
 * are. A value the reload rejects (it warns about the setting) is put back, so the file never
 * keeps a value the plugin isn't using.
 */
final class ConfigCommand {

    /** Settings whose warning doesn't mean the value was refused (a world that doesn't exist yet). */
    private static final Set<String> KEPT_WITH_WARNING = Set.of("disabled-worlds");
    /** Settings read as decimals (getDouble), though their defaults are whole numbers. */
    static final Set<String> DECIMAL = Set.of("greet-cooldown-minutes", "alert-cooldown-minutes");
    /** What a value may contain: enough for every setting, and nothing YAML would read differently. */
    private static final Pattern WORD = Pattern.compile("[A-Za-z0-9_:#*.\\-/]+");
    private static final Pattern TRAILING_COMMENT = Pattern.compile("^(.*?)(\\s+#.*)?$");

    private final CopperGolemClerk plugin;

    ConfigCommand(CopperGolemClerk plugin) {
        this.plugin = plugin;
    }

    void run(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("/cgc config <setting> <value>: change a setting in config.yml and apply"
                    + " it. Use default as the value to put the default back. /cgc settings all lists them.",
                    NamedTextColor.GRAY));
            return;
        }
        String key = args[1].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            plugin.settingsReport().report(sender, key);
            sender.sendMessage(Component.text("Change it with /cgc config " + key + " <value>.", NamedTextColor.GRAY));
            return;
        }
        YamlConfiguration shipped = plugin.shippedConfig();
        if (key.equals("groups") || key.equals("group-aliases")) {
            throw new IllegalArgumentException("Item groups and group-aliases are in groups.yml: edit it, then /cgc reload.");
        }
        if (!shipped.contains(key) || shipped.isConfigurationSection(key)) {
            String near = SettingsReport.closest(key, shipped.getKeys(false));
            throw new IllegalArgumentException("No setting named '" + key + "'"
                    + (near == null ? "." : "; did you mean " + near + "?"));
        }
        String raw = String.join(" ", List.of(args).subList(2, args.length)).trim();
        Object def = shipped.get(key);
        Object type = DECIMAL.contains(key) && def instanceof Number n ? (Object) n.doubleValue() : def;
        String value = raw.equalsIgnoreCase("default") ? yaml(def) : yamlValue(type, raw);
        set(sender, key, value);
    }

    private void set(CommandSender sender, String key, String value) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        String before;
        try {
            CopperGolemClerk.Text read = CopperGolemClerk.readText(file.toPath());
            if (!read.utf8()) {
                throw new IllegalArgumentException(CopperGolemClerk.notUtf8("config.yml") + ", so it was left alone:"
                        + " rewriting it could garble those characters. Save it as UTF-8, or change " + key
                        + " there by hand and /cgc reload.");
            }
            before = read.text();
            new YamlConfiguration().loadFromString(before);
        } catch (IOException e) {
            throw new IllegalArgumentException("config.yml couldn't be read (" + e.getMessage() + ").");
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException("config.yml has a mistake, so it was left alone: fix it, then /cgc reload.");
        }
        YamlConfiguration loaded = plugin.loadedConfig();
        String old = loaded != null && loaded.contains(key) ? SettingsReport.text(loaded.get(key)) : null;
        if (old != null && SettingsReport.same(old, SettingsReport.text(parse(value)))) {
            sender.sendMessage(Component.text(key + " is already " + old + ".", NamedTextColor.YELLOW));
            return;
        }
        Map<String, List<String>> explanations = ConfigUpgrade.explanations(plugin.shippedConfigText());
        String after = withValue(before, key, value, explanations.getOrDefault(key, List.of()));
        if (!file.canWrite()) {
            throw new IllegalArgumentException("config.yml can't be written (check its permissions), so " + key
                    + " wasn't changed.");
        }
        write(file, after);
        List<LogRecord> held = new ArrayList<>(); // logged only if the value is kept
        String problem = plugin.loadSettings(held);
        List<String> warnings = problem != null ? List.of(problem) : warningsFor(key);
        if (problem != null || (!warnings.isEmpty() && !KEPT_WITH_WARNING.contains(key))) {
            write(file, before);
            plugin.loadSettings(new ArrayList<>()); // back as it was: nothing new to log
            String stays = old != null ? old : SettingsReport.text(plugin.shippedConfig().get(key));
            sender.sendMessage(Component.text(key + " wasn't changed (it's still " + stays + "):", NamedTextColor.RED));
            List<String> reasons = new ArrayList<>();
            for (String w : warnings) {
                reasons.add(refused(key, w));
                sender.sendMessage(Component.text("  " + refused(key, w), NamedTextColor.RED));
            }
            plugin.getLogger().info(sender.getName() + " tried to set " + key + " to " + value + " with /cgc config; "
                    + key + " wasn't changed (it's still " + stays + "): " + String.join(" ", reasons));
            return;
        }
        for (LogRecord r : held) {
            plugin.getLogger().log(r);
        }
        String was = old == null ? "not in config.yml" : "was " + old;
        sender.sendMessage(Component.text("Set " + key + " to " + SettingsReport.text(parse(value)) + " (" + was
                + ") and applied it.", NamedTextColor.GREEN));
        for (String w : warnings) {
            sender.sendMessage(Component.text("  " + w, NamedTextColor.YELLOW));
        }
        plugin.getLogger().info(sender.getName() + " set " + key + " to " + value + " (" + was + ") with /cgc config.");
    }

    /**
     * A reload warning as the reason a value was refused, under "key wasn't changed (it's still X):".
     * The setting's name isn't repeated ("carry-amount must be" becomes "It must be", "furnace-fuel: dirt"
     * becomes "dirt"), nor the value just typed ("(it's 99)"), and the "; using N." or "; ignored."
     * ending goes, since the whole value was put back: N isn't used and the rest of a list isn't kept.
     */
    static String refused(String key, String warning) {
        String w = warning.replaceFirst("; (using [^;]*|ignored)\\.$", ".").replaceFirst(" \\(it's [^)]*\\)", "");
        if (w.startsWith(key + ": ")) {
            return w.substring(key.length() + 2);
        }
        if (w.startsWith(key + " is ")) {
            return "It's " + w.substring(key.length() + 4);
        }
        if (w.startsWith(key + " ")) {
            return "It " + w.substring(key.length() + 1);
        }
        return w;
    }

    private List<String> warningsFor(String key) {
        List<String> out = new ArrayList<>();
        for (String w : plugin.settingWarnings()) {
            if (w.startsWith(key + " ") || w.startsWith(key + ":")) {
                out.add(w);
            }
        }
        return out;
    }

    private void write(File file, String text) {
        try {
            DataFiles.writeKeepingOwner(file, text, plugin.getLogger()); // never cut short; owner kept where it can be
        } catch (IOException e) {
            throw new IllegalArgumentException("config.yml couldn't be written (" + e.getMessage() + ").");
        }
    }

    /** The YAML text for a value typed in game, checked against the setting's type (its default's). */
    static String yamlValue(Object def, String raw) {
        if (def instanceof Boolean) {
            return switch (raw.toLowerCase(Locale.ROOT)) {
                case "true", "on", "yes" -> "true";
                case "false", "off", "no" -> "false";
                default -> throw new IllegalArgumentException("Use true or false, not '" + raw + "'.");
            };
        }
        if (def instanceof Integer || def instanceof Long) {
            try {
                return Long.toString(Long.parseLong(raw));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Use a whole number, not '" + raw + "'.");
            }
        }
        if (def instanceof Number) {
            try {
                double d = Double.parseDouble(raw);
                if (Double.isFinite(d)) {
                    return CopperGolemClerk.plain(d); // 0.5, 1000; never 1.0E3
                }
            } catch (NumberFormatException e) {
                // said below
            }
            throw new IllegalArgumentException("Use a number, not '" + raw + "'.");
        }
        if (def instanceof List<?>) {
            String inner = raw.startsWith("[") && raw.endsWith("]") ? raw.substring(1, raw.length() - 1) : raw;
            List<String> items = new ArrayList<>();
            for (String part : inner.split("[,\\s]+")) {
                if (part.isEmpty() || part.equalsIgnoreCase("none")) {
                    continue;
                }
                items.add(word(part));
            }
            return "[" + String.join(", ", items) + "]";
        }
        return word(raw);
    }

    private static String word(String s) {
        if (s.equals("null") || s.equals("Null") || s.equals("NULL")) {
            throw new IllegalArgumentException("'" + s + "' would be read as no value at all; use default to put the"
                    + " default back.");
        }
        if (!WORD.matcher(s).matches()) {
            throw new IllegalArgumentException("'" + s + "' can't be set from here (only letters, digits and _ : # * . - /);"
                    + " edit config.yml instead, then /cgc reload.");
        }
        // YAML would read some of these as something else: #... as a comment (so no value at all),
        // *... as an alias, - and : as syntax, yes/no/on/off as true/false. Quoted, they stay text.
        boolean special = "#*-:".indexOf(s.charAt(0)) >= 0 || s.endsWith(":")
                || s.matches("(?i)true|false|yes|no|on|off|y|n|~") || !readsBackAsText(s);
        return special ? "'" + s + "'" : s; // WORD allows no quote marks, so none to escape
    }

    /**
     * True if YAML reads this, written bare, back as the same text. Not so for what it takes as a
     * number or a date: a world named 007 came back as 7, 0x1f as 31, 1_000 as 1000, 1:30 as 90,
     * and 2026-12-20 as a date, which disabled-worlds then dropped without a word.
     */
    private static boolean readsBackAsText(String s) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString("v: " + s + "\n");
        } catch (InvalidConfigurationException | RuntimeException e) {
            return false; // "._" is resolved as a float and then fails to parse: a NumberFormatException
        }
        return s.equals(y.get("v"));
    }

    /** A default as YAML text. */
    static String yaml(Object def) {
        if (def instanceof List<?> list) {
            List<String> items = new ArrayList<>();
            for (Object o : list) {
                items.add(String.valueOf(o));
            }
            return "[" + String.join(", ", items) + "]";
        }
        return String.valueOf(def);
    }

    private static Object parse(String yamlValue) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString("v: " + yamlValue);
        } catch (InvalidConfigurationException e) {
            return yamlValue;
        }
        return y.get("v");
    }

    /**
     * config.yml's text with this setting's line set to the value: a comment at the end of the
     * line stays, a block list under it (lines starting with a space or "-") is replaced, and a
     * setting not in the file is added at the end with its explanation. Line endings stay.
     */
    static String withValue(String text, String key, String value, List<String> explanation) {
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(List.of(text.replace("\r\n", "\n").split("\n", -1)));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!line.startsWith(key + ":")) {
                continue;
            }
            Matcher m = TRAILING_COMMENT.matcher(line.substring(key.length() + 1));
            String comment = m.matches() && m.group(2) != null ? m.group(2) : "";
            if (m.matches() && m.group(1).isBlank()) { // a block list (or nothing) under it
                while (i + 1 < lines.size() && !lines.get(i + 1).isEmpty()
                        && (lines.get(i + 1).startsWith(" ") || lines.get(i + 1).startsWith("\t")
                        || lines.get(i + 1).startsWith("-"))) {
                    lines.remove(i + 1);
                }
            }
            lines.set(i, key + ": " + value + comment);
            return String.join(nl, lines);
        }
        StringBuilder out = new StringBuilder(text.replace("\r\n", "\n"));
        if (out.length() > 0 && out.charAt(out.length() - 1) != '\n') {
            out.append('\n');
        }
        out.append('\n');
        for (String e : explanation) {
            out.append(e.isEmpty() ? "#" : "# " + e).append('\n');
        }
        out.append(key).append(": ").append(value).append('\n');
        return out.toString().replace("\n", nl);
    }

    /** Tab completion after /cgc config. */
    List<String> suggest(String[] args) {
        YamlConfiguration shipped = plugin.shippedConfig();
        List<String> out = new ArrayList<>();
        if (args.length == 2) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            for (String key : shipped.getKeys(false)) {
                if (key.startsWith(prefix) && !shipped.isConfigurationSection(key)
                        && !key.equals("groups") && !key.equals("group-aliases")) {
                    out.add(key);
                }
            }
        } else if (args.length == 3) {
            String key = args[1].toLowerCase(Locale.ROOT);
            Object def = shipped.get(key);
            List<String> options = new ArrayList<>();
            if (def instanceof Boolean) {
                options.addAll(List.of("true", "false"));
            }
            YamlConfiguration loaded = plugin.loadedConfig();
            if (def != null && !(def instanceof Boolean) && loaded != null && loaded.contains(key)) {
                options.add(yaml(loaded.get(key)).replace(" ", ""));
            }
            if (def != null) {
                options.add("default");
            }
            String prefix = args[2].toLowerCase(Locale.ROOT);
            for (String o : options) {
                if (o.toLowerCase(Locale.ROOT).startsWith(prefix) && !out.contains(o)) {
                    out.add(o);
                }
            }
        }
        return out;
    }
}
