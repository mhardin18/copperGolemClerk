package com.exigentsol.coppergolemclerk;

import java.util.LinkedHashMap;
import java.util.Map;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedPie;
import org.bstats.charts.SimplePie;

/**
 * Anonymous usage statistics on bStats (https://bstats.org/plugin/bukkit/CopperGolemClerk/35857).
 * Besides bStats' own server data, two charts: how many golems the plugin looked after in the
 * last 24 hours (GolemSightings), and which optional features are switched on. bStats asks for the data every 30 minutes on the main thread
 * and sends it from its own thread. Server owners turn it off in plugins/bStats/config.yml.
 */
final class UsageStats {
    static final int PLUGIN_ID = 35857;
    /** Set by the unit tests, so a test JVM never sends anything. */
    static final String OFF_PROPERTY = "coppergolemclerk.noUsageStats";

    private UsageStats() {}

    /** False when bStats is turned off for this JVM (unit tests). */
    static boolean allowed() {
        return !Boolean.getBoolean(OFF_PROPERTY);
    }

    /**
     * False if the server owner turned bStats off (enabled: false in plugins/bStats/config.yml):
     * then nothing is collected, and no golem-sightings.yml is written. A missing file means on,
     * as bStats writes it with enabled: true on first start.
     */
    static boolean enabledInBStatsConfig(java.io.File pluginsFolder) {
        java.io.File file = new java.io.File(pluginsFolder, "bStats/config.yml");
        return !file.isFile()
                || org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file).getBoolean("enabled", true);
    }

    /** Starts bStats, or returns null when it is turned off for this JVM. */
    static Metrics start(CopperGolemClerk plugin, GolemSightings sightings) {
        if (!allowed()) {
            return null;
        }
        Metrics metrics = new Metrics(plugin, PLUGIN_ID);
        metrics.addCustomChart(new SimplePie("golems", () -> golems(sightings, System.currentTimeMillis())));
        metrics.addCustomChart(new AdvancedPie("features", () -> features(plugin)));
        return metrics;
    }

    /** The golems chart's value: golems seen in the last 24 hours (the loaded ones now included), as a range. */
    static String golems(GolemSightings sightings, long now) {
        sightings.sample(now);
        String range = golemRange(sightings.count(now));
        sightings.save(now);
        return range;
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
