package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * /cgc route: where golems standing at a container would take an item, and why. It runs the
 * same chest scan a golem does (HomeFinder.homesAt) and picks in the same order SortListener
 * does; the reasons come from ChestMatcher.
 */
final class RouteReport {

    private static final int MAX_TIED = 5;
    private static final int MAX_LOST = 3;
    private static final int MAX_FULL = 3;
    /** A chest this far away that has no label of its own gets a hint to label a nearer one. */
    private static final int FAR = 16;

    private final CopperGolemClerk plugin;
    private final ChestMatcher matcher;

    RouteReport(CopperGolemClerk plugin, ChestMatcher matcher) {
        this.plugin = plugin;
        this.matcher = matcher;
    }

    /** A chest in the report: where, how far (sideways), and the matcher's reason. */
    private record Entry(Block block, double distance, ChestMatcher.Match match) {
        String where() {
            return block.getX() + " " + block.getY() + " " + block.getZ();
        }
    }

    void report(CommandSender to, Block at, ItemStack item) {
        report(to, at, item, b -> true);
    }

    /** visible: the chests this sender may see named; others are listed without where they are or what they hold. */
    void report(CommandSender to, Block at, ItemStack item, java.util.function.Predicate<Block> visible) {
        this.visible = visible;
        try {
            route(to, at, item);
        } finally {
            this.visible = b -> true;
        }
    }

    private java.util.function.Predicate<Block> visible = b -> true;

    private void route(CommandSender to, Block at, ItemStack item) {
        String name = item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        Location from = at.getLocation().add(0.5, 0, 0.5);
        say(to, NamedTextColor.GOLD, "Golems at " + at.getX() + " " + at.getY() + " " + at.getZ() + " with " + name + ":");
        if (!plugin.enabledIn(at.getWorld())) {
            say(to, NamedTextColor.YELLOW, "Copper Golem Clerk is off in this world (disabled-worlds): golems act as in vanilla here.");
            return;
        }
        ItemStack one = item.asOne();
        HomeFinder.Homes homes = plugin.sortListener().homes().homesAt(from, one);
        Routed routed = routed(from, one, homes, to);
        List<Entry> pick = routed.pick();
        List<Entry> highOnly = routed.highOnly();
        String kind = routed.kind();

        if (pick.isEmpty()) {
            say(to, NamedTextColor.RED, "No chest in range takes " + name + " (search-distance " + HomeFinder.searchDistance() + ").");
            say(to, NamedTextColor.YELLOW, "Label a chest for it, for example with a sign saying [" + name + "], or add an [Overflow] chest."
                    + (plugin.returnUnsortableItems()
                    ? " Until then return-unsortable-items has golems take it back to where they found it."
                    : " Until then golems keep holding it (return-unsortable-items is off)."));
        } else {
            if (pick.size() == 1) {
                say(to, NamedTextColor.GREEN, "They take it to " + kind + ":");
            } else {
                say(to, NamedTextColor.GREEN, "They take it to " + kind + ". " + pick.size() + " tie, and vanilla picks the nearest"
                        + " one it hasn't tried" + (pick.size() > MAX_TIED ? " (nearest " + MAX_TIED + " shown)" : "") + ":");
            }
            for (Entry e : pick.subList(0, Math.min(MAX_TIED, pick.size()))) {
                say(to, NamedTextColor.AQUA, "  " + line(e));
            }
            Entry nearest = pick.getFirst();
            ChestMatcher.Kind k = nearest.match().kind();
            boolean unlabelled = k == ChestMatcher.Kind.EXACT || k == ChestMatcher.Kind.GROUP || k == ChestMatcher.Kind.EMPTY;
            if (unlabelled && nearest.distance() > FAR) {
                say(to, NamedTextColor.YELLOW, "That chest has no label. Label a chest nearer for " + name + " to keep it closer.");
            }
        }

        if (!highOnly.isEmpty()) {
            say(to, NamedTextColor.WHITE, "Also qualify, but out of vanilla's reach (used only if nothing nearer qualifies; the plugin walks the golem there):");
            for (Entry e : highOnly.subList(0, Math.min(MAX_LOST, highOnly.size()))) {
                say(to, NamedTextColor.GRAY, "  " + line(e));
            }
            if (highOnly.size() > MAX_LOST) {
                say(to, NamedTextColor.GRAY, "  ... and " + (highOnly.size() - MAX_LOST) + " more");
            }
        }

        // Chests that match but lose to a more specific one.
        Set<HomeFinder.Pos> lost = new HashSet<>(homes.allMatching());
        lost.removeAll(homes.matching());
        if (plugin.preferMatchingChests() && !lost.isEmpty()) {
            List<Entry> list = entries(from, lost, one);
            say(to, NamedTextColor.WHITE, "Also match, but a more specific chest wins:");
            for (Entry e : list.subList(0, Math.min(MAX_LOST, list.size()))) {
                say(to, NamedTextColor.GRAY, "  " + line(e));
            }
            if (list.size() > MAX_LOST) {
                say(to, NamedTextColor.GRAY, "  ... and " + (list.size() - MAX_LOST) + " more");
            }
        }

        Skipped skipped = skipped(from, one);
        List<Entry> full = skipped.full();
        if (!full.isEmpty()) {
            say(to, NamedTextColor.WHITE, "Skipped, no room:");
            for (Entry e : full.subList(0, Math.min(MAX_FULL, full.size()))) {
                say(to, NamedTextColor.GRAY, "  " + line(e));
            }
            if (full.size() > MAX_FULL) {
                say(to, NamedTextColor.GRAY, "  ... and " + (full.size() - MAX_FULL) + " more");
            }
        }

        List<Entry> fed = skipped.hopperFed();
        if (!fed.isEmpty()) {
            say(to, NamedTextColor.WHITE, "Skipped, a hopper fills it (hopper-fed-chests: labels-only; add a label to have golems fill it too):");
            for (Entry e : fed.subList(0, Math.min(MAX_FULL, fed.size()))) {
                say(to, NamedTextColor.GRAY, "  " + (visible.test(e.block()) ? e.where() + ", " + GolemFinder.blocks(Math.round(e.distance())) : Claims.HIDDEN));
            }
            if (fed.size() > MAX_FULL) {
                say(to, NamedTextColor.GRAY, "  ... and " + (fed.size() - MAX_FULL) + " more");
            }
        }
        say(to, NamedTextColor.DARK_GRAY, "A golem that recently failed to reach a chest may skip it for a while.");
    }

