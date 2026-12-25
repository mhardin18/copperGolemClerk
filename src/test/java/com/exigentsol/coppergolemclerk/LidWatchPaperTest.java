package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import org.bukkit.GameEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.event.world.GenericGameEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Debug's lid watch: chest lids a golem opened that stay open, and golems sent off from one. */
class LidWatchPaperTest extends PaperTest {

    private final List<String> log = new ArrayList<>();
    private Handler handler;
    private LidWatch watch;

    @BeforeEach
    void capture() {
        handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getMessage().startsWith("Lid watch:")) {
                    log.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        plugin.getLogger().addHandler(handler);
        watch = plugin.lidWatch();
        setting("mode-markers", "false"); // their display entities need API the test server lacks
        setting("debug", "true");
    }

    @AfterEach
    void release() {
        plugin.getLogger().removeHandler(handler);
    }

    private PathGolem golemAt(double x, double z) {
        PathGolem g = new PathGolem(server);
        g.setLocation(new Location(world, x + 0.5, FLOOR, z + 0.5));
        server.registerEntity(g);
        return g;
    }

    private void fire(GameEvent what, Block at, Entity by) {
        server.getPluginManager().callEvent(new GenericGameEvent(what,
                new Location(world, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5), by, 16, false));
    }

    private List<String> lines(String containing) {
        return log.stream().filter(l -> l.contains(containing)).toList();
    }

    @Test
    void debugOffRecordsAndLogsNothing() {
        setting("debug", "false");
        Block chest = chest(3, 3);
        PathGolem golem = golemAt(3, 4);
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        assertEquals(0, watch.recorded());
        PluginPaths.moveTo(golem, new Location(world, 20, FLOOR, 20));
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        assertTrue(log.isEmpty(), log.toString());
    }

    @Test
    void openThenCloseReportsNothing() {
        Block chest = chest(3, 3);
        PathGolem golem = golemAt(3, 4);
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        assertEquals(1, watch.recorded());
        server.getScheduler().performTicks(60);
        fire(GameEvent.CONTAINER_CLOSE, chest, golem);
        assertEquals(0, watch.recorded());
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        assertTrue(log.isEmpty(), log.toString());
    }

    @Test
    void playersAndOtherEntitiesAreIgnored() {
        Block chest = chest(3, 3);
        fire(GameEvent.CONTAINER_OPEN, chest, server.addPlayer());
        assertEquals(0, watch.recorded());
    }

    @Test
    void aLidVanillasRecheckRaisedIsWatchedAndNamesTheGolemsNearIt() {
        // A golem that still counts as having the chest open came back within 3 blocks: vanilla
        // raises the lid again with no entity, so there is no golem to name, only those near it.
        Block chest = chest(3, 3);
        PathGolem near = golemAt(3, 5);
        golemAt(12, 3); // too far to be holding it
        fire(GameEvent.CONTAINER_OPEN, chest, null);
        assertEquals(1, watch.recorded());
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        List<String> stuck = lines("is still open");
        assertEquals(1, stuck.size(), log.toString());
        String line = stuck.get(0);
        assertTrue(line.contains("after vanilla's recheck"), line);
        assertTrue(line.contains("Golems near it now: golem " + near.getUniqueId().toString().substring(0, 8)
                + " 2.1 blocks away, holding -, state IDLE, at 3,64,5, jobs: none"), line);
        assertTrue(!line.contains(";"), "only the near golem: " + line);
        fire(GameEvent.CONTAINER_CLOSE, chest, null);
        assertEquals(0, watch.recorded());
        assertEquals(1, lines("closed after").size(), log.toString());
    }

    @Test
    void aRecheckDoesNotReplaceTheGolemThatOpenedIt() {
        Block chest = chest(3, 3);
        PathGolem golem = golemAt(3, 4);
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        fire(GameEvent.CONTAINER_OPEN, chest, null);
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        List<String> stuck = lines("is still open");
        assertEquals(1, stuck.size(), log.toString());
        assertTrue(stuck.get(0).contains("after golem " + golem.getUniqueId().toString().substring(0, 8)), stuck.get(0));
    }

    @Test
    void aLidLeftOpenIsReportedOnceWithWhatTheGolemWasDoing() {
        Block chest = chest(3, 3);
        PathGolem golem = golemAt(3, 4);
        golem.getEquipment().setItemInMainHand(item(Material.COBBLESTONE, 16));
        golem.state = org.bukkit.entity.CopperGolem.State.GETTING_ITEM;
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        golem.setLocation(new Location(world, 13.5, FLOOR, 3.5)); // moved off by something else
        golem.getEquipment().setItemInMainHand(item(Material.AIR, 1));
        golem.state = org.bukkit.entity.CopperGolem.State.IDLE;
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        List<String> stuck = lines("is still open");
        assertEquals(1, stuck.size(), log.toString());
        String line = stuck.get(0);
        assertTrue(line.contains("the chest at world 3,64,3"), line);
        assertTrue(line.contains("golem " + golem.getUniqueId().toString().substring(0, 8)), line);
        assertTrue(line.contains("Then: holding COBBLESTONE x16, state GETTING_ITEM, at 3,64,4"), line);
        assertTrue(line.contains("Now: 10.0 blocks away, holding -, state IDLE, at 13,64,3"), line);
        server.getScheduler().performTicks(LidWatch.SWEEP_TICKS * 4);
        assertEquals(1, lines("is still open").size(), "reported once: " + log);
        fire(GameEvent.CONTAINER_CLOSE, chest, golem);
        List<String> closed = lines("closed after");
        assertEquals(1, closed.size(), log.toString());
        assertTrue(closed.get(0).contains("the chest at 3,64,3 closed after"), closed.get(0));
    }

