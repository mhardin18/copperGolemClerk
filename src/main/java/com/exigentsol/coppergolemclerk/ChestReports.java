package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * The read-only player commands:
 * - /cgc check while looking at a chest: what its labels mean, what it takes, whether it
 *   takes the item in your hand, and anything stopping golems from using it.
 * - /cgc overflow: what's in the [Overflow] chests around you, and why it's there: no
 *   chest for it (with a suggested sign label), its chest is full, or golems will move it.
 */
final class ChestReports {

    private static final int EXAMPLES = 6;
    /** A sign line is 90 pixels wide. */
    private static final int SIGN_WIDTH = 90;

    private final CopperGolemClerk plugin;
    private final ChestMatcher matcher;

    ChestReports(CopperGolemClerk plugin) {
        this.plugin = plugin;
        this.matcher = new ChestMatcher(plugin);
    }

    // ---- /cgc check (looking at a chest)

    /** /cgc check on a furnace, smoker or blast furnace: exactly what golems put in, take out and burn. */
    private void furnaceReport(CommandSender player, org.bukkit.block.Furnace furnace) {
        String kind = pretty(furnace.getType()).toLowerCase(java.util.Locale.ROOT);
        ItemStack stuck = plugin.sortListener().furnaces().stuckInput(furnace);
        if (stuck != null) {
            say(player, NamedTextColor.RED, "Its input slot holds " + stuck.getAmount() + " "
                    + pretty(stuck.getType()).toLowerCase(java.util.Locale.ROOT) + ", which a " + kind
                    + " can't cook. Hoppers and golems never take items out of the input slot, so it blocks the "
                    + kind + " until you take it out.");
        }
        if (!plugin.furnaceFeeding()) {
            say(player, NamedTextColor.YELLOW, "Furnace feeding is off (furnace-feeding: false): golems leave furnaces alone.");
            return;
        }
        FurnaceFeeder feeder = plugin.sortListener().furnaces();
        ChestLabels.Labels labels = feeder.labelsOf(furnace.getInventory());
        if (labels.noGolems()) {
            say(player, NamedTextColor.AQUA, "[No Golems] sign: golems leave this " + kind + " alone.");
            return;
        }
        if (!labels.hasItemRules()) {
            say(player, NamedTextColor.AQUA, "No label: golems leave this " + kind + " alone. Put a sign on it saying what to"
                    + " cook, like [raw iron], and golems will run it.");
            for (String unknown : labels.unknown()) {
                say(player, NamedTextColor.RED, "  " + ignoredLabel(unknown));
            }
            return;
        }
        if (HomeFinder.isLocked(furnace)) {
            say(player, NamedTextColor.RED, "It's locked: golems leave it alone.");
            return;
        }
        // In: what the labels cover that this kind of furnace can cook.
        java.util.Set<Material> cookable = new java.util.LinkedHashSet<>();
        for (int i = 0; i < labels.rules().size(); i++) {
            ItemGroups.Rule rule = labels.rules().get(i);
            List<Material> covered = plugin.groups().itemsMatching(rule.test());
            List<Material> ok = covered.stream().filter(m -> feeder.canSmelt(furnace.getType(), m)).toList();
            cookable.addAll(ok);
            String name = labels.names().get(i);
            if (ok.isEmpty()) {
                say(player, NamedTextColor.RED, "  " + name + ": nothing it covers can be cooked in a " + kind + ", so it adds nothing");
            } else if (ok.size() < covered.size()) {
                say(player, NamedTextColor.GRAY, "  " + name + ": " + ok.size() + " of its " + covered.size()
                        + " items can be cooked in a " + kind + "; only those go in");
            }
        }
        for (String unknown : labels.unknown()) {
            say(player, NamedTextColor.RED, "  " + ignoredLabel(unknown));
        }
        if (cookable.isEmpty()) {
            say(player, NamedTextColor.YELLOW, "Golems put nothing into it: its labels cover nothing a " + kind + " can cook.");
        } else {
            List<String> names = cookable.stream().map(m -> m.getKey().getKey().replace('_', ' ')).toList();
            say(player, NamedTextColor.AQUA, "Golems put into it (" + names.size() + (names.size() == 1 ? " item" : " items")
                    + "): " + String.join(", ", names.subList(0, Math.min(15, names.size())))
                    + (names.size() > 15 ? ", and " + (names.size() - 15) + " more" : "") + ".");
        }
        if (FurnaceFeeder.collectedByHopper(furnace.getBlock())) {
            say(player, NamedTextColor.AQUA, "A hopper (or hopper minecart) under it collects what it makes, so golems leave the output to it.");
        } else {
            say(player, NamedTextColor.AQUA, "Golems take out whatever it makes and sort it (never back into a furnace).");
        }
        say(player, NamedTextColor.AQUA, "Items to cook come only from [Furnace Supply] containers.");

        // Fuel.
        List<String> order = plugin.furnaceFuel().stream().map(m -> m.getKey().getKey().replace('_', ' ')).toList();
        say(player, NamedTextColor.AQUA, "Fuel: only from containers with a [Fuel] sign, first available of: "
                + (order.isEmpty() ? "(furnace-fuel is empty)" : String.join(", ", order)) + ".");
        Location fuelAt = furnace.getLocation().add(0.5, 0, 0.5);
        FurnaceFeeder.FuelPick pick = feeder.bestFuelNear(furnace, fuelAt, false);
        int backlog = feeder.backlogOf(furnace, fuelAt, false, null);
        say(player, NamedTextColor.AQUA, "Backlog: about " + backlog + " item" + (backlog == 1 ? "" : "s")
                + " to cook here (waiting, on the way, and its share of the [Furnace Supply] items it takes).");
        if (feeder.lavaSkipped(furnace, fuelAt, false)) {
            say(player, NamedTextColor.GRAY, "Lava buckets are used only for a backlog of " + plugin.furnaceLavaMinItems()
                    + " or more (furnace-lava-min-items); until then golems bring the next fuel on the list.");
        }
        if (pick == null) {
            say(player, NamedTextColor.YELLOW, "No [Fuel] container in golem range holds any of those: golems won't fuel it.");
        } else {
            Block src = pick.source();
            say(player, NamedTextColor.WHITE, "Golems would use " + pretty(pick.type()).toLowerCase(java.util.Locale.ROOT)
                    + " from the container at " + src.getX() + "," + src.getY() + "," + src.getZ() + ".");
        }
        var in = furnace.getInventory();
        ItemStack waiting = in.getSmelting();
        ItemStack fuel = in.getFuel();
        String now = (waiting == null || waiting.isEmpty() ? "nothing waiting" : waiting.getAmount() + " "
                + pretty(waiting.getType()).toLowerCase(java.util.Locale.ROOT) + " waiting")
                + ", fuel: " + (fuel == null || fuel.isEmpty() ? "none" : fuel.getAmount() + " "
                + pretty(fuel.getType()).toLowerCase(java.util.Locale.ROOT));
        if (fuel != null && !fuel.isEmpty() && !plugin.furnaceFuel().contains(fuel.getType())) {
            now += " (not in furnace-fuel: golems leave its fuel to you)";
        } else if (pick != null) {
            int need = feeder.fuelNeeded(furnace, pick.type());
            if (fuel != null && !fuel.isEmpty() && fuel.getType() != pick.type()) {
                now += "; golems wait for it to burn out, then switch to " + pretty(pick.type()).toLowerCase(java.util.Locale.ROOT);
            } else {
                now += need > 0 ? "; golems will bring " + need + " more (for what's waiting plus "
                        + plugin.furnaceFuelAhead() + " more items, furnace-fuel-ahead)" : "; enough fuel for what's waiting";
            }
        }
        say(player, NamedTextColor.WHITE, "Now: " + now + ".");
    }

