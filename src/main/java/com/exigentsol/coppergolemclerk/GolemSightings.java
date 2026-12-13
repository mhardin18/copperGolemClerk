package com.exigentsol.coppergolemclerk;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.CopperGolem;

/**
 * For the bStats golems chart: the golems the plugin looked after in the last 24 hours.
 *
 * Golems only exist while their chunks are loaded, and on most servers nobody is near them
 * most of the time, so counting the loaded ones when bStats asks (every 30 minutes) sent 0
 * for nearly every server. Instead the loaded golems are looked at every few minutes and
 * each one's last sighting is kept for a day, in golem-sightings.yml so a restart doesn't
 * reset it. Only the count leaves the server, as a range (UsageStats.golemRange).
 */
final class GolemSightings {
    static final long KEEP_MILLIS = 24L * 60 * 60 * 1000;
    static final String FILE = "golem-sightings.yml";

    private final CopperGolemClerk plugin;
    private final File file;
    private final Map<UUID, Long> lastSeen = new HashMap<>();
    private boolean dirty;

    GolemSightings(CopperGolemClerk plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), FILE);
        load(System.currentTimeMillis());
    }

    /** Note every loaded golem the plugin looks after (not vanilla-mode ones, not in disabled worlds). */
    void sample(long now) {
        for (World world : plugin.getServer().getWorlds()) {
            for (CopperGolem golem : world.getEntitiesByClass(CopperGolem.class)) {
                if (plugin.manages(golem)) {
                    lastSeen.put(golem.getUniqueId(), now);
                    dirty = true;
                }
            }
        }
    }

    /** Golems seen in the last 24 hours. */
    int count(long now) {
        if (lastSeen.values().removeIf(t -> now - t > KEEP_MILLIS)) {
            dirty = true;
        }
        return lastSeen.size();
    }

    private void load(long now) {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = DataFiles.load(file, plugin.getLogger()); // an unreadable file is copied aside first
        for (String key : yaml.getKeys(false)) {
            try {
                long t = yaml.getLong(key);
                if (now - t <= KEEP_MILLIS) {
                    lastSeen.put(UUID.fromString(key), t);
                }
            } catch (IllegalArgumentException e) {
                // not a golem id: skip
            }
        }
    }

    /** Write golem-sightings.yml if anything changed, without the sightings older than a day at `now`. */
    void save(long now) {
        if (!dirty) {
            return;
        }
        count(now); // drop the old ones first
        YamlConfiguration yaml = new YamlConfiguration();
        lastSeen.forEach((id, t) -> yaml.set(id.toString(), t));
        try {
            DataFiles.writeAtomically(file, yaml.saveToString()); // never left cut short
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().warning("Couldn't save " + FILE + ": " + e.getMessage());
        }
    }
}
