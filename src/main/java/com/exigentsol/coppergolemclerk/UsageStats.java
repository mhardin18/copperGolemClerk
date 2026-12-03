package com.exigentsol.coppergolemclerk;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedPie;
import org.bstats.charts.SimplePie;
import org.bukkit.World;
import org.bukkit.entity.CopperGolem;

/**
 * Anonymous usage statistics on bStats (https://bstats.org/plugin/bukkit/CopperGolemClerk/35857).
 * Besides bStats' own server data, two charts: how many golems the plugin looks after, and which
 * optional features are switched on. bStats asks for the data every 30 minutes on the main thread
 * and sends it from its own thread. Server owners turn it off in plugins/bStats/config.yml.
 */
final class UsageStats {
    static final int PLUGIN_ID = 35857;
    /** Set by the unit tests, so a test JVM never sends anything. */
    static final String OFF_PROPERTY = "coppergolemclerk.noUsageStats";

    private UsageStats() {}

    /** Starts bStats, or returns null when it is turned off for this JVM. */
    static Metrics start(CopperGolemClerk plugin) {
        if (Boolean.getBoolean(OFF_PROPERTY)) {
            return null;
        }
        Metrics metrics = new Metrics(plugin, PLUGIN_ID);
        metrics.addCustomChart(new SimplePie("golems", () -> golemRange(countGolems(plugin))));
        metrics.addCustomChart(new AdvancedPie("features", () -> features(plugin)));
        return metrics;
    }

    /** Copper golems in loaded chunks that the plugin looks after (not vanilla-mode ones). */
    static int countGolems(CopperGolemClerk plugin) {
        int count = 0;
        for (World world : plugin.getServer().getWorlds()) {
            for (CopperGolem golem : world.getEntitiesByClass(CopperGolem.class)) {
                if (plugin.manages(golem)) {
                    count++;
                }
            }
        }
        return count;
    }

    /** The golem count as a range, so no server is identifiable by its exact number. */
    static String golemRange(int golems) {
        if (golems <= 0) return "0";
        if (golems <= 5) return "1-5";
        if (golems <= 10) return "6-10";
        if (golems <= 25) return "11-25";
        if (golems <= 50) return "26-50";
        if (golems <= 100) return "51-100";
        if (golems <= 200) return "101-200";
        return "over 200";
    }

    /** Each optional feature that is on, counted once (bStats leaves out the ones that are off). */
    static Map<String, Integer> features(CopperGolemClerk plugin) {
        Map<String, Integer> on = new LinkedHashMap<>();
        on.put("Furnace feeding", plugin.furnaceFeeding() ? 1 : 0);
        on.put("Reach above vanilla", plugin.deliverReach() > Reach.VANILLA || plugin.takeReach() > Reach.VANILLA ? 1 : 0);
        on.put("Greetings", plugin.greetOtherGolems() ? 1 : 0);
        on.put("Cushions", plugin.sitOnCushions() ? 1 : 0);
        on.put("Avoid cauldrons", plugin.avoidCauldrons() ? 1 : 0);
        return on;
    }
}