    private static java.util.Set<HomeFinder.Pos> halvesOf(Block block, Inventory inv) {
        return HomeFinder.halvesOf(inv, block);
    }

    void checkChest(CommandSender player, Block block, ItemStack hand) {
        if (!(block.getState(false) instanceof Container container)) {
            say(player, NamedTextColor.RED, "No container at " + block.getX() + "," + block.getY() + "," + block.getZ() + ".");
            return;
        }
        Inventory inv = container.getInventory();
        List<Block> halves = ChestLabels.blocksOf(inv);
        say(player, NamedTextColor.GOLD, String.format("%s at %d,%d,%d%s: %d of %d slots used",
                pretty(block.getType()), block.getX(), block.getY(), block.getZ(),
                halves.size() > 1 ? " (double)" : "", used(inv), inv.getStorageContents().length));

        if (!plugin.enabledIn(block.getWorld())) {
            say(player, NamedTextColor.YELLOW, "Copper Golem Clerk is off in this world (disabled-worlds): golems act as in vanilla here.");
            return;
        }
        if (container instanceof org.bukkit.block.Furnace furnace) {
            furnaceReport(player, furnace);
            return;
        }
        if (Returns.isCopperChest(block.getType())) {
            ChestLabels.Labels filter = ChestLabels.filterOf(inv, plugin);
            if (ChestLabels.noGolems(inv, plugin)) {
                say(player, NamedTextColor.AQUA, "Copper chest with a [No Golems] sign: golems leave it alone.");
            } else if (!filter.only().isEmpty()) {
                say(player, NamedTextColor.AQUA, "Copper chest with a filter: golems take only these items out of it"
                        + " and leave the rest:");
                for (int i = 0; i < filter.only().size(); i++) {
                    say(player, NamedTextColor.AQUA, "  " + filter.onlyNames().get(i) + " = " + describe(filter.only().get(i)));
                }
                int left = 0;
                for (ItemStack s : inv.getStorageContents()) {
                    if (s != null && !s.isEmpty() && !filter.mayTake(s.getType())) {
                        left += s.getAmount();
                    }
                }
                if (left > 0) {
                    say(player, NamedTextColor.WHITE, left + " item" + (left == 1 ? "" : "s") + " in it don't match, so golems leave them.");
                }
            } else {
                say(player, NamedTextColor.AQUA, "Copper chest: golems take items out of it to sort them.");
            }
            for (String unknown : filter.unknown()) {
                say(player, NamedTextColor.RED, "  " + ignoredLabel(unknown));
            }
            reachNote(player, block, inv, "take-reach", plugin.takeReach());
            return;
        }
        if (!HomeFinder.isDestination(block.getType())) {
            say(player, NamedTextColor.YELLOW, "Golems don't put items in this kind of container"
                    + " (destination-containers in the config), so they ignore it.");
            return;
        }

        ChestLabels.Labels labels = matcher.labelsOf(inv);
        if (labels.noGolems()) {
            say(player, NamedTextColor.AQUA, "[No Golems] sign: golems never take from or put into this chest. Other labels on it don't count.");
            return;
        }
        for (int i = 0; i < labels.rules().size(); i++) {
            ItemGroups.Rule rule = labels.rules().get(i);
            String name = labels.names().get(i);
            say(player, NamedTextColor.AQUA, "  " + name + " = " + describe(rule));
        }
        if (labels.overflow()) {
            say(player, NamedTextColor.AQUA, "  [Overflow] = takes items that have no matching chest in range");
            say(player, NamedTextColor.AQUA, "  /cgc overflow lists what's in it and the label each item needs to get a home.");
        }
        if (labels.fuel() && plugin.furnaceFeeding()) {
            say(player, NamedTextColor.AQUA, "  [Fuel] = golems take furnace fuel from here"
                    + (labels.hasItemRules() ? "" : " (it takes nothing unless it also has an item label)"));
        }
        if (labels.supply() && plugin.furnaceFeeding()) {
            say(player, NamedTextColor.AQUA, "  [Furnace Supply] = golems take items to cook from here"
                    + (labels.hasItemRules() ? "" : " (it takes nothing unless it also has an item label)"));
        }
        if (plugin.furnaceFeeding() && HopperLines.feedsFurnace(block.getWorld(), halvesOf(block, inv))) {
            say(player, NamedTextColor.AQUA, "A hopper under it leads into a furnace (a smelter): golems never sort anything into it.");
        }
        for (String unknown : labels.unknown()) {
            say(player, NamedTextColor.RED, "  " + ignoredLabel(unknown));
        }
        for (String only : labels.onlyNames()) {
            say(player, NamedTextColor.YELLOW, "  " + only + " is a filter for copper chests (what golems take out);"
                    + " it does nothing on this chest");
        }

        if (labels.hasItemRules()) {
            say(player, NamedTextColor.WHITE, labels.overflow()
                    ? "Takes items matching a label, plus items with no other home. What's inside doesn't matter."
                    : "Takes only items matching a label. What's inside doesn't matter.");
        } else if (plugin.furnaceFeeding() && (labels.fuel() || labels.supply())) {
            say(player, NamedTextColor.WHITE, "Golems never sort anything into it; they only take "
                    + (labels.fuel() ? "fuel" : "items to cook") + " out of it.");
        } else if (plugin.furnaceFeeding() && HopperLines.feedsFurnace(block.getWorld(), halvesOf(block, inv))) {
            say(player, NamedTextColor.WHITE, "Golems never sort anything into it.");
        } else if (!labels.overflow()) {
            describeContents(player, inv);
        }

        BlockState state = block.getState(false);
        Set<HomeFinder.Pos> pos = new HashSet<>();
        halves.forEach(b -> pos.add(HomeFinder.Pos.of(b)));
        pos.add(HomeFinder.Pos.of(block));
        if (HomeFinder.cannotOpen(block.getWorld(), state, pos)) {
            say(player, NamedTextColor.RED, "Problem: a solid block (or a sitting cat) is in the way of its lid, so golems can't open it.");
        }
        if (HomeFinder.isWaterlogged(block.getWorld(), pos)) {
            say(player, NamedTextColor.RED, "Problem: it's waterlogged, so golems can't get close enough to use it. Drain it.");
        }
        if (HomeFinder.isLocked(state)) {
            say(player, NamedTextColor.RED, "Problem: it's locked, so golems skip it.");
        }
        if (HomeFinder.feedsCopperChest(block.getWorld(), pos)) {
            say(player, NamedTextColor.RED, "Problem: a hopper under it feeds a copper chest, so golems treat it as an input, not storage.");
        }
        reachNote(player, block, inv, "deliver-reach", plugin.deliverReach());
        if (used(inv) == inv.getStorageContents().length) {
            say(player, NamedTextColor.YELLOW, "It's full: golems can only top up stacks that aren't full.");
        }

        if (!hand.isEmpty()) {
            say(player, NamedTextColor.GREEN, "Your " + pretty(hand.getType()) + ": " + verdict(player, hand, inv, labels, block));
        }
        // Sign-label advice for storage chests: not for [Overflow], fuel or supply chests, or a smelter's input.
        boolean furnaceOnly = plugin.furnaceFeeding() && !labels.hasItemRules()
                && (labels.fuel() || labels.supply() || HopperLines.feedsFurnace(block.getWorld(), halvesOf(block, inv)));
        if (!labels.overflow() && !furnaceOnly && plugin.signLabels() && plugin.labelAdvisor() != null) {
            plugin.labelAdvisor().suggest(player, inv, labels, pretty(block.getType()).toLowerCase(java.util.Locale.ROOT),
                    hand, true);
        }
    }

