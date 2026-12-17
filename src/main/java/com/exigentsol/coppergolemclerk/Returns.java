package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Puts items back into a copper chest when a golem can't find anywhere to put
 * them, and keeps golems from taking those "homeless" items straight back out.
 *
 * Golems can't walk to a copper chest while holding an item (vanilla only lets
 * them target chests then), so the item is moved back directly.
 *
 * Vanilla golems always take from the first filled slot of a copper chest, so
 * homeless items are moved behind the others, and a copper chest holding only
 * homeless items is skipped. Homeless marks expire after homeless-retry-minutes
 * and are cleared on /coppergolemclerk reload.
 */
final class Returns {

    private record ChestKey(UUID world, HomeFinder.Pos pos) {
    }

    private final CopperGolemClerk plugin;
    /**
     * What a homeless mark is for: an item type, and for an enchanted book its first
     * enchantment (A to Z), since [Mending] chests take some books and not others. One
     * homeless Smite book mustn't park every book in the chest.
     */
    record Kind(Material type, org.bukkit.enchantments.Enchantment book) {
        static Kind of(ItemStack stack) {
            return new Kind(stack.getType(), EnchantmentLabels.first(stack));
        }

        static Kind of(Material type) {
            return new Kind(type, null);
        }
    }

    /** Homeless item types per copper chest block, with expiry time (millis). */
    private final Map<ChestKey, Map<Kind, Long>> homeless = new HashMap<>();

    Returns(CopperGolemClerk plugin) {
        this.plugin = plugin;
    }

    void clear() {
        homeless.clear();
    }

    /**
     * Forget the "no home" marks on chests within this many blocks sideways of a spot (a
     * label was just added or changed there, so some of those items may have a home now).
     * Returns how many chests had marks.
     */
    int clearNear(org.bukkit.World world, int x, int z, int blocks) {
        int before = homeless.size();
        homeless.keySet().removeIf(k -> k.world().equals(world.getUID())
                && Math.abs(k.pos().x() - x) <= blocks && Math.abs(k.pos().z() - z) <= blocks);
        return before - homeless.size();
    }

    static boolean isCopperChest(Material type) {
        return Tag.COPPER_CHESTS.isTagged(type);
    }

    /** The copper chest block the golem is standing at (it just took an item), or null. */
    static Block sourceChestNear(Entity golem) {
        return sourceChestNear(golem, null, false);
    }

