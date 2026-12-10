package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/**
 * The containers in each chunk, shared by every golem and every feature that looks for chests,
 * furnaces or copper chests (HomeFinder.containersWithin).
 *
 * Listing a chunk's block entities walks all of them (hoppers, campfires, signs, shelves...) and
 * builds a BlockState for each, and golems asked for the same chunks many times a second. Now a
 * chunk's containers are listed once and kept for KEEP_MILLIS. Placing, breaking or blowing up a
 * block in a chunk forgets that chunk at once, so a chest a player puts down is used right away.
 * /setblock and world editors fire no events: a container they add is seen within KEEP_MILLIS,
 * and one they remove is skipped at once because each entry is checked against its block.
 */
final class ContainerIndex implements Listener {

    /** How long a chunk's container list is kept. 0 turns the index off (unit tests). */
    static long keepMillis = 1_000;

    /** A chunk's block entities. Unit tests swap this out (the test server can't list them). */
    static Function<Chunk, BlockState[]> blockEntities = chunk -> chunk.getTileEntities(false);

    private record Key(UUID world, int x, int z) {
    }

    private record Entry(long at, List<BlockState> containers) {
    }

    private static final Map<Key, Entry> chunks = new HashMap<>();
    private static long prunedAt;

    /**
     * The containers in a loaded chunk, possibly up to keepMillis old: callers check that a
     * container's block is still that container (stillThere) before using it.
     */
    static List<BlockState> containers(World world, int cx, int cz, long now) {
        if (keepMillis <= 0) {
            return list(world.getChunkAt(cx, cz));
        }
        prune(now);
        Key key = new Key(world.getUID(), cx, cz);
        Entry entry = chunks.get(key);
        if (entry == null || now - entry.at() > keepMillis) {
            entry = new Entry(now, list(world.getChunkAt(cx, cz)));
            chunks.put(key, entry);
            return entry.containers();
        }
        return entry.containers();
    }

    private static List<BlockState> list(Chunk chunk) {
        List<BlockState> found = new ArrayList<>();
        for (BlockState state : blockEntities.apply(chunk)) {
            if (state instanceof Container) {
                found.add(state);
            }
        }
        return found;
    }

    /** False if the block was changed without an event since it was listed; its chunk is then listed again. */
    static boolean stillThere(BlockState state) {
        Block block = state.getBlock();
        if (block.getType() == state.getType()) {
            return true;
        }
        forget(block);
        return false;
    }

    /** Forget one chunk: a block in it was placed, broken or blown up. */
    static void forget(Block block) {
        if (!chunks.isEmpty()) {
            chunks.remove(new Key(block.getWorld().getUID(), block.getX() >> 4, block.getZ() >> 4));
        }
    }

    private static void prune(long now) {
        if (now - prunedAt < 30_000) {
            return;
        }
        prunedAt = now;
        for (Iterator<Entry> it = chunks.values().iterator(); it.hasNext(); ) {
            if (now - it.next().at() > keepMillis) {
                it.remove();
            }
        }
    }

    /** Forget everything (plugin disable, reload, unit tests). */
    static void clear() {
        chunks.clear();
        prunedAt = 0;
    }

    /** A block changed: forget its chunk's containers and the labels of chests around it. */
    private static void changed(Block block) {
        forget(block);
        ChestLabels.forgetAround(block);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        changed(event.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        changed(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().forEach(ContainerIndex::changed);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().forEach(ContainerIndex::changed);
    }

    // Labels: signs written, item frames filled, emptied, placed or broken.

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSignChange(org.bukkit.event.block.SignChangeEvent event) {
        ChestLabels.forgetAround(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFrameUse(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof org.bukkit.entity.ItemFrame frame) {
            ChestLabels.forgetAround(frame.getLocation().getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFrameHit(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getEntity() instanceof org.bukkit.entity.ItemFrame frame) {
            ChestLabels.forgetAround(frame.getLocation().getBlock()); // knocks the item out
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHangingPlace(org.bukkit.event.hanging.HangingPlaceEvent event) {
        ChestLabels.forgetAround(event.getEntity().getLocation().getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHangingBreak(org.bukkit.event.hanging.HangingBreakEvent event) {
        ChestLabels.forgetAround(event.getEntity().getLocation().getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent event) {
        if (!chunks.isEmpty()) {
            chunks.remove(new Key(event.getWorld().getUID(), event.getChunk().getX(), event.getChunk().getZ()));
        }
    }
}