    private void describeContents(CommandSender player, Inventory inv) {
        if (inv.isEmpty()) {
            say(player, NamedTextColor.WHITE, plugin.allowEmptyChests()
                    ? "No labels and empty: golems put an item here only when no chest in range matches it."
                    : "No labels and empty: golems never use it (allow-empty-chests: false). Add a label or an item.");
            return;
        }
        ItemGroups groups = plugin.groups();
        Set<Material> types = new java.util.LinkedHashSet<>();
        for (ItemStack s : inv.getStorageContents()) {
            if (s != null && !s.isEmpty()) {
                types.add(s.getType());
            }
        }
        BitSet shared = null;
        for (Material m : types) {
            BitSet bits = groups.groupsOf(m);
            BitSet copy = bits == null ? new BitSet() : (BitSet) bits.clone();
            if (shared == null) {
                shared = copy;
            } else if (plugin.matchModeAll()) {
                shared.and(copy);
            } else {
                shared.or(copy);
            }
        }
        List<String> names = new ArrayList<>();
        for (int i = shared.nextSetBit(0); i >= 0; i = shared.nextSetBit(i + 1)) {
            names.add(groups.groupName(i));
        }
        say(player, NamedTextColor.WHITE, "No labels. Holds " + list(new ArrayList<>(types)) + ".");
        if (names.isEmpty()) {
            say(player, NamedTextColor.YELLOW, plugin.matchModeAll()
                    ? "Those items share no group (match-mode: all), so golems only add more of exactly those items. "
                      + "Remove the odd one out, or add a sign label."
                    : "None of those items is in a group, so golems only add more of exactly those items.");
        } else {
            say(player, NamedTextColor.WHITE, "Takes more of those, plus anything in group " + String.join(", ", names)
                    + (plugin.matchModeAll() ? " (shared by everything inside)." : "."));
        }
    }

