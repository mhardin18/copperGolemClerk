package com.exigentsol.coppergolemclerk;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.bukkit.World;
import org.bukkit.entity.CopperGolem;

/**
 * Chest lids held up by a golem that is done with the chest.
 *
 * When a copper golem starts using a chest, vanilla opens the lid and notes the chest on the
 * golem. About 60 ticks later, when the golem is done, it closes the lid and clears the note.
 * While the note is set and the golem is within 3 blocks, the golem counts as holding the chest
 * open: vanilla rechecks every few ticks and raises the lid again when the golem comes back in
 * range. If the golem's use of the chest is cut short, the note is never cleared, so the lid
 * stays up while the golem stands near it, and comes up whenever it wanders back, until the
 * golem next sets off for a chest.
 *
 * Every second this reads each managed golem's note (by reflection: Paper has no API for it).
 * A note on the same chest for STALE_TICKS, longer than any use, is cleared, and vanilla's next
 * recheck lowers the lid. Clearing it during a real use would only lower the lid early: the
 * items move either way.
 */
final class StaleChestOpens {

    /** How often notes are read (1 s). */
    static final int SWEEP_TICKS = 20;
    /** A note this old is stale: 5 s; a use takes 60 ticks (3 s). */
    static final int STALE_TICKS = 100;

    /** The golem's note: read it, and clear it. Reflection on the server's own class by default. */
    interface Notes {
        Object read(CopperGolem golem) throws ReflectiveOperationException;

        void clear(CopperGolem golem) throws ReflectiveOperationException;
    }

    private record Seen(Object chest, int since) {
    }

    private final CopperGolemClerk plugin;
    private final Notes notes;
    private final Map<UUID, Seen> seen = new HashMap<>();
    private boolean failed;

    StaleChestOpens(CopperGolemClerk plugin) {
        this(plugin, new ReflectedNotes());
    }

    StaleChestOpens(CopperGolemClerk plugin, Notes notes) {
        this.plugin = plugin;
        this.notes = notes;
    }

    void sweep() {
        if (failed) {
            return;
        }
        int now = plugin.getServer().getCurrentTick();
        Set<UUID> noted = new HashSet<>();
        for (World world : plugin.getServer().getWorlds()) {
            for (CopperGolem golem : world.getEntitiesByClass(CopperGolem.class)) {
                if (!plugin.manages(golem)) {
                    continue;
                }
                try {
                    check(golem, now, noted);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    failed = true;
                    seen.clear();
                    plugin.getLogger().warning("Can't read which chest a copper golem has open on this server version ("
                            + e + "); a lid a golem leaves up stays up until it next sets off, as in vanilla.");
                    return;
                }
            }
        }
        seen.keySet().retainAll(noted);
    }

    private void check(CopperGolem golem, int now, Set<UUID> noted) throws ReflectiveOperationException {
        Object chest = notes.read(golem);
        if (chest == null) {
            return;
        }
        UUID id = golem.getUniqueId();
        noted.add(id);
        Seen had = seen.get(id);
        if (had == null || !Objects.equals(had.chest(), chest)) {
            seen.put(id, new Seen(chest, now));
            return;
        }
        if (now - had.since() < STALE_TICKS) {
            return;
        }
        notes.clear(golem);
        seen.remove(id);
        noted.remove(id);
        if (plugin.debug()) {
            LidWatch watch = plugin.lidWatch();
            plugin.getLogger().info(String.format("%s still had the chest at %s open after %d s; cleared it so its lid closes"
                    + "%s", golem.getType(), chest.toString().replaceAll("[^0-9,-]", ""), (now - had.since()) / 20,
                    watch == null ? "" : " (" + watch.state(golem) + ")"));
        }
    }

    /** CopperGolem.openedChestPos and clearOpenedChestPos() on the server's own entity (Mojang names). */
    static final class ReflectedNotes implements Notes {
        private Field field;
        private Method clear;

        @Override
        public Object read(CopperGolem golem) throws ReflectiveOperationException {
            Object handle = handle(golem);
            if (handle == null) {
                return null; // not the server's own entity (a test's stand-in)
            }
            if (field == null) {
                Field f = find(handle.getClass(), "openedChestPos");
                f.setAccessible(true);
                field = f;
            }
            return field.get(handle);
        }

        @Override
        public void clear(CopperGolem golem) throws ReflectiveOperationException {
            Object handle = handle(golem);
            if (handle == null) {
                return;
            }
            if (clear == null) {
                clear = handle.getClass().getMethod("clearOpenedChestPos");
            }
            clear.invoke(handle);
        }

        private static Object handle(CopperGolem golem) throws ReflectiveOperationException {
            Method get;
            try {
                get = golem.getClass().getMethod("getHandle");
            } catch (NoSuchMethodException e) {
                return null;
            }
            return get.invoke(golem);
        }

        private static Field find(Class<?> type, String name) throws NoSuchFieldException {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                try {
                    return c.getDeclaredField(name);
                } catch (NoSuchFieldException e) {
                    // the field is declared on a superclass
                }
            }
            throw new NoSuchFieldException(type.getName() + "." + name);
        }
    }
}
