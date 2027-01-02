package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

/**
 * Where the cauldrons are, chunk by chunk: for golems looking for lava within search-distance,
 * and for avoid-cauldrons, which listens for mob moves only while a golem is near a filled one.
 * Cauldrons aren't block entities, so they can't be listed the way chests are, and reading
 * every block out to 128 was far too slow. Instead each chunk is asked whether it has a
 * cauldron at all (a quick look at its block palette); only chunks that do are scanned,
 * and of those only the 16-block layers golems look at. What's
 * found is kept for a few seconds and shared by every golem. It isn't kept up to date by block
 * events, since /setblock and world editors place blocks without any, so a new cauldron is
 * seen within KEEP_MILLIS. Whether a cauldron is full, or fed by dripstone, is checked on the
 * block itself each time.
 */
final class CauldronIndex {

    /** How long a chunk's list of cauldrons is kept before it's looked at again. */
    static final long KEEP_MILLIS = 5_000;
    /** How far up or down golems look for a cauldron: the same as for chests and furnaces. */
    static final int VERTICAL = 8;

    private static BlockData[] kinds;

    /** Any cauldron: empty, lava, water or powder snow (furnace feeding wants the first two, avoid-cauldrons the last three). */
    static boolean isCauldron(Material type) {
        return type == Material.CAULDRON || type == Material.LAVA_CAULDRON || type == Material.WATER_CAULDRON
                || type == Material.POWDER_SNOW_CAULDRON;
    }

    /** Whether a chunk may have a cauldron. A seam: MockBukkit lacks Chunk.contains. */
    static Predicate<Chunk> mayHaveCauldron = chunk -> {
        if (kinds == null) {
            // Water and powder snow cauldrons have levels: each level is its own block state.
            List<BlockData> all = new ArrayList<>();
            all.add(Material.CAULDRON.createBlockData());
            all.add(Material.LAVA_CAULDRON.createBlockData());
            for (Material leveled : new Material[] {Material.WATER_CAULDRON, Material.POWDER_SNOW_CAULDRON}) {
                for (int level = 1; level <= 3; level++) {
                    org.bukkit.block.data.Levelled data = (org.bukkit.block.data.Levelled) leveled.createBlockData();
                    data.setLevel(level);
                    all.add(data);
                }
            }
            kinds = all.toArray(new BlockData[0]);
        }
        for (BlockData kind : kinds) {
            if (chunk.contains(kind)) {
                return true;
            }
        }
        return false;
    };

    /**
     * Every cauldron (see isCauldron) in these layers of a chunk: layer n is y 16n to 16n+15.
     * A seam: MockBukkit lacks chunk snapshots.
     */
    static BiFunction<Chunk, List<Integer>, Map<Integer, List<HomeFinder.Pos>>> scan = CauldronIndex::scanSnapshot;

    private record Key(UUID world, int x, int z) {
    }

    /** The layers of a chunk looked at so far; a layer is read when a golem near it first asks. */
    private record Entry(long at, boolean mayHave, Map<Integer, List<HomeFinder.Pos>> layers) {
    }

    private static final Map<Key, Entry> chunks = new HashMap<>();
    private static long prunedAt;

    private CauldronIndex() {
    }

    /**
     * The nearest cauldron that passes `wanted`, within `h` blocks sideways and `v` up or down
     * of `at`, in loaded chunks; or null.
     */
    static Block nearest(Block at, int h, int v, Predicate<Block> wanted, long now) {
        World world = at.getWorld();
        prune(now);
        int lowest = Math.max(at.getY() - v, world.getMinHeight()) >> 4;
        int highest = Math.min(at.getY() + v, world.getMaxHeight() - 1) >> 4;
        Block best = null;
        long bestDist = Long.MAX_VALUE;
        for (int cx = (at.getX() - h) >> 4; cx <= (at.getX() + h) >> 4; cx++) {
            for (int cz = (at.getZ() - h) >> 4; cz <= (at.getZ() + h) >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz)) {
                    continue;
                }
                for (HomeFinder.Pos p : cauldrons(world, cx, cz, lowest, highest, now)) {
                    long dx = p.x() - at.getX();
                    long dy = p.y() - at.getY();
                    long dz = p.z() - at.getZ();
                    long d = dx * dx + dy * dy + dz * dz;
                    if (Math.abs(dx) > h || Math.abs(dz) > h || Math.abs(dy) > v || d >= bestDist) {
                        continue;
                    }
                    Block b = world.getBlockAt(p.x(), p.y(), p.z());
                    if (wanted.test(b)) {
                        best = b;
                        bestDist = d;
                    }
                }
            }
        }
        return best;
    }

    /** The cauldrons in these layers of a chunk. Reading whole chunks took 55 ms where many had cauldrons. */
    private static List<HomeFinder.Pos> cauldrons(World world, int cx, int cz, int lowest, int highest, long now) {
        Key key = new Key(world.getUID(), cx, cz);
        Entry entry = chunks.get(key);
        if (entry == null || now - entry.at() > KEEP_MILLIS) {
            entry = new Entry(now, mayHaveCauldron.test(world.getChunkAt(cx, cz)), new HashMap<>());
            chunks.put(key, entry);
        }
        if (!entry.mayHave()) {
            return List.of();
        }
        List<Integer> missing = new ArrayList<>();
        for (int layer = lowest; layer <= highest; layer++) {
            if (!entry.layers().containsKey(layer)) {
                missing.add(layer);
            }
        }
        if (!missing.isEmpty()) {
            entry.layers().putAll(scan.apply(world.getChunkAt(cx, cz), missing));
        }
        List<HomeFinder.Pos> found = new ArrayList<>();
        for (int layer = lowest; layer <= highest; layer++) {
            found.addAll(entry.layers().getOrDefault(layer, List.of()));
        }
        return found;
    }

    private static Map<Integer, List<HomeFinder.Pos>> scanSnapshot(Chunk chunk, List<Integer> layers) {
        Map<Integer, List<HomeFinder.Pos>> found = new HashMap<>();
        ChunkSnapshot snap = chunk.getChunkSnapshot(false, false, false);
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        World world = chunk.getWorld();
        for (int layer : layers) {
            List<HomeFinder.Pos> here = new ArrayList<>();
            found.put(layer, here);
            int top = Math.min((layer << 4) + 16, world.getMaxHeight());
            for (int y = Math.max(layer << 4, world.getMinHeight()); y < top; y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (isCauldron(snap.getBlockType(x, y, z))) {
                            here.add(new HomeFinder.Pos(baseX + x, y, baseZ + z));
                        }
                    }
                }
            }
        }
        return found;
    }

    /** Drop lists no one has asked for in a while (chunks golems have left, unloaded ones). */
    private static void prune(long now) {
        if (now - prunedAt < 30_000) {
            return;
        }
        prunedAt = now;
        for (Iterator<Entry> it = chunks.values().iterator(); it.hasNext(); ) {
            if (now - it.next().at() > KEEP_MILLIS) {
                it.remove();
            }
        }
    }

    /** Forget everything (plugin disable, unit tests). */
    static void clear() {
        chunks.clear();
        prunedAt = 0;
    }
}