    /** Whether golems can reach this chest's height (only said when it's above vanilla's 2 rows). */
    private void reachNote(CommandSender player, Block block, Inventory inv, String setting, int reach) {
        Set<HomeFinder.Pos> halves = HomeFinder.halvesOf(inv, block);
        int row = Reach.rowOf(block.getWorld(), halves);
        if (row == Integer.MAX_VALUE) {
            say(player, NamedTextColor.YELLOW, "No floor for a golem to stand on beside it within "
                    + Reach.MAX + " rows; golems use it only if vanilla can reach it some other way.");
        } else if (!Reach.vanillaReaches(row)) {
            say(player, row <= reach ? NamedTextColor.WHITE : NamedTextColor.RED, rowsUp(row, setting, reach));
        } else {
            lowSpotNote(player, block, halves, setting, reach);
        }
    }

    private static String rowsUp(int row, String setting, int reach) {
        return "It's " + row + " chest rows up from the floor beside it: " + (row <= reach
                ? "within " + setting + " (" + reach + "), so golems use it."
                : "out of reach. Golems reach " + reach + " (" + setting + "); raise it to " + row + " or more.");
    }

    /**
     * A chest within vanilla's reach only from a spot golems may not be able to get to, such as
     * the ground behind a wall of chests built into a hillside, while from the floor in front of
     * it the chest is higher. Asks a golem nearby whether it can walk to the low spot.
     */
    private void lowSpotNote(CommandSender player, Block block, Set<HomeFinder.Pos> halves, String setting, int reach) {
        Reach.Spot low = null;
        Reach.Spot high = null;
        for (Reach.Spot spot : Reach.spotsFor(block.getWorld(), halves)) {
            if (Reach.vanillaReaches(spot.row())) {
                low = low == null || spot.row() < low.row() ? spot : low;
            } else {
                high = high == null || spot.row() < high.row() ? spot : high;
            }
        }
        if (low == null || high == null) {
            return; // every spot within vanilla's reach: golems use it the vanilla way
        }
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        org.bukkit.entity.CopperGolem golem = null;
        for (var g : block.getWorld().getNearbyEntitiesByType(org.bukkit.entity.CopperGolem.class, center, 32, 8, 32)) {
            if (plugin.manages(g) && (golem == null
                    || g.getLocation().distanceSquared(center) < golem.getLocation().distanceSquared(center))) {
                golem = g;
            }
        }
        Block feet = low.feet();
        String where = feet.getX() + "," + feet.getY() + "," + feet.getZ();
        if (golem != null) {
            int row = Reach.rowFor(golem, halves);
            if (Reach.vanillaReaches(row)) {
                return; // the nearest golem can walk to the low spot
            }
            say(player, row <= reach ? NamedTextColor.WHITE : NamedTextColor.RED, "Golems can't walk to the spot level with it ("
                    + where + "), so they use the floor in front. " + rowsUp(row, setting, reach));
        } else {
            say(player, NamedTextColor.YELLOW, "Golems open it the vanilla way only if they can walk to " + where
                    + " (level with it); otherwise " + rowsUp(high.row(), setting, reach).replaceFirst("^It's", "it's")
                    + " (No golem nearby to check which.)");
        }
    }

