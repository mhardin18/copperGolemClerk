package com.exigentsol.coppergolemclerk;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.CopperGolem;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * The copper golems loaded right now, shared by every timer that goes over them.
 *
 * World.getEntitiesByClass walks every entity in the world (mobs, items, item frames...) to find
 * the golems. The plugin's timers asked about 14 times a second per world, golems or not. Now
 * golems are noted as they are added to a world and dropped as they leave it. The whole list is
 * read again every RESYNC_TICKS, so a golem whose event was missed isn't left out for long.
 */
final class LoadedGolems implements Listener {

    /** How often the list is read from the worlds again. */
    static final int RESYNC_TICKS = 20 * 30;

    /** False until the plugin has filled the list, and in most unit tests: then the world is asked each time. */
    private static boolean tracking;
    private static final Map<UUID, CopperGolem> golems = new LinkedHashMap<>();

    /** The loaded copper golems in this world: a new list, so golems may come and go while it's used. */
    static Collection<CopperGolem> in(World world) {
        if (!tracking) {
            return world.getEntitiesByClass(CopperGolem.class);
        }
        List<CopperGolem> found = new ArrayList<>();
        for (CopperGolem golem : golems.values()) {
            if (golem.isValid() && world.equals(golem.getWorld())) {
                found.add(golem);
            }
        }
        return found;
    }

    /** Read every loaded golem from the worlds, and keep the list from now on. */
    static void resync(Server server) {
        golems.clear();
        for (World world : server.getWorlds()) {
            for (CopperGolem golem : world.getEntitiesByClass(CopperGolem.class)) {
                golems.put(golem.getUniqueId(), golem);
            }
        }
        tracking = true;
    }

    /** Runs every RESYNC_TICKS: the list again from scratch, in case an event was missed. */
    static void refresh(Server server) {
        if (tracking) {
            resync(server);
        }
    }

    /** Forget everything and ask the worlds each time again (plugin disable, unit tests). */
    static void clear() {
        golems.clear();
        tracking = false;
    }

    // LOWEST: before the plugin's other listeners for these events.

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAdd(EntityAddToWorldEvent event) {
        if (tracking && event.getEntity() instanceof CopperGolem golem) {
            golems.put(golem.getUniqueId(), golem);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        // Still valid: it changed worlds and is already in the new one. in() leaves invalid ones out anyway.
        if (event.getEntity() instanceof CopperGolem golem && !golem.isValid()) {
            golems.remove(golem.getUniqueId());
        }
    }
}
