package com.exigentsol.coppergolemclerk;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.logging.Logger;
import org.bukkit.entity.Entity;

/**
 * Whether Paper is running a golem or has it paused. With no player within its activation range
 * (entity-activation-range in spigot.yml, 32 blocks for golems), a mob that isn't moving is paused:
 * it runs for 5 seconds about once a minute, and in between it doesn't walk, even if it has just been
 * given a path. Once it moves it stays awake, so a walk under way isn't cut short.
 *
 * The plugin's timers mustn't run while a golem is paused. A golem sent to an [Overflow] chest was
 * given up on after 10 paused seconds and sent again a minute later, each time between two of its
 * waking spells, so it never went at all.
 *
 * Paper has no API for this, so its own note is read by reflection: Entity.activatedTick, the last
 * tick up to which the entity runs.
 */
final class Awake {

    /** The note is written during a tick and read at the start of a later one: this many ticks old still counts. */
    static final long SLACK_TICKS = 2;
    /** Paper always runs an entity younger than this. */
    static final int YOUNG_TICKS = 200;

    private static Method getHandle;
    private static Field activatedTick;
    private static Field alwaysActive;
    private static Field currentTick;
    private static boolean failed;

    /** Where the one warning goes if the server's note can't be read. */
    static volatile Logger logger;

    private Awake() {
    }

    /**
     * True if the golem is running, false if it's paused (or its chunk isn't ticking). Where
     * Paper's note can't be read, true for any golem in a ticking chunk.
     */
    static boolean is(Entity golem) {
        Boolean known = known(golem);
        return known != null ? known : golem.isTicking();
    }

    /** The same, or null where Paper's note can't be read. */
    static Boolean known(Entity golem) {
        if (!golem.isTicking()) {
            return false;
        }
        if (failed) {
            return null;
        }
        try {
            if (getHandle == null || !getHandle.getDeclaringClass().isInstance(golem)) {
                getHandle = golem.getClass().getMethod("getHandle");
            }
            Object handle = getHandle.invoke(golem);
            if (activatedTick == null) {
                Class<?> entity = Class.forName("net.minecraft.world.entity.Entity", false, handle.getClass().getClassLoader());
                Class<?> server = Class.forName("net.minecraft.server.MinecraftServer", false, handle.getClass().getClassLoader());
                alwaysActive = entity.getField("defaultActivationState");
                currentTick = server.getField("currentTick");
                activatedTick = entity.getField("activatedTick");
            }
            return awake(activatedTick.getLong(handle), currentTick.getInt(null), alwaysActive.getBoolean(handle),
                    golem.getTicksLived());
        } catch (NoSuchMethodException e) {
            return null; // not the server's own entity (a test's stand-in)
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            if (logger != null) {
                logger.warning("Can't read whether a copper golem is paused on this server version (" + e
                        + "); golems far from players may give up on walks while they are paused.");
            }
            return null;
        }
    }

    static boolean awake(long activatedTick, int currentTick, boolean alwaysActive, int age) {
        return alwaysActive || age < YOUNG_TICKS || activatedTick >= currentTick - SLACK_TICKS;
    }
}