    private String verdict(CommandSender player, ItemStack hand, Inventory inv, ChestLabels.Labels labels, Block block) {
        ChestMatcher.Match match = matcher.classify(hand, inv, labels);
        String full = ChestMatcher.hasRoom(hand, inv) ? "" : ", but there's no room for it";
        if (match.kind().isHome()) {
            HomeFinder.Rival rival = rivalFor(block, inv, hand, match.specificity());
            if (rival != null) {
                String yes = match.kind() == ChestMatcher.Kind.LABEL_MATCH ? "a label matches"
                        : match.kind() == ChestMatcher.Kind.EXACT ? "it already holds that item" : "same group as what's inside";
                if (!plugin.claims().seesInto(player, rival.block())) {
                    return yes + ", but golems will take it to a more specific chest: " + Claims.HIDDEN + ".";
                }
                return yes + ", but golems will take it to the " + describe(block, rival) + " instead, because that one is"
                        + " more specific. " + keepHere(hand.getType(), rival);
            }
        }
        return switch (match.kind()) {
            case LABEL_MATCH -> "yes, a label matches" + full;
            case LABEL_OTHER -> "no, the labels are for other items";
            case OVERFLOW -> "only if no chest in range matches it" + full;
            case EMPTY -> plugin.allowEmptyChests() ? "only if no chest in range matches it" : "no (allow-empty-chests: false)";
            case EXACT -> "yes, it already holds that item" + full;
            case GROUP -> "yes, same group as what's inside" + full;
            case NONE -> "no (" + match.reason().toLowerCase(Locale.ROOT) + ")";
            case NO_GOLEMS -> "no, it has a [No Golems] sign";
            case HOPPER_FED -> "no, a hopper fills it (hopper-fed-chests: labels-only); add a label to have golems fill it too";
        };
    }