    /** What golems at from would do with one of an item: the chests they take it to, and the high ones that also qualify. */
    private record Routed(List<Entry> pick, List<Entry> highOnly, String kind) {
    }

    /** to: told about prefer-matching-chests being off, or null to say nothing. */
    private Routed routed(Location from, ItemStack one, HomeFinder.Homes homes, CommandSender to) {
        List<Entry> pick;
        List<Entry> highOnly = List.of();
        String kind;
        if (!plugin.preferMatchingChests()) {
            Set<HomeFinder.Pos> all = new HashSet<>(homes.allMatching());
            all.addAll(homes.overflow());
            if (plugin.allowEmptyChests()) {
                all.addAll(homes.empty());
            }
            pick = entries(from, all, one);
            kind = "a chest that takes it";
            if (to != null) {
                say(to, NamedTextColor.YELLOW, "prefer-matching-chests is off: vanilla picks, so any of these can win.");
            }
        } else {
            SortListener.Pick chosen = SortListener.choose(homes, plugin.allowEmptyChests(), plugin.overflowBeforeEmpty());
            Set<HomeFinder.Pos> low = homes.high().isEmpty() ? chosen.set() : SortListener.lowOf(chosen.set(), homes.high());
            if (!homes.high().isEmpty() && low.isEmpty() && !chosen.set().isEmpty()) {
                highOnly = entries(from, chosen.set(), one); // the plugin walks the golem there itself
                low = Set.of();
            } else {
                highOnly = entries(from, homes.high().isEmpty() ? Set.of() : intersect(chosen.set(), homes.high()), one);
            }
            pick = entries(from, low, one);
            kind = chosen.kind().equals("matching chest") ? "a matching chest"
                    : chosen.kind().equals("overflow chest") ? "an overflow chest (no chest matches)" : "an empty chest (no chest matches)";
        }
        if (!highOnly.isEmpty() && pick.isEmpty()) {
            pick = highOnly;
            highOnly = List.of();
            kind += " out of vanilla's reach (nothing nearer qualifies, so the plugin walks the golem there)";
        }
        return new Routed(pick, highOnly, kind);
    }

