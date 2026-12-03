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
        assertNull(UsageStats.start(plugin));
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

    @Test
    void onlyGolemsThePluginLooksAfterAreCounted() {
        WorldMock other = server.addSimpleWorld("other");
        golem(2, 2);
        golem(4, 2);
        other.spawn(new Location(other, 2, FLOOR, 2), CopperGolem.class);
        assertEquals(3, UsageStats.countGolems(plugin));

        assertNull(setting("disabled-worlds", "[other]"));
        assertNull(plugin.loadSettings());
        assertEquals(2, UsageStats.countGolems(plugin), "golems in a disabled world are vanilla's");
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
}
