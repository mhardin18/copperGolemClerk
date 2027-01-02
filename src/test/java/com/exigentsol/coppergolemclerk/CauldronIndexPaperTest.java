package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

/** CauldronIndex: lava cauldrons as far out as search-distance, without reading every block. */
class CauldronIndexPaperTest extends PaperTest {

    private static final Predicate<Block> LAVA = b -> b.getType() == Material.LAVA_CAULDRON;

    private Block cauldron(int x, int y, int z, Material type) {
        Block b = world.getBlockAt(x, y, z);
        b.setType(type);
        return b;
    }

    private Block nearest(int h, int v, long now) {
        return CauldronIndex.nearest(world.getBlockAt(0, FLOOR, 0), h, v, LAVA, now);
    }

    @Test
    void farCauldronOnlyWithAFarSearch() {
        Block far = cauldron(40, FLOOR, 0, Material.LAVA_CAULDRON);
        assertNull(nearest(32, 8, 0), "40 blocks out, search-distance 32");
        assertEquals(far, nearest(64, 8, 0), "search-distance 64");
    }

    @Test
    void upToEightUpOrDown() {
        Block below = cauldron(5, FLOOR - 6, 5, Material.LAVA_CAULDRON);
        assertEquals(below, nearest(32, 8, 0), "6 below");
        below.setType(Material.STONE);
        cauldron(5, FLOOR - 9, 5, Material.LAVA_CAULDRON);
        assertNull(nearest(32, 8, 0), "9 below");
    }

    @Test
    void theNearestOneWins() {
        cauldron(30, FLOOR, 0, Material.LAVA_CAULDRON);
        Block near = cauldron(-10, FLOOR, 3, Material.LAVA_CAULDRON);
        assertEquals(near, nearest(64, 8, 0));
    }

    @Test
    void fillingAndEmptyingAreSeenAtOnce() {
        Block b = cauldron(12, FLOOR, 0, Material.CAULDRON);
        assertNull(nearest(32, 8, 0), "empty");
        b.setType(Material.LAVA_CAULDRON);
        assertEquals(b, nearest(32, 8, 1), "full a moment later: no wait for the list");
        b.setType(Material.CAULDRON);
        assertNull(nearest(32, 8, 2), "emptied again");
    }

    @Test
    void aNewCauldronIsSeenOnceTheListIsOld() {
        assertNull(nearest(32, 8, 0));
        Block b = cauldron(12, FLOOR, 0, Material.LAVA_CAULDRON);
        assertNull(nearest(32, 8, 1_000), "the chunk's list is still the old one");
        assertEquals(b, nearest(32, 8, CauldronIndex.KEEP_MILLIS + 1));
    }

    @Test
    void aRemovedCauldronIsDroppedAtOnce() {
        Block b = cauldron(12, FLOOR, 0, Material.LAVA_CAULDRON);
        assertEquals(b, nearest(32, 8, 0));
        b.setType(Material.AIR);
        assertNull(nearest(32, 8, 1));
    }

    @Test
    void chunksWithoutCauldronsAreNotScanned() {
        AtomicInteger scanned = new AtomicInteger();
        CauldronIndex.mayHaveCauldron = chunk -> chunk.getX() == 2 && chunk.getZ() == 0;
        CauldronIndex.scan = (chunk, layers) -> {
            scanned.incrementAndGet();
            return PaperTest.cauldronsIn(chunk, layers);
        };
        Block b = cauldron(40, FLOOR, 5, Material.LAVA_CAULDRON); // chunk (2, 0)
        assertEquals(b, nearest(64, 8, 0));
        assertEquals(1, scanned.get(), "only the chunk with a cauldron");
        nearest(64, 8, 10);
        assertEquals(1, scanned.get(), "and its list is reused");
    }

    private final List<Integer> read = new ArrayList<>();

    /** Note which layers of chunk (0, 0), the only one with cauldrons, are read. */
    private void noteLayers() {
        CauldronIndex.mayHaveCauldron = chunk -> chunk.getX() == 0 && chunk.getZ() == 0;
        CauldronIndex.scan = (chunk, layers) -> {
            read.addAll(layers);
            return PaperTest.cauldronsIn(chunk, layers);
        };
    }

    private Block nearestAt(int y, int v, long now) {
        return CauldronIndex.nearest(world.getBlockAt(0, y, 0), 32, v, LAVA, now);
    }

    @Test
    void onlyTheLayersInReachAreRead() {
        noteLayers();
        nearestAt(40, 8, 0); // y 32 to 48: layers 2 (32-47) and 3 (48-63)
        assertEquals(List.of(2, 3), read, "not the whole chunk from bedrock to sky");
        nearestAt(41, 8, 1);
        assertEquals(List.of(2, 3), read, "read already");
        nearestAt(70, 1, 2); // a golem upstairs, riding
        assertEquals(List.of(2, 3, 4), read, "only the layer nobody had asked for");
        nearestAt(40, 8, CauldronIndex.KEEP_MILLIS + 1);
        assertEquals(List.of(2, 3, 4, 2, 3), read, "the list is old: only what is asked for is read again");
    }

    @Test
    void cauldronsOnBothSidesOfALayersEdge() {
        noteLayers();
        Block low = cauldron(3, 47, 0, Material.LAVA_CAULDRON);
        Block high = cauldron(5, 48, 0, Material.LAVA_CAULDRON);
        assertEquals(low, nearestAt(47, 8, 0));
        low.setType(Material.AIR);
        assertEquals(high, nearestAt(47, 8, 1));
        assertEquals(high, nearestAt(40, 8, 2), "8 up is still in reach");
        assertNull(nearestAt(39, 8, 3), "9 up isn't");
    }

    @Test
    void atTheWorldsLowestAndHighestBlock() {
        noteLayers();
        Block bottom = cauldron(2, world.getMinHeight(), 0, Material.LAVA_CAULDRON);
        assertEquals(bottom, nearestAt(world.getMinHeight() + 1, 8, 10_000), "the lowest block");
        Block top = cauldron(2, world.getMaxHeight() - 1, 0, Material.LAVA_CAULDRON);
        assertEquals(top, nearestAt(world.getMaxHeight() - 1, 8, 20_000), "the highest block");
        int lowest = world.getMinHeight() >> 4;
        int highest = (world.getMaxHeight() - 1) >> 4;
        assertTrue(read.stream().allMatch(l -> l >= lowest && l <= highest), "no layer outside the world: " + read);
    }
}