    /** The chest golems would pick over this one for an item, or null: see HomeFinder.moreSpecificHome. */
    HomeFinder.Rival rivalFor(Block block, Inventory inv, ItemStack item, int than) {
        return HomeFinder.moreSpecificHome(plugin, matcher, block.getLocation().add(0.5, 0, 0.5), item.asOne(),
                halvesOf(block, inv), than);
    }

    /** "[ingots and gems] chest at -120 64 33 (12 blocks away)". */
    static String describe(Block from, HomeFinder.Rival rival) {
        Block b = rival.block();
        String reason = rival.reason();
        String what = reason.startsWith("label matches ") ? reason.substring("label matches ".length()) + " chest"
                : reason.equals("exact match") ? "chest that already holds it" : "chest of the same group";
        long away = Math.round(b.getLocation().distance(from.getLocation()));
        return what + " at " + b.getX() + " " + b.getY() + " " + b.getZ() + " (" + away + (away == 1 ? " block" : " blocks")
                + " away)";
    }

    /** How to keep an item in this chest when a more specific one would win it. */
    static String keepHere(Material item, HomeFinder.Rival rival) {
        String label = "[" + item.getKey().getKey().replace('_', ' ') + "]";
        return rival.specificity() <= 1
                ? "That chest is labelled for exactly this item: take it off that label to send it here."
                : "To keep it here, add " + label + " to this chest's sign.";
    }

    private String describe(ItemGroups.Rule rule) {
        if (rule.byEnchantment()) {
            return rule.meaning();
        }
        List<Material> items = plugin.groups().itemsMatching(rule.test());
        String meaning = rule.meaning();
        if (items.size() == 1 && (meaning.equals("item") || meaning.equals("framed item"))) {
            return (meaning.equals("item") ? "the item " : "framed: only ") + pretty(items.getFirst());
        }
        return meaning + " (" + items.size() + (items.size() == 1 ? " item" : " items") + "): " + list(items);
    }

    // ---- /cgc overflow

    private enum Status { NO_HOME, HOME_FULL, HAS_HOME }

    private record Seen(Material type, ItemStack sample, int count) {
    }

    /** /cgc overflow around a spot; visible says which [Overflow] chests this sender may see into. */
    void overflow(CommandSender player, Location center, java.util.function.Predicate<BlockState> visible) {
        if (!plugin.enabledIn(center.getWorld())) {
            say(player, NamedTextColor.YELLOW, "Copper Golem Clerk is off in this world (disabled-worlds).");
            return;
        }
        List<Inventory> overflowChests = new ArrayList<>();
        int hopperFed = 0;
        List<ChestLabels.Labels> overflowLabels = new ArrayList<>();
        List<Inventory> destinations = new ArrayList<>();
        List<ChestLabels.Labels> destinationLabels = new ArrayList<>();
        Set<Inventory> hidden = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()); // chests the sender can't open
        List<Inventory> unusable = new ArrayList<>();
        List<ChestLabels.Labels> unusableLabels = new ArrayList<>();
        List<String> unusableWhy = new ArrayList<>();
        Set<HomeFinder.Pos> seen = new HashSet<>();
        for (BlockState state : HomeFinder.containersInRange(center, false, HomeFinder::isDestination)) {
            Inventory inv = ((Container) state).getInventory();
            Set<HomeFinder.Pos> halves = new HashSet<>();
            ChestLabels.blocksOf(inv).forEach(b -> halves.add(HomeFinder.Pos.of(b)));
            halves.add(HomeFinder.Pos.of(state.getBlock()));
            if (halves.stream().anyMatch(seen::contains)) {
                continue; // other half of a double chest already counted
            }
            seen.addAll(halves);
            ChestLabels.Labels labels = matcher.labelsOf(inv);
            if (labels.noGolems()) {
                continue; // golems never use it, as overflow or as a destination
            }
            if (labels.overflow() && visible.test(state)) {
                overflowChests.add(inv);
                overflowLabels.add(labels);
                if (HopperLines.fedByHopper(center.getWorld(), halves)) {
                    hopperFed++;
                }
            }
            if (labels.hasItemRules() || !labels.overflow()) {
                if (!visible.test(state)) {
                    hidden.add(inv); // counted, but not named: it isn't the sender's to look into
                }
                String why = HomeFinder.isBlocked(center.getWorld(), halves) ? "a block on top"
                        : HomeFinder.isWaterlogged(center.getWorld(), halves) ? "waterlogged"
                        : HomeFinder.isLocked(state) ? "locked"
                        : HomeFinder.feedsCopperChest(center.getWorld(), halves) ? "a hopper under it feeds a copper chest"
                        : null;
                if (why == null) {
                    destinations.add(inv);
                    destinationLabels.add(labels);
                } else {
                    unusable.add(inv);
                    unusableLabels.add(labels);
                    unusableWhy.add(why);
                }
            }
        }
        if (overflowChests.isEmpty()) {
            say(player, NamedTextColor.YELLOW, "No [Overflow] chests within golem range (" + HomeFinder.searchDistance()
                    + " blocks sideways, 8 up or down).");
            return;
        }