    /**
     * One line for /cgc check with an item in hand: the chest golems sorting where the player
     * stands would take it to, or that none takes it.
     */
    void nearest(CommandSender to, Location from, ItemStack item, java.util.function.Predicate<Block> visible) {
        if (!plugin.enabledIn(from.getWorld())) {
            return;
        }
        String name = item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        ItemStack one = item.asOne();
        Routed routed = routed(from, one, plugin.sortListener().homes().homesAt(from, one), null);
        if (routed.pick().isEmpty()) {
            say(to, NamedTextColor.YELLOW, "No chest in range of here takes " + name + ": golems here would "
                    + (plugin.returnUnsortableItems() ? "take it back to where they found it." : "keep holding it."));
            return;
        }
        Entry e = routed.pick().getFirst();
        this.visible = visible;
        try {
            say(to, NamedTextColor.GREEN, "Golems sorting here would take it to " + routed.kind() + ": " + line(e)
                    + (routed.pick().size() > 1 ? " (or one of " + (routed.pick().size() - 1) + " more that tie)" : ""));
        } finally {
            this.visible = b -> true;
        }
        say(to, NamedTextColor.GRAY, "Look at a copper chest and run /cgc route for the full picture.");
    }

    private static Set<HomeFinder.Pos> intersect(Set<HomeFinder.Pos> a, Set<HomeFinder.Pos> b) {
        Set<HomeFinder.Pos> out = new HashSet<>(a);
        out.retainAll(b);
        return out;
    }

    private String line(Entry e) {
        if (!visible.test(e.block())) {
            return Claims.HIDDEN;
        }
        return e.where() + ", " + GolemFinder.blocks(Math.round(e.distance())) + ": " + e.match().reason();
    }

    /** One entry per chest (a double chest once, by its nearer half), nearest first. */
    private List<Entry> entries(Location from, Set<HomeFinder.Pos> positions, ItemStack item) {
        List<Entry> out = new ArrayList<>();
        Set<HomeFinder.Pos> seen = new HashSet<>();
        for (HomeFinder.Pos p : positions) {
            if (seen.contains(p)) {
                continue;
            }
            Block block = from.getWorld().getBlockAt(p.x(), p.y(), p.z());
            if (!(block.getState(false) instanceof Container container)) {
                continue;
            }
            Inventory inv = container.getInventory();
            Set<HomeFinder.Pos> halves = HomeFinder.halvesOf(inv, block);
            seen.addAll(halves);
            Block nearest = block;
            for (HomeFinder.Pos h : halves) {
                if (positions.contains(h) && flat(from, h) < flat(from, HomeFinder.Pos.of(nearest))) {
                    nearest = from.getWorld().getBlockAt(h.x(), h.y(), h.z());
                }
            }
            out.add(new Entry(nearest, flat(from, HomeFinder.Pos.of(nearest)), matcher.classify(item, inv)));
        }
        out.sort(Comparator.comparingDouble(Entry::distance).thenComparingInt(e -> e.block().getX())
                .thenComparingInt(e -> e.block().getZ()));
        return out;
    }

    /**
     * Chests in range that golems skip for this item: full ones that take it by label, contents
     * or [Overflow]; and unlabelled ones a hopper fills that would otherwise take it by contents
     * (or, with allow-empty-chests, by being empty).
     */
    private record Skipped(List<Entry> full, List<Entry> hopperFed) {
    }

    private Skipped skipped(Location from, ItemStack item) {
        List<Entry> out = new ArrayList<>();
        List<Entry> fed = new ArrayList<>();
        Set<HomeFinder.Pos> seen = new HashSet<>();
        for (BlockState state : HomeFinder.containersInRange(from, false, HomeFinder::isDestination)) {
            if (!(state instanceof Container container) || !seen.add(HomeFinder.Pos.of(state.getBlock()))) {
                continue;
            }
            Inventory inv = container.getInventory();
            seen.addAll(HomeFinder.halvesOf(inv, state.getBlock()));
            if (HomeFinder.isLocked(state) || HomeFinder.refuses(state.getType(), item.getType())) {
                continue;
            }
            ChestMatcher.Match match = matcher.classify(item, inv);
            if ((match.kind().isHome() || match.kind() == ChestMatcher.Kind.OVERFLOW) && !ChestMatcher.hasRoom(item, inv)) {
                out.add(new Entry(state.getBlock(), flat(from, HomeFinder.Pos.of(state.getBlock())), match));
            } else if (match.kind() == ChestMatcher.Kind.HOPPER_FED && (plugin.allowEmptyChests() || !inv.isEmpty())) {
                fed.add(new Entry(state.getBlock(), flat(from, HomeFinder.Pos.of(state.getBlock())), match));
            }
        }
        out.sort(Comparator.comparingDouble(Entry::distance));
        fed.sort(Comparator.comparingDouble(Entry::distance));
        return new Skipped(out, fed);
    }

    private static double flat(Location from, HomeFinder.Pos p) {
        return Math.hypot(p.x() + 0.5 - from.getX(), p.z() + 0.5 - from.getZ());
    }

    private static void say(CommandSender to, NamedTextColor color, String text) {
        to.sendMessage(Component.text(text, color));
    }
}
