package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.bukkit.Location;
import org.bukkit.entity.CopperGolem;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A golem's note of the chest it has open, left set after its use was cut short, is cleared. */
class StaleChestOpensPaperTest extends PaperTest {

    /** Stands in for the server's own field and method. */
    private static final class FakeNotes implements StaleChestOpens.Notes {
        final Map<UUID, Object> notes = new HashMap<>();
        final List<UUID> cleared = new ArrayList<>();
        boolean broken;

        @Override
        public Object read(CopperGolem golem) throws ReflectiveOperationException {
            if (broken) {
                throw new NoSuchFieldException("openedChestPos");
            }
            return notes.get(golem.getUniqueId());
        }

        @Override
        public void clear(CopperGolem golem) {
            notes.remove(golem.getUniqueId());
            cleared.add(golem.getUniqueId());
        }
    }

    private final FakeNotes notes = new FakeNotes();
    private final List<LogRecord> log = new ArrayList<>();
    private Handler handler;
    private StaleChestOpens stale;

    @BeforeEach
    void setUp() {
        stale = new StaleChestOpens(plugin, notes);
        setting("mode-markers", "false"); // their display entities need API the test server lacks
        handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                log.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        plugin.getLogger().addHandler(handler);
    }

    @AfterEach
    void tearDown() {
        plugin.getLogger().removeHandler(handler);
    }

    private PathGolem golemAt(double x, double z) {
        PathGolem g = new PathGolem(server);
        g.setLocation(new Location(world, x + 0.5, FLOOR, z + 0.5));
        server.registerEntity(g);
        return g;
    }

    /** Sweep once a second for this many ticks, as the plugin does. */
    private void run(int ticks) {
        for (int t = 0; t < ticks; t += StaleChestOpens.SWEEP_TICKS) {
            server.getScheduler().performTicks(StaleChestOpens.SWEEP_TICKS);
            stale.sweep();
        }
    }

    private long count(Level level, String containing) {
        return log.stream().filter(r -> r.getLevel() == level && r.getMessage().contains(containing)).count();
    }

    @Test
    void aNoteLeftOnOneChestIsClearedOnce() {
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "BlockPos{x=3, y=64, z=3}");
        run(StaleChestOpens.STALE_TICKS);
        assertTrue(notes.cleared.isEmpty(), "not yet: " + notes.cleared);
        run(StaleChestOpens.SWEEP_TICKS * 2);
        assertEquals(List.of(golem.getUniqueId()), notes.cleared);
        run(StaleChestOpens.STALE_TICKS * 2);
        assertEquals(1, notes.cleared.size(), "cleared once");
    }

    @Test
    void aUseThatEndsInTimeIsLeftAlone() {
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "chest A");
        run(60); // a use: 60 ticks
        notes.notes.remove(golem.getUniqueId());
        run(StaleChestOpens.STALE_TICKS * 2);
        assertTrue(notes.cleared.isEmpty(), notes.cleared.toString());
    }

    @Test
    void aNewChestStartsTheClockAgain() {
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "chest A");
        run(80);
        notes.notes.put(golem.getUniqueId(), "chest B");
        run(80);
        assertTrue(notes.cleared.isEmpty(), "160 ticks in all, but 80 on each chest: " + notes.cleared);
        run(StaleChestOpens.STALE_TICKS);
        assertEquals(List.of(golem.getUniqueId()), notes.cleared);
    }

    @Test
    void theSameChestAgainAfterAGapStartsTheClockAgain() {
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "chest A");
        run(80);
        notes.notes.remove(golem.getUniqueId()); // it set off for another chest
        run(StaleChestOpens.SWEEP_TICKS);
        notes.notes.put(golem.getUniqueId(), "chest A");
        run(80);
        assertTrue(notes.cleared.isEmpty(), notes.cleared.toString());
    }

    @Test
    void golemsInADisabledWorldAreLeftAsInVanilla() {
        setting("disabled-worlds", "[world]");
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "chest A");
        run(StaleChestOpens.STALE_TICKS * 2);
        assertTrue(notes.cleared.isEmpty(), notes.cleared.toString());
    }

    @Test
    void withDebugTheClearingIsLogged() {
        setting("debug", "true");
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "BlockPos{x=3, y=64, z=3}");
        run(StaleChestOpens.STALE_TICKS + StaleChestOpens.SWEEP_TICKS * 2);
        assertEquals(1, count(Level.INFO, "still had the chest at 3,64,3 open after"), log.stream().map(LogRecord::getMessage).toList().toString());
        assertEquals(1, count(Level.INFO, "state IDLE, at 3,64,4"));
    }

    @Test
    void aServerWithoutTheFieldWarnsOnceAndStops() {
        PathGolem golem = golemAt(3, 4);
        notes.notes.put(golem.getUniqueId(), "chest A");
        notes.broken = true;
        run(StaleChestOpens.STALE_TICKS * 2);
        assertEquals(1, count(Level.WARNING, "Can't read which chest a copper golem has open"));
        notes.broken = false;
        run(StaleChestOpens.STALE_TICKS * 2);
        assertTrue(notes.cleared.isEmpty(), "stopped for good: " + notes.cleared);
    }

    @Test
    void theTestServersGolemsHaveNoNoteToRead() throws ReflectiveOperationException {
        // MockBukkit's golems aren't the server's own entities: no note, and no warning.
        StaleChestOpens.ReflectedNotes reflected = new StaleChestOpens.ReflectedNotes();
        assertEquals(null, reflected.read(golemAt(3, 4)));
        new StaleChestOpens(plugin).sweep();
        assertEquals(0, count(Level.WARNING, "Can't read"));
    }
}
