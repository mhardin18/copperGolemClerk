package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import org.bukkit.Location;
import org.bukkit.entity.CopperGolem;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** The bStats charts: golem count ranges and the features switched on. */
class UsageStatsPaperTest extends PaperTest {

    @Test
    void testsNeverStartBStats() {
        assertEquals("true", System.getProperty(UsageStats.OFF_PROPERTY), "build.gradle.kts sets it for tests");
        assertNull(UsageStats.start(plugin, new GolemSightings(plugin)));
        assertEquals(false, UsageStats.allowed());
    }

    @Test
    void anOwnerWhoTurnedBStatsOffGetsNoSightings(@org.junit.jupiter.api.io.TempDir java.io.File plugins) throws Exception {
        assertEquals(true, UsageStats.enabledInBStatsConfig(plugins), "no bStats config yet: on");
        java.io.File config = new java.io.File(plugins, "bStats/config.yml");
        config.getParentFile().mkdirs();
        java.nio.file.Files.writeString(config.toPath(), "enabled: true\n");
        assertEquals(true, UsageStats.enabledInBStatsConfig(plugins));
        java.nio.file.Files.writeString(config.toPath(), "enabled: false\n");
        assertEquals(false, UsageStats.enabledInBStatsConfig(plugins));
    }

    @Test
    void golemCountsAreSentAsRanges() {
        assertEquals("0", UsageStats.golemRange(0));
        assertEquals("1-5", UsageStats.golemRange(1));
        assertEquals("1-5", UsageStats.golemRange(5));
        assertEquals("6-10", UsageStats.golemRange(6));
        assertEquals("6-10", UsageStats.golemRange(10));
        assertEquals("11-25", UsageStats.golemRange(25));
        assertEquals("26-50", UsageStats.golemRange(26));
        assertEquals("51-100", UsageStats.golemRange(100));
        assertEquals("101-200", UsageStats.golemRange(101));
        assertEquals("101-200", UsageStats.golemRange(200));
        assertEquals("over 200", UsageStats.golemRange(201));
    }

    private static final long HOUR = 60L * 60 * 1000;

    @org.junit.jupiter.api.BeforeEach
    void noSavedSightings() {
        new java.io.File(plugin.getDataFolder(), GolemSightings.FILE).delete();
    }

    @Test
    void onlyGolemsThePluginLooksAfterAreCounted() {
        WorldMock other = server.addSimpleWorld("other");
        golem(2, 2);
        golem(4, 2);
        other.spawn(new Location(other, 2, FLOOR, 2), CopperGolem.class);
        GolemSightings seen = new GolemSightings(plugin);
        seen.sample(1000);
        assertEquals(3, seen.count(1000));

        assertNull(setting("disabled-worlds", "[other]"));
        assertNull(plugin.loadSettings());
        GolemSightings fresh = new GolemSightings(plugin);
        fresh.sample(1000);
        assertEquals(2, fresh.count(1000), "golems in a disabled world are vanilla's");
    }

    @Test
    void golemsStayCountedForADayAfterTheirChunkUnloads() {
        CopperGolem a = golem(2, 2);
        golem(4, 2);
        GolemSightings seen = new GolemSightings(plugin);
        long now = 10 * 24 * HOUR;
        seen.sample(now);
        a.remove(); // gone from the loaded world, as when nobody is near
        seen.sample(now + HOUR);
        assertEquals(2, seen.count(now + HOUR), "seen an hour ago still counts");
        assertEquals("1-5", UsageStats.golems(seen, now + 2 * HOUR));
        assertEquals(1, seen.count(now + 25 * HOUR), "the one not seen for over a day is dropped");
    }

    @Test
    void sightingsSurviveARestart() {
        golem(2, 2);
        golem(4, 2);
        GolemSightings seen = new GolemSightings(plugin);
        long now = System.currentTimeMillis();
        seen.sample(now);
        seen.save(now);
        for (CopperGolem g : world.getEntitiesByClass(CopperGolem.class)) {
            g.remove();
        }
        GolemSightings after = new GolemSightings(plugin);
        assertEquals(2, after.count(now), "read back from " + GolemSightings.FILE);
        assertEquals(0, after.count(now + 25 * HOUR));
    }

    @Test
    void featuresAreOneWhenOnAndZeroWhenOff() {
        assertEquals(Map.of("Furnace feeding", 1, "Reach above vanilla", 0, "Greetings", 1, "Cushions", 1,
                "Avoid cauldrons", 1), UsageStats.features(plugin), "the defaults");

        assertNull(setting("furnace-feeding", "false"));
        assertNull(setting("take-reach", "4"));
        assertNull(setting("greet-other-golems", "false"));
        assertNull(setting("sit-on-cushions", "false"));
        assertNull(setting("avoid-cauldrons", "false"));
        assertNull(plugin.loadSettings());
        assertEquals(Map.of("Furnace feeding", 0, "Reach above vanilla", 1, "Greetings", 0, "Cushions", 0,
                "Avoid cauldrons", 0), UsageStats.features(plugin));
    }

    @Test
    void anUnreadableSightingsFileIsKeptAsABrokenCopyAndSavesGoThroughANewFile() throws java.io.IOException {
        java.io.File file = new java.io.File(plugin.getDataFolder(), GolemSightings.FILE);
        file.getParentFile().mkdirs();
        java.nio.file.Files.writeString(file.toPath(), "[[[ not yaml");
        GolemSightings seen = new GolemSightings(plugin);
        java.io.File[] broken = plugin.getDataFolder().listFiles((d, n) -> n.startsWith(GolemSightings.FILE + ".broken-"));
        assertEquals(1, broken.length);
        java.io.File link = new java.io.File(plugin.getDataFolder(), "sightings-link.yml");
        java.nio.file.Files.createLink(link.toPath(), file.toPath());
        golem(2, 2);
        long now = System.currentTimeMillis();
        seen.sample(now);
        seen.save(now);
        assertEquals("[[[ not yaml", java.nio.file.Files.readString(link.toPath()));
        assertEquals(1, new GolemSightings(plugin).count(now));
    }
}