        Map<Material, Seen> contents = new LinkedHashMap<>();
        for (int c = 0; c < overflowChests.size(); c++) {
            Inventory inv = overflowChests.get(c);
            ChestLabels.Labels own = overflowLabels.get(c);
            for (ItemStack s : inv.getStorageContents()) {
                // Items the chest's own labels take (e.g. [logs] + [Overflow]) are home, not overflow.
                if (s != null && !s.isEmpty() && !(own.hasItemRules() && own.accepts(s))) {
                    contents.merge(s.getType(), new Seen(s.getType(), s, s.getAmount()),
                            (a, b) -> new Seen(a.type(), a.sample(), a.count() + b.count()));
                }
            }
        }
        int total = contents.values().stream().mapToInt(Seen::count).sum();
        say(player, NamedTextColor.GOLD, String.format("%d overflow chest%s in range hold %d items (%d kinds).",
                overflowChests.size(), overflowChests.size() == 1 ? "" : "s", total, contents.size()));
        if (contents.isEmpty()) {
            return;
        }

        Map<String, List<Seen>> noHome = new LinkedHashMap<>();
        Map<String, List<Seen>> full = new LinkedHashMap<>();
        Map<String, List<Seen>> blocked = new LinkedHashMap<>();
        List<Seen> moving = new ArrayList<>();
        List<Seen> sorted = new ArrayList<>(contents.values());
        sorted.sort(Comparator.comparingInt(Seen::count).reversed());
        for (Seen item : sorted) {
            Status status = Status.NO_HOME;
            String fullChest = null;
            for (int i = 0; i < destinations.size(); i++) {
                Inventory inv = destinations.get(i);
                if (!matcher.classify(item.sample(), inv, destinationLabels.get(i)).kind().isHome()) {
                    continue;
                }
                if (ChestMatcher.hasRoom(item.sample(), inv)) {
                    status = Status.HAS_HOME;
                    break;
                }
                status = Status.HOME_FULL;
                if (fullChest == null) {
                    fullChest = hidden.contains(inv) ? Claims.HIDDEN : describeChest(inv, destinationLabels.get(i));
                }
            }
            String unusableChest = null;
            if (status == Status.NO_HOME) {
                for (int i = 0; i < unusable.size() && unusableChest == null; i++) {
                    if (matcher.classify(item.sample(), unusable.get(i), unusableLabels.get(i)).kind().isHome()) {
                        unusableChest = hidden.contains(unusable.get(i)) ? Claims.HIDDEN
                                : describeChest(unusable.get(i), unusableLabels.get(i)) + " (" + unusableWhy.get(i) + ")";
                    }
                }
            }
            if (unusableChest != null) {
                blocked.computeIfAbsent(unusableChest, k -> new ArrayList<>()).add(item);
                continue;
            }
            switch (status) {
                case NO_HOME -> noHome.computeIfAbsent(suggestedLabel(item.type()), k -> new ArrayList<>()).add(item);
                case HOME_FULL -> full.computeIfAbsent(fullChest, k -> new ArrayList<>()).add(item);
                case HAS_HOME -> moving.add(item);
            }
        }

