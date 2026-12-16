package com.exigentsol.coppergolemclerk;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Crafter;

/**
 * Hand-built smelters: a chest on a hopper that leads into a furnace.
 *
 * Golems never sort anything into such a chest: it's how the player feeds a furnace, and an
 * empty one would otherwise look like a good place for any item with no home.
 *
 * Items move down hoppers two ways: a hopper pushes into the block it faces, and a hopper
 * pulls from the container right above it. A dropper pushes into the block it faces too (on a
 * redstone pulse), and a crafter puts what it makes there. The chain is followed that way
 * (never into an unloaded chunk), through droppers and through up to MAX_CONTAINERS containers
 * a hopper fills (a chest between two hoppers, say), until it reaches a furnace, smoker or
 * blast furnace.
 *
 * Hopper minecarts are left out: they only take items in, never push them into a block, and
 * where a cart goes once loaded can't be followed.
 */
final class HopperLines {

    /** Most hoppers followed from one chest. */
    static final int MAX_NODES = 48;

    private HopperLines() {
    }

    static boolean isHopper(Material type) {
        return type == Material.HOPPER;
    }

    /** The neighbouring block, or null if its chunk isn't loaded (no sync chunk loads). */
    static Block next(Block block, BlockFace face) {
        int x = block.getX() + face.getModX();
        int z = block.getZ() + face.getModZ();
        if (!block.getWorld().isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        return block.getRelative(face);
    }

    /**
     * The side this block pushes its items out of: a hopper's or dropper's facing, a crafter's
     * front; null for anything else.
     */
    static BlockFace pushes(Block block) {
        Material type = block.getType();
        if ((type == Material.HOPPER || type == Material.DROPPER) && block.getBlockData() instanceof Directional d) {
            return d.getFacing();
        }
        if (type == Material.CRAFTER && block.getBlockData() instanceof Crafter crafter) {
            String front = crafter.getOrientation().name();
            return BlockFace.valueOf(front.substring(0, front.indexOf('_'))); // NORTH_UP: faces north
        }
        return null;
    }

    /**
     * Most containers a line may pass through on its way to a furnace (chest, hopper, chest,
     * hopper, furnace): enough for chained chests, not so many that a storage hall whose hoppers
     * end, far off, in a furnace has every chest counted as feeding it.
     */
    static final int MAX_CONTAINERS = 2;

    private record Node(Block block, int containers) {
    }

    /** True if items in this hopper reach a furnace (top or side), directly or through more hoppers, droppers or containers. */
    static boolean reachesFurnace(Block start) {
        Set<HomeFinder.Pos> seen = new HashSet<>();
        Deque<Node> queue = new ArrayDeque<>();
        queue.add(new Node(start, 0));
        seen.add(HomeFinder.Pos.of(start));
        int nodes = 0;
        while (!queue.isEmpty() && nodes++ < MAX_NODES) {
            Node node = queue.poll();
            Block block = node.block();
            BlockFace face = block.getType() == Material.CRAFTER ? null : pushes(block);
            Block out = face == null ? null : next(block, face);
            if (out != null) {
                Material type = out.getType();
                if (FurnaceFeeder.isFurnace(type)) {
                    return true;
                }
                if ((isHopper(type) || type == Material.DROPPER) && seen.add(HomeFinder.Pos.of(out))) {
                    queue.add(new Node(out, node.containers()));
                } else if (node.containers() < MAX_CONTAINERS && out.getState(false) instanceof Container
                        && seen.add(HomeFinder.Pos.of(out))) {
                    queue.add(new Node(out, node.containers() + 1)); // a chest a hopper under it empties
                }
            }
            Block below = block.getRelative(BlockFace.DOWN);
            if (isHopper(below.getType()) && seen.add(HomeFinder.Pos.of(below))) {
                queue.add(new Node(below, node.containers())); // a hopper pulls from the container above it
            }
        }
        return false;
    }

    /**
     * True if a hopper, dropper or crafter pushes items into the chest (either half): one above
     * it facing down, one beside it facing into it, or (a dropper or crafter) one under it facing
     * up. Such a chest fills a little at a time (a smelter's output).
     */
    static boolean fedByHopper(World world, Set<HomeFinder.Pos> halves) {
        BlockFace[] sides = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
        for (HomeFinder.Pos p : halves) {
            Block chest = world.getBlockAt(p.x(), p.y(), p.z());
            for (BlockFace side : sides) {
                Block next = next(chest, side);
                if (next != null && pushes(next) == side.getOppositeFace()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * True if a hopper under the chest (either half) leads into a furnace: the chest feeds a
     * smelter, so golems never sort anything into it.
     */
    static boolean feedsFurnace(World world, Set<HomeFinder.Pos> halves) {
        for (HomeFinder.Pos p : halves) {
            Block below = world.getBlockAt(p.x(), p.y() - 1, p.z());
            if (isHopper(below.getType()) && reachesFurnace(below)) {
                return true;
            }
        }
        return false;
    }
}
