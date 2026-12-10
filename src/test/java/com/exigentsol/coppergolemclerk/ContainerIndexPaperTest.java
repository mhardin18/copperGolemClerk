package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.BlockPlaceEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** ContainerIndex: a chunk's containers listed once and shared, forgotten when blocks change. */
class ContainerIndexPaperTest extends PaperTest {

    AtomicInteger listings = new AtomicInteger();

    @BeforeEach
    void countListings() {
        ContainerIndex.keepMillis = 1_000;
        var real = ContainerIndex.blockEntities;
        ContainerIndex.blockEntities = chunk -> {
            listings.incrementAndGet();
            return real.apply(chunk);
        };
    }

    @Test
    void aChunkIsListedOnceWhileFresh() {
        chest(0, 0);
        List<BlockState> first = ContainerIndex.containers(world, 0, 0, 10_000);
        List<BlockState> again = ContainerIndex.containers(world, 0, 0, 10_500);
        assertSame(first, again);
        assertEquals(1, listings.get());
        assertEquals(1, first.size());
        ContainerIndex.containers(world, 0, 0, 11_001);
        assertEquals(2, listings.get(), "listed again once older than keepMillis");
    }

    @Test
    void onlyContainersAreKept() {
        chest(0, 0);
        world.getBlockAt(2, FLOOR, 0).setType(Material.OAK_SIGN);
        assertEquals(1, ContainerIndex.containers(world, 0, 0, 10_000).size());
    }

    @Test
    void placingABlockForgetsItsChunk() {
        ContainerIndex.containers(world, 0, 0, 10_000);
        Block placed = chest(1, 1);
        new ContainerIndex().onPlace(new BlockPlaceEvent(placed, placed.getState(), placed.getRelative(0, -1, 0),
                item(Material.CHEST, 1), null, true, org.bukkit.inventory.EquipmentSlot.HAND));
        assertEquals(1, ContainerIndex.containers(world, 0, 0, 10_100).size(), "the new chest is seen at once");
        assertEquals(2, listings.get());
    }

    @Test
    void aContainerRemovedWithoutAnEventIsSkipped() {
        Block chest = chest(0, 0);
        BlockState state = ContainerIndex.containers(world, 0, 0, 10_000).get(0);
        assertTrue(ContainerIndex.stillThere(state));
        chest.setType(Material.STONE); // like /setblock: no event
        assertFalse(ContainerIndex.stillThere(state));
        assertEquals(0, ContainerIndex.containers(world, 0, 0, 10_100).size(), "its chunk was listed again");
    }

    @Test
    void containersWithinUsesTheSharedList() {
        chest(0, 0);
        chest(3, 0);
        org.bukkit.Location at = world.getBlockAt(1, FLOOR, 0).getLocation();
        HomeFinder.containersWithin(at, 8, 8, t -> true);
        HomeFinder.containersWithin(at, 8, 8, t -> true);
        int afterTwo = listings.get();
        HomeFinder.containersWithin(at, 8, 8, t -> true);
        assertEquals(afterTwo, listings.get(), "no chunk listed again");
    }
}