        if (!noHome.isEmpty()) {
            say(player, NamedTextColor.YELLOW, "No chest for these. Add a chest with this sign label:");
            boolean anyTooLong = false;
            List<Map.Entry<String, List<Seen>>> entries = new ArrayList<>(noHome.entrySet());
            entries.sort(Comparator.comparingInt((Map.Entry<String, List<Seen>> e) ->
                    e.getValue().stream().mapToInt(Seen::count).sum()).reversed());
            for (var e : entries) {
                boolean fits = fitsOnSign(e.getKey());
                anyTooLong |= !fits;
                say(player, NamedTextColor.AQUA, "  " + e.getKey() + (fits ? "" : "*") + "  " + amounts(e.getValue()));
            }
            if (anyTooLong) {
                say(player, NamedTextColor.GRAY, "  * too wide for one sign line: start it on one line and end it on the next "
                        + "(\"[Only light\" then \"sources]\"), or put one of those items in an empty, unlabelled chest "
                        + "and golems will add the rest of the group.");
            }
        }
        if (!blocked.isEmpty()) {
            say(player, NamedTextColor.YELLOW, "Their chest can't be used by golems. Fix it:");
            for (var e : blocked.entrySet()) {
                say(player, NamedTextColor.AQUA, "  " + e.getKey() + ": " + amounts(e.getValue()));
            }
        }
        if (!full.isEmpty()) {
            say(player, NamedTextColor.YELLOW, "Their chest is full. Empty it or add another chest with the same label:");
            for (var e : full.entrySet()) {
                say(player, NamedTextColor.AQUA, "  " + e.getKey() + ": " + amounts(e.getValue()));
            }
        }
        if (!moving.isEmpty()) {
            say(player, NamedTextColor.GREEN, (plugin.fetchFromOverflow()
                    ? "Have a chest with room; idle golems will move them: "
                    : "Have a chest with room (fetch-from-overflow is off, so move them yourself): ") + amounts(moving));
            if (plugin.fetchFromOverflow() && hopperFed > 0 && plugin.overflowFetchMin() > 1) {
                say(player, NamedTextColor.GRAY, "  A hopper fills " + (hopperFed == 1 && overflowChests.size() == 1 ? "this chest"
                        : hopperFed + " of these chests") + ": golems fetch an item from it once " + plugin.overflowFetchMin()
                        + " are there, or after " + plugin.overflowFetchWaitSeconds()
                        + " seconds (overflow-fetch-min, overflow-fetch-wait-seconds).");
            }
        }
    }

    /** The sign label for an item's first group (config order), or for the item itself. */
    private String suggestedLabel(Material type) {
        BitSet bits = plugin.groups().groupsOf(type);
        if (bits == null || bits.isEmpty()) {
            return "[" + pretty(type) + "]";
        }
        return plugin.groups().signLabel(bits.nextSetBit(0));
    }

    private String describeChest(Inventory inv, ChestLabels.Labels labels) {
        var loc = ChestLabels.locationOf.apply(inv);
        String at = loc == null ? "?" : loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ();
        return (labels.names().isEmpty() ? "chest" : String.join(" ", labels.names())) + " at " + at;
    }

    /** Why a sign label is ignored: it matches nothing, or its bracket is never closed. */
    static String ignoredLabel(String label) {
        return label.endsWith("]") ? label + " matches no group or item, so it's ignored"
                : label + " has no closing ], so it's ignored (a label can carry on to the next line: end it there with ])";
    }

    /** Rough pixel width in Minecraft's default font. */
    static boolean fitsOnSign(String text) {
        int width = 0;
        for (char ch : text.toCharArray()) {
            width += switch (ch) {
                case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
                case 'l' -> 3;
                case 't', 'I', '[', ']', ' ' -> 4;
                case 'f', 'k', '<', '>' -> 5;
                default -> 6;
            };
        }
        return width <= SIGN_WIDTH;
    }

    // ---- helpers

    private static String amounts(List<Seen> items) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < items.size() && i < EXAMPLES; i++) {
            parts.add(pretty(items.get(i).type()) + " x" + items.get(i).count());
        }
        if (items.size() > EXAMPLES) {
            parts.add("and " + (items.size() - EXAMPLES) + " more kinds");
        }
        return String.join(", ", parts);
    }

    private static String list(List<Material> items) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < items.size() && i < EXAMPLES; i++) {
            parts.add(pretty(items.get(i)));
        }
        if (items.size() > EXAMPLES) {
            parts.add("and " + (items.size() - EXAMPLES) + " more");
        }
        return String.join(", ", parts);
    }

    static String pretty(Material m) {
        return m.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static int used(Inventory inv) {
        int n = 0;
        for (ItemStack s : inv.getStorageContents()) {
            if (s != null && !s.isEmpty()) {
                n++;
            }
        }
        return n;
    }

    private static void say(CommandSender player, NamedTextColor color, String text) {
        player.sendMessage(Component.text(text, color));
    }
}