    /**
     * The copper chest this golem just took its item from. The one it opened, when visits saw
     * it open a copper chest close by (vanilla opens the lid before it takes the item); else the
     * nearest copper chest within 2 blocks, or, with onlyIfSure, null when there's more than one
     * there (two side by side: the nearest is a guess, and topping up or trimming from the wrong
     * one moves items between chests).
     */
    static Block sourceChestNear(Entity golem, ChestVisits visits, boolean onlyIfSure) {
        Block at = golem.getLocation().getBlock();
        Block opened = visits == null ? null : visits.opened(golem.getUniqueId());
        if (opened != null && isCopperChest(opened.getType()) && opened.getWorld().equals(at.getWorld())
                && Math.abs(opened.getX() - at.getX()) <= 2 && Math.abs(opened.getZ() - at.getZ()) <= 2
                && opened.getY() - at.getY() >= -1 && opened.getY() - at.getY() <= 2) {
            return opened;
        }
        Block best = null;
        java.util.Set<org.bukkit.Location> chests = new java.util.HashSet<>(); // a double chest once
        double bestDist = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Block b = at.getRelative(dx, dy, dz);
                    if (isCopperChest(b.getType())) {
                        chests.add(chestOf(b));
                        double d = b.getLocation().clone().add(0.5, 0.5, 0.5).distanceSquared(golem.getLocation());
                        if (d < bestDist) {
                            bestDist = d;
                            best = b;
                        }
                    }
                }
            }
        }
        return onlyIfSure && chests.size() > 1 ? null : best;
    }

    /** Where this chest's inventory lives: a double chest's two halves give the same place. */
    private static org.bukkit.Location chestOf(Block b) {
        if (b.getState(false) instanceof org.bukkit.block.Chest chest
                && chest.getInventory().getHolder() instanceof org.bukkit.block.DoubleChest pair) {
            return pair.getLocation();
        }
        return b.getLocation();
    }

    /**
     * Put the golem's item back. Tries the chest it came from (a copper chest, or
     * the overflow chest it was fetched from), then the nearest copper chest in
     * its range with room. Returns false if nothing
     * could take it (the golem keeps the item).
     */
    boolean returnItem(LivingEntity golem, World sourceWorld, HomeFinder.Pos source) {
        EntityEquipment equipment = golem.getEquipment();
        if (equipment == null) {
            return false;
        }
        ItemStack held = equipment.getItemInMainHand();
        if (held.isEmpty()) {
            return true;
        }
        List<Block> candidates = new ArrayList<>();
        boolean sourceListed = false;
        if (source != null && sourceWorld != null && sourceWorld.equals(golem.getWorld())
                && sourceWorld.isChunkLoaded(source.x() >> 4, source.z() >> 4)) { // else reading it would load it
            Block b = sourceWorld.getBlockAt(source.x(), source.y(), source.z());
            if (isCopperChest(b.getType()) || HomeFinder.isDestination(b.getType())) {
                candidates.add(b); // its copper chest, or the overflow chest it was fetched from
                sourceListed = true;
            }
        }
        candidates.addAll(copperChestsInRange(golem));

        for (Block block : candidates) {
            if (!(block.getState(false) instanceof Container container) || HomeFinder.isLocked(container)) {
                continue; // a locked chest is its owner's business, as for vanilla golems
            }
            if (ChestLabels.noGolems(container.getInventory(), plugin)) {
                continue; // [No Golems]: hands off
            }
            Inventory inventory = container.getInventory();
            if (block != candidates.getFirst() || !sourceListed) {
                if (isCopperChest(block.getType()) && !ChestLabels.filterOf(inventory, plugin).mayTake(held.getType())) {
                    continue; // another copper chest whose [Only ...] filter would keep the item there for good
                }
            }
            if (!ChestMatcher.hasRoom(held, inventory)) {
                continue;
            }
            Material type = held.getType();
            Kind kind = Kind.of(held);
            Map<Integer, ItemStack> leftover = inventory.addItem(held.clone());
            ItemStack rest = leftover.isEmpty() ? ItemStack.empty() : leftover.values().iterator().next();
            equipment.setItemInMainHand(rest);

            markHomeless(inventory, kind);
            ReachDelivery.flashLid(plugin, block);
            plugin.gestures().put(golem, block);
            Location at = block.getLocation().clone().add(0.5, 0.5, 0.5);
            block.getWorld().playSound(at, Sound.ENTITY_ITEM_PICKUP, 0.6f, 0.8f);
            if (plugin.debug()) {
                plugin.getLogger().info(String.format("%s returned %s to %s at %d,%d,%d (no home found)",
                        golem.getType(), type, block.getType(), block.getX(), block.getY(), block.getZ()));
            }
            if (rest.isEmpty()) {
                return true;
            }
            held = rest;
        }
        return held.isEmpty();
    }

    /** Remember that this item had no home when it was put into this chest. */
    void markHomeless(Inventory inventory, ItemStack item) {
        markHomeless(inventory, Kind.of(item));
    }

    void markHomeless(Inventory inventory, Material type) {
        markHomeless(inventory, Kind.of(type));
    }

    private void markHomeless(Inventory inventory, Kind kind) {
        long expires = System.currentTimeMillis() + plugin.homelessRetryMillis();
        for (Block half : ChestLabels.blocksOf(inventory)) {
            homeless.computeIfAbsent(new ChestKey(half.getWorld().getUID(), HomeFinder.Pos.of(half)),
                    k -> new HashMap<>()).put(kind, expires);
        }
    }

    /** Drop expired marks (marks on chests nobody visits again would otherwise stay forever). */
    void prune() {
        long now = System.currentTimeMillis();
        homeless.values().forEach(m -> m.values().removeIf(expiry -> expiry < now));
        homeless.values().removeIf(Map::isEmpty);
    }

    /**
     * Called while a golem with an empty hand considers a copper chest. Moves
     * items it shouldn't take (homeless, or left out by an [Only ...] filter) behind the
     * others, since vanilla takes from the first filled slot. Returns false if the chest
     * holds nothing it should take (skip it).
     */
    boolean prepareSource(Block block) {
        if (!isCopperChest(block.getType()) || !(block.getState(false) instanceof Container container)) {
            return true;
        }
        Inventory inventory = container.getInventory();
        if (inventory.isEmpty()) {
            return false; // nothing to take: don't walk over to find that out
        }
        Map<Kind, Long> marks = marksFor(inventory);
        ChestLabels.Labels filter = ChestLabels.filterOf(inventory, plugin);
        if (marks.isEmpty() && filter.only().isEmpty()) {
            return true;
        }

        ItemStack[] contents = inventory.getStorageContents();
        List<ItemStack> wanted = new ArrayList<>();
        List<ItemStack> parked = new ArrayList<>();
        Integer firstFilled = null;
        boolean firstIsHomeless = false;
        for (int i = 0; i < contents.length; i++) {
            ItemStack stack = contents[i];
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            boolean isHomeless = marks.containsKey(Kind.of(stack)) || !filter.mayTake(stack.getType());
            if (firstFilled == null) {
                firstFilled = i;
                firstIsHomeless = isHomeless;
            }
            (isHomeless ? parked : wanted).add(stack);
        }
        if (wanted.isEmpty()) {
            return parked.isEmpty(); // only homeless items: skip this chest
        }
        if (firstIsHomeless) {
            ItemStack[] reordered = new ItemStack[contents.length];
            int i = 0;
            for (ItemStack s : wanted) {
                reordered[i++] = s;
            }
            for (ItemStack s : parked) {
                reordered[i++] = s;
            }
            inventory.setStorageContents(reordered);
        }
        return true;
    }

    /** True if this copper chest has an item a golem would take (not empty, not only homeless). */
    boolean hasPickable(Inventory inventory) {
        return !inventory.isEmpty() && hasPickable(inventory, ChestLabels.filterOf(inventory, plugin));
    }

    /** hasPickable, and no [No Golems] sign. Reads the signs once, and not at all for an empty chest. */
    boolean mayWorkFrom(Inventory inventory) {
        if (inventory.isEmpty()) {
            return false;
        }
        ChestLabels.Labels labels = ChestLabels.filterOf(inventory, plugin);
        return !labels.noGolems() && hasPickable(inventory, labels);
    }

    private boolean hasPickable(Inventory inventory, ChestLabels.Labels filter) {
        Map<Kind, Long> marks = marksFor(inventory);
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack != null && !stack.isEmpty() && !marks.containsKey(Kind.of(stack))
                    && filter.mayTake(stack.getType())) {
                return true;
            }
        }
        return false;
    }

    /** True if a golem may take this item from this copper chest: not homeless, and allowed by any [Only ...] filter. */
    boolean mayTake(Inventory inventory, Material type) {
        return !isHomeless(inventory, type) && ChestLabels.filterOf(inventory, plugin).mayTake(type);
    }

    /** True if a golem may take this item from this copper chest: not homeless, and allowed by any [Only ...] filter. */
    boolean mayTake(Inventory inventory, ItemStack item) {
        return !isHomeless(inventory, item) && ChestLabels.filterOf(inventory, plugin).mayTake(item.getType());
    }

    /** True if this item type was returned to this chest as homeless (and the mark hasn't expired). */
    boolean isHomeless(Inventory inventory, Material type) {
        return marksFor(inventory).containsKey(Kind.of(type));
    }

    /** True if this item (for a book: with this first enchantment) was returned here as homeless. */
    boolean isHomeless(Inventory inventory, ItemStack item) {
        return marksFor(inventory).containsKey(Kind.of(item));
    }

    /** Unexpired homeless marks for the chest (both halves) behind this inventory. */
    private Map<Kind, Long> marksFor(Inventory inventory) {
        Map<Kind, Long> marks = new HashMap<>();
        if (homeless.isEmpty()) {
            return marks;
        }
        long now = System.currentTimeMillis();
        for (Block half : ChestLabels.blocksOf(inventory)) {
            ChestKey key = new ChestKey(half.getWorld().getUID(), HomeFinder.Pos.of(half));
            Map<Kind, Long> forChest = homeless.get(key);
            if (forChest == null) {
                continue;
            }
            forChest.values().removeIf(expiry -> expiry < now);
            if (forChest.isEmpty()) {
                homeless.remove(key);
            } else {
                marks.putAll(forChest);
            }
        }
        return marks;
    }

    private static List<Block> copperChestsInRange(Entity golem) {
        List<Block> found = new ArrayList<>();
        for (BlockState state : HomeFinder.containersInRange(golem, Returns::isCopperChest)) {
            found.add(state.getBlock());
        }
        return found;
    }
}