    @Test
    void anotherChestsCloseDoesNotClearIt() {
        Block chest = chest(3, 3);
        Block other = chest(8, 3);
        PathGolem golem = golemAt(3, 4);
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        fire(GameEvent.CONTAINER_CLOSE, other, golem);
        assertEquals(1, watch.recorded());
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        assertEquals(1, lines("is still open").size(), log.toString());
    }

    @Test
    void aDoubleChestIsOneRecordClearedByEitherHalf() {
        Block left = half(5, Material.CHEST, org.bukkit.block.data.type.Chest.Type.LEFT);
        Block right = half(6, Material.CHEST, org.bukkit.block.data.type.Chest.Type.RIGHT);
        PathGolem golem = golemAt(5, 4);
        fire(GameEvent.CONTAINER_OPEN, right, golem);
        fire(GameEvent.CONTAINER_OPEN, left, golem); // vanilla opens both halves
        assertEquals(1, watch.recorded());
        fire(GameEvent.CONTAINER_CLOSE, left, null);
        assertEquals(0, watch.recorded());
        assertEquals(LidWatch.keyOf(left), LidWatch.keyOf(right));
    }

    private Block half(int x, Material type, org.bukkit.block.data.type.Chest.Type side) {
        Block b = world.getBlockAt(x, FLOOR, 5);
        b.setType(type);
        org.bukkit.block.data.type.Chest d = (org.bukkit.block.data.type.Chest) b.getBlockData();
        d.setType(side);
        d.setFacing(BlockFace.NORTH);
        b.setBlockData(d);
        return b;
    }

    @Test
    void aGolemSentAwayMidVisitIsLoggedOnceWithTheCodeThatSentIt() {
        Block chest = chest(3, 3);
        PathGolem golem = golemAt(3, 4);
        golem.getEquipment().setItemInMainHand(item(Material.OAK_LOG, 2));
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        server.getScheduler().performTicks(15);
        PluginPaths.moveTo(golem, new Location(world, 20, FLOOR, 20));
        PluginPaths.moveTo(golem, new Location(world, 21, FLOOR, 20));
        List<String> sent = lines("sent ");
        assertEquals(1, sent.size(), log.toString());
        String line = sent.get(0);
        assertTrue(line.contains("sent to walk to 20.0,64.00,20.0 by LidWatchPaperTest."), line);
        assertTrue(line.contains("the chest at 3,64,3 it opened 15 ticks ago is still open"), line);
        assertTrue(line.contains("now holding OAK_LOG x2"), line);
        assertTrue(line.contains("jobs: none"), line);
    }

    @Test
    void aGolemWithoutAnOpenLidIsNotLoggedWhenSent() {
        Block chest = chest(3, 3);
        PathGolem golem = golemAt(3, 4);
        PathGolem other = golemAt(4, 4);
        fire(GameEvent.CONTAINER_OPEN, chest, golem);
        fire(GameEvent.CONTAINER_CLOSE, chest, golem);
        PluginPaths.moveTo(golem, new Location(world, 20, FLOOR, 20));
        PluginPaths.moveTo(other, new Location(world, 20, FLOOR, 20));
        assertTrue(log.isEmpty(), log.toString());
    }

    @Test
    void thePluginsOwnLidFlashIsNotReported() {
        Block chest = chest(3, 3);
        ReachDelivery.flashLid(plugin, chest);
        assertEquals(1, watch.recorded());
        server.getScheduler().performTicks(ReachDelivery.LID_OPEN_TICKS + 1);
        assertEquals(0, watch.recorded());
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        assertTrue(log.isEmpty(), log.toString());
    }

    @Test
    void aBrokenChestIsDropped() {
        Block chest = chest(3, 3);
        fire(GameEvent.CONTAINER_OPEN, chest, golemAt(3, 4));
        chest.setType(Material.AIR);
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        assertEquals(0, watch.recorded());
        assertTrue(log.isEmpty(), log.toString());
    }

    @Test
    void turningDebugOffClearsEverything() {
        Block chest = chest(3, 3);
        fire(GameEvent.CONTAINER_OPEN, chest, golemAt(3, 4));
        assertEquals(1, watch.recorded());
        setting("debug", "false");
        server.getScheduler().performTicks(LidWatch.SWEEP_TICKS);
        assertEquals(0, watch.recorded());
        setting("debug", "true");
        server.getScheduler().performTicks(LidWatch.STUCK_TICKS + LidWatch.SWEEP_TICKS);
        assertTrue(log.isEmpty(), log.toString());
    }
}
