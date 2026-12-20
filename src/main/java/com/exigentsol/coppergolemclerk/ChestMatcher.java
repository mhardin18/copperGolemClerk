package com.exigentsol.coppergolemclerk;

import java.util.BitSet;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Decides how well a chest fits the item a golem is carrying. */
final class ChestMatcher {

    enum Kind {
        /** A frame or sign label on the chest matches this item. */
        LABEL_MATCH,
        /** The chest has labels, and none match this item. */
        LABEL_OTHER,
        /** An [overflow] sign: takes items with no other home. Never counts as a match. */
        OVERFLOW,
        /** No label and nothing inside. */
        EMPTY,
        /** Already holds this exact item. */
        EXACT,
        /** Holds items from the same group (per match-mode). */
        GROUP,
        /** Holds unrelated items. */
        NONE,
        /** A [No Golems] sign: golems never use it. */
        NO_GOLEMS,
        /**
         * hopper-fed-chests: labels-only. No label, and a hopper fills it (a farm's collection
         * chest): what's inside came from the hopper, not from sorting, so it's not a home.
         */
        HOPPER_FED;

        /** A chest where this item belongs, as opposed to an empty fallback. */
        boolean isHome() {
            return this == LABEL_MATCH || this == EXACT || this == GROUP;
        }
    }

    /**
     * Added to contents-based matches (exact item, group) so any label (frame or sign)
     * outranks them: a label is the player's stated intent; contents can be incidental,
     * like the input chest of a hopper feeding a copper chest.
     */
    static final int CONTENTS_RANK = 1_000_000;

    /**
     * @param specificity lower is more specific: a label's item count (1 for a framed
     *                    item), or CONTENTS_RANK plus the count for an exact (1) or group
     *                    match, else Integer.MAX_VALUE. Golems prefer the most specific home.
     */
    record Match(Kind kind, String reason, int specificity) {
        Match(Kind kind, String reason) {
            this(kind, reason, Integer.MAX_VALUE);
        }
    }

    private final CopperGolemClerk plugin;

    ChestMatcher(CopperGolemClerk plugin) {
        this.plugin = plugin;
    }

    Match classify(ItemStack held, Inventory container) {
        return classify(held, container, labelsOf(container));
    }

    /** The chest's frame and sign labels (empty if both kinds are turned off). */
    ChestLabels.Labels labelsOf(Inventory container) {
        if (plugin.itemFrameLabels() || plugin.signLabels()) {
            return ChestLabels.of(container, plugin.groups(), plugin.itemFrameLabels(), plugin.signLabels());
        }
        return ChestLabels.Labels.NONE;
    }

    /** Classify with labels already read, when checking many items against one chest. */
    Match classify(ItemStack held, Inventory container, ChestLabels.Labels labels) {
        if (labels.noGolems()) {
            return new Match(Kind.NO_GOLEMS, "[No Golems] sign");
        }
        if (labels.hasItemRules() && labels.accepts(held)) {
            return new Match(Kind.LABEL_MATCH, "label matches " + String.join(", ", labels.names()),
                    labels.specificity(held));
        }
        if (labels.overflow()) {
            return new Match(Kind.OVERFLOW, "overflow chest");
        }
        if (plugin.furnaceFeeding() && labels.fuel() && !labels.hasItemRules()) {
            // A [Fuel] chest is where golems get furnace fuel; it only takes what its other labels say.
            return new Match(Kind.LABEL_OTHER, "[Fuel] chest (add a label like [charcoal] to have golems fill it)");
        }
        if (plugin.furnaceFeeding() && labels.supply() && !labels.hasItemRules()) {
            // A [Furnace Supply] chest is where golems get items to cook; it only takes what its other labels say.
            return new Match(Kind.LABEL_OTHER, "[Furnace Supply] chest (add a label like [raw iron] to have golems fill it)");
        }
        if (labels.hasItemRules()) {
            return new Match(Kind.LABEL_OTHER, "labelled for " + String.join(", ", labels.names()));
        }
        Match byContents = byContents(held, container);
        Kind kind = byContents.kind();
        if ((kind == Kind.EMPTY || kind == Kind.EXACT || kind == Kind.GROUP) && plugin.hopperFedLabelsOnly()
                && fedByHopper(container)) {
            return new Match(Kind.HOPPER_FED, "a hopper fills it; add a label to have golems fill it too");
        }
        return byContents;
    }

    /** True if a hopper pushes into the chest (either half). Checked only for chests that would otherwise take the item. */
    private static boolean fedByHopper(Inventory container) {
        List<org.bukkit.block.Block> blocks = ChestLabels.blocksOf(container);
        if (blocks.isEmpty()) {
            return false;
        }
        java.util.Set<HomeFinder.Pos> halves = new java.util.HashSet<>(2);
        for (org.bukkit.block.Block b : blocks) {
            halves.add(HomeFinder.Pos.of(b));
        }
        return HopperLines.fedByHopper(blocks.get(0).getWorld(), halves);
    }

    /** Unlabelled chests: empty, the same item, the same group (per match-mode), or none. */
    private Match byContents(ItemStack held, Inventory container) {
        Material heldType = held.getType();
        if (container.isEmpty()) {
            return new Match(Kind.EMPTY, "empty chest");
        }
        if (container.contains(heldType)) {
            return new Match(Kind.EXACT, "exact match", CONTENTS_RANK + 1);
        }

        ItemGroups groups = plugin.groups();
        BitSet heldGroups = groups.groupsOf(heldType);
        if (heldGroups == null) {
            return new Match(Kind.NONE, "item has no groups");
        }
        boolean requireAll = plugin.matchModeAll();
        int narrowest = Integer.MAX_VALUE;
        for (ItemStack stack : container.getContents()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            BitSet other = groups.groupsOf(stack.getType());
            int shared = other == null ? Integer.MAX_VALUE : groups.smallestSharedGroup(heldGroups, other);
            if (shared != Integer.MAX_VALUE && !requireAll) {
                return new Match(Kind.GROUP, "group match", CONTENTS_RANK + shared);
            }
            if (shared == Integer.MAX_VALUE && requireAll) {
                return new Match(Kind.NONE, stack.getType() + " is outside the item's groups");
            }
            narrowest = Math.min(narrowest, shared);
        }
        // "all" mode: every item matched. "any" mode: nothing matched.
        return requireAll
                ? new Match(Kind.GROUP, "group match", CONTENTS_RANK + narrowest)
                : new Match(Kind.NONE, "no group match");
    }

    /** True if at least some of the held stack fits (an empty slot, or a matching stack with space). */
    /**
     * How many of the held items the container takes: vanilla puts in what fits (empty slots
     * and stacks of the same item that aren't full) and the golem keeps the rest.
     */
    static int roomFor(ItemStack held, Inventory container) {
        int max = held.getMaxStackSize();
        int room = 0;
        for (ItemStack stack : container.getStorageContents()) {
            if (stack == null || stack.isEmpty()) {
                room += max;
            } else if (stack.isSimilar(held)) {
                room += Math.max(0, stack.getMaxStackSize() - stack.getAmount());
            }
            if (room >= held.getAmount()) {
                return held.getAmount();
            }
        }
        return room;
    }

    static boolean hasRoom(ItemStack held, Inventory container) {
        for (ItemStack stack : container.getStorageContents()) {
            if (stack == null || stack.isEmpty()) {
                return true;
            }
            if (stack.isSimilar(held) && stack.getAmount() < stack.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }
}
