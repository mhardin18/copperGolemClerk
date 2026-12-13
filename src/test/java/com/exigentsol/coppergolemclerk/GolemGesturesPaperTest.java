package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.CopperGolem;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

/** GolemGestures: the AI pause during the chest animation is always let go. */
class GolemGesturesPaperTest extends PaperTest {

    @org.junit.jupiter.api.BeforeEach
    void noMarkers() {
        setting("mode-markers", "false"); // their display entities need API the test server lacks
    }

    PathGolem pg(UUID id, double x, double z) {
        PathGolem golem = new PathGolem(server, id);
        golem.setLocation(new Location(world, x + 0.5, FLOOR, z + 0.5));
        server.registerEntity(golem);
        return golem;
    }

    NamespacedKey mark() {
        return new NamespacedKey(plugin, "gesture");
    }

    @Test
    void gesturePausesThenReleases() {
        Block chest = copperChest(1, 0);
        PathGolem g = pg(UUID.randomUUID(), 0, 0);
        plugin.gestures().put(g, chest);
        assertFalse(g.isAware(), "stands still for the lid");
        assertTrue(g.getPersistentDataContainer().has(mark()));
        server.getScheduler().performTicks(ReachDelivery.LID_OPEN_TICKS + 1);
        assertTrue(g.isAware());
        assertFalse(g.getPersistentDataContainer().has(mark()));
        assertEquals(CopperGolem.State.IDLE, g.getGolemState());
    }

    /** Unloaded and loaded again (a new entity object, same UUID) mid-gesture: the new one is let go. */
    @Test
    void reloadedMidGestureIsReleased() {
        Block chest = copperChest(1, 0);
        UUID id = UUID.randomUUID();
        PathGolem old = pg(id, 0, 0);
        plugin.gestures().put(old, chest);
        server.getScheduler().performTicks(5);
        old.remove();
        // The saved golem comes back paused, with the mark.
        PathGolem fresh = pg(id, 0, 0);
        fresh.setAware(false);
        fresh.getPersistentDataContainer().set(mark(), PersistentDataType.BYTE, (byte) 1);
        plugin.gestures().onAdd(new EntityAddToWorldEvent(fresh, world));
        assertTrue(fresh.isAware(), "the hold was the old object's: let go at once");
        server.getScheduler().performTicks(ReachDelivery.LID_OPEN_TICKS + 1);
        assertTrue(fresh.isAware(), "still on after the gesture ends");
        assertFalse(fresh.getPersistentDataContainer().has(mark()));
    }

    /** The task finds the golem again by UUID, even if onAdd never saw the new object. */
    @Test
    void newObjectMidGestureIsReleasedWhenTheGestureEnds() {
        Block chest = copperChest(1, 0);
        UUID id = UUID.randomUUID();
        PathGolem old = pg(id, 0, 0);
        plugin.gestures().put(old, chest);
        old.remove();
        PathGolem fresh = pg(id, 0, 0);
        fresh.setAware(false);
        fresh.getPersistentDataContainer().set(mark(), PersistentDataType.BYTE, (byte) 1);
        server.getScheduler().performTicks(ReachDelivery.LID_OPEN_TICKS + 1);
        assertTrue(fresh.isAware());
        assertFalse(fresh.getPersistentDataContainer().has(mark()));
    }

    /** A second gesture on a golem already held by a live gesture doesn't release it early. */
    @Test
    void addedWhileItsOwnGestureRunsStaysPaused() {
        Block chest = copperChest(1, 0);
        PathGolem g = pg(UUID.randomUUID(), 0, 0);
        plugin.gestures().put(g, chest);
        plugin.gestures().onAdd(new EntityAddToWorldEvent(g, world));
        assertFalse(g.isAware(), "same object, gesture still running");
    }
}
