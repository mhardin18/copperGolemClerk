package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

/**
 * /cgc find by enchantment: "looting" is every enchanted book and every piece of gear with
 * Looting, "looting_3" or "looting iii" only level 3. The names are the ones a sign label takes
 * (see EnchantmentLabels), and with the word books ("mending books", "books: a-e") only books
 * count. Unlike a label, which goes by a book's first enchantment, any enchantment on it counts.
 * A level is joined on or a Roman numeral, since a number on its own is the search distance.
 *
 * @param rule      the enchantments looked for
 * @param name      the text without the level
 * @param level     the level, or 0 for any
 * @param booksOnly leave out gear
 */
record EnchantmentSearch(ItemGroups.Rule rule, String name, int level, boolean booksOnly) {

    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private static final Pattern LEVEL = Pattern.compile("^(.*[^ _-])[ _-]+(\\d{1,3}|[ivx]+)$");

    /** The search this text means, or null if it doesn't name an enchantment. Groups and items come first. */
    static EnchantmentSearch parse(String text, ItemGroups groups) {
        String label = text.trim().toLowerCase(Locale.ROOT);
        ItemGroups.Rule whole = groups.signRule(label);
        if (whole != null) {
            return whole.byEnchantment() ? new EnchantmentSearch(whole, label, 0, EnchantmentLabels.namesBooks(label)) : null;
        }
        Matcher leveled = LEVEL.matcher(label);
        if (!leveled.matches() || EnchantmentLabels.isList(label)) {
            return null;
        }
        int level = number(leveled.group(2));
        ItemGroups.Rule rule = level < 1 ? null : groups.signRule(leveled.group(1));
        return rule == null || !rule.byEnchantment() ? null
                : new EnchantmentSearch(rule, leveled.group(1), level, EnchantmentLabels.namesBooks(leveled.group(1)));
    }

    private static int number(String level) {
        if (Character.isDigit(level.charAt(0))) {
            return Integer.parseInt(level);
        }
        return List.of(ROMAN).indexOf(level.toUpperCase(Locale.ROOT)); // -1: not a numeral up to X
    }

    /** The enchantments on this item that the search is after, by name A to Z; empty if it has none. */
    Map<Enchantment, Integer> on(ItemStack stack) {
        Map<Enchantment, Integer> found = new TreeMap<>(ChestTidier.BY_NAME);
        if (stack.getItemMeta() instanceof EnchantmentStorageMeta book) {
            keep(book.getStoredEnchants(), found);
        } else if (!booksOnly) {
            keep(stack.getEnchantments(), found);
        }
        return found;
    }

    private void keep(Map<Enchantment, Integer> from, Map<Enchantment, Integer> to) {
        from.forEach((enchantment, has) -> {
            if (rule.enchantment().test(enchantment) && (level == 0 || level == has)) {
                to.put(enchantment, has);
            }
        });
    }

    /** "book (Looting III)" or "diamond sword (Looting I)". */
    static String describe(ItemStack stack, Map<Enchantment, Integer> found) {
        List<String> names = new ArrayList<>();
        found.forEach((enchantment, has) -> names.add(EnchantmentLabels.title(ChestTidier.sortName(enchantment))
                + (has == 1 && enchantment.getMaxLevel() == 1 ? "" : " " + roman(has))));
        return (isBook(stack) ? "book" : stack.getType().getKey().getKey().replace('_', ' '))
                + " (" + String.join(", ", names) + ")";
    }

    static boolean isBook(ItemStack stack) {
        return stack.getItemMeta() instanceof EnchantmentStorageMeta;
    }

    /** What is looked for: "Looting", "Looting III", "one of Mending, Aqua Affinity". */
    String what() {
        return EnchantmentLabels.what(rule) + (level == 0 ? "" : " " + roman(level));
    }

    static String roman(int level) {
        return level > 0 && level < ROMAN.length ? ROMAN[level] : String.valueOf(level);
    }

    /**
     * For "/cgc find looting 3", where the 3 was taken as the distance but may have been meant as
     * the level: how to ask for the level. Null if it can't have been one.
     */
    String levelHint(Integer askedRadius) {
        if (askedRadius == null || level != 0 || EnchantmentLabels.isList(name)) {
            return null;
        }
        for (Enchantment e : EnchantmentLabels.enchantments()) {
            if (rule.enchantment().test(e) && e.getMaxLevel() > 1 && askedRadius <= e.getMaxLevel()) {
                return askedRadius + " was taken as the distance in blocks. For level " + roman(askedRadius) + ": /cgc find "
                        + name.replace(' ', '_') + "_" + askedRadius;
            }
        }
        return null;
    }

    /** Names for tab completion: "looting", and after "looting_" its levels. */
    static List<String> suggestions(String prefix) {
        List<String> out = new ArrayList<>();
        for (Enchantment e : EnchantmentLabels.enchantments()) {
            String name = ChestTidier.sortName(e).replace(' ', '_');
            if (name.startsWith(prefix)) {
                out.add(name);
            } else if (e.getMaxLevel() > 1 && prefix.startsWith(name + "_")) {
                for (int i = 1; i <= Math.min(10, e.getMaxLevel()); i++) {
                    if ((name + "_" + i).startsWith(prefix)) {
                        out.add(name + "_" + i);
                    }
                }
            }
        }
        out.sort(null);
        return out;
    }
}
