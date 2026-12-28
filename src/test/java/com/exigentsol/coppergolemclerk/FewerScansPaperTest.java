package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Furnace;
import org.bukkit.entity.CopperGolem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Searches look at each chunk in range once, and only at chunks in range. */
class FewerScansPaperTest extends PaperTest {

    /** Chunks a 32-block search reaches into from the middle of a chunk: 5 by 5. */
    private static final int IN_RANGE = 25;

    private final AtomicInteger listings = new AtomicInteger();

    @BeforeEach
    void countListings() { // the index is off in tests, so every look at a chunk lists it
        var real = ContainerIndex.blockEntities;
        ContainerIndex.blockEntities = chunk -> {
            listings.incrementAndGet();
            return real.apply(chunk);
        };
    }

    private List<BlockState> chestsFrom(double x, double z) {
        return HomeFinder.containersInRange(new Location(world, x, FLOOR, z), false, HomeFinder::isDestination);
    }

    @Test
    void onlyChunksInRangeAreRead() {
        chestsFrom(8.5, 8.5);
        assertEquals(IN_RANGE, listings.get());
    }

    @Test
    void chestsAtTheVeryEdgeAreFoundOnEverySide() {
        for (int at : new int[] {0, 8, 15, -1, -8, -16}) {
            Block[] edge = {chest(at + 32, at), chest(at - 32, at), chest(at, at + 32), chest(at, at - 32)};
            Block[] past = {chest(at + 33, at), chest(at - 33, at), chest(at, at + 33), chest(at, at - 33)};
            assertEquals(4, chestsFrom(at + 0.5, at + 0.5).size(), "from " + at);
            for (Block b : edge) {
                b.setType(Material.AIR);
            }
            for (Block b : past) {
                b.setType(Material.AIR);
            }
        }
    }

    @Test
    void nearestFirst() {
        Block far = chest(20, 0);
        Block near = chest(-3, 0);
        Block middle = chest(0, 9);
        assertEquals(List.of(near, middle, far), chestsFrom(0.5, 0.5).stream().map(BlockState::getBlock).toList());
    }

    @Test
    void aNewSearchScansOnce() {
        Block home = chest(3, 8, item(Material.OAK_LOG, 1));
        CopperGolem golem = golem(8.5, 8.5);
        listings.set(0);
        HomeFinder homes = plugin.sortListener().homes();
        var found = homes.homesFor(golem, item(Material.OAK_LOG, 16));
        assertTrue(found.matching().contains(HomeFinder.Pos.of(home)));
        assertEquals(IN_RANGE, listings.get(), "the time limits and the choice come from the same scan");
    }

    @Test
    void allFuelsAreLookedForInOnePass() {
        Block furnace = container(8, FLOOR, 4, Material.FURNACE);
        sign(chest(2, 8, item(Material.COAL, 8)), "[Fuel]"); // nearer, but charcoal is first in furnace-fuel
        sign(chest(20, 8, item(Material.CHARCOAL, 8)), "[Fuel]");
        listings.set(0);
        var pick = plugin.sortListener().furnaces().bestFuelNear((Furnace) furnace.getState(false),
                new Location(world, 8.5, FLOOR, 8.5), false);
        assertEquals(Material.CHARCOAL, pick.type());
        assertEquals(HomeFinder.Pos.of(world.getBlockAt(20, FLOOR, 8)), HomeFinder.Pos.of(pick.source()));
        assertEquals(IN_RANGE, listings.get());
    }

    @Test
    void eachFuelComesFromItsNearestChest() {
        Block furnace = container(8, FLOOR, 4, Material.FURNACE);
        sign(chest(20, 8, item(Material.CHARCOAL, 64)), "[Fuel]");
        sign(chest(4, 8, item(Material.CHARCOAL, 1), item(Material.COAL, 1)), "[Fuel]");
        chest(7, 8, item(Material.CHARCOAL, 64)); // no [Fuel] sign
        var pick = plugin.sortListener().furnaces().bestFuelNear((Furnace) furnace.getState(false),
                new Location(world, 8.5, FLOOR, 8.5), false);
        assertEquals(HomeFinder.Pos.of(world.getBlockAt(4, FLOOR, 8)), HomeFinder.Pos.of(pick.source()));
    }
}
