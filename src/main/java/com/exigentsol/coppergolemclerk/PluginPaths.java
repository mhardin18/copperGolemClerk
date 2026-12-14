package com.exigentsol.coppergolemclerk;

import com.destroystokyo.paper.entity.Pathfinder;
import java.util.Locale;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;

/**
 * The paths this plugin sends golems along (fetching, greeting, furnace and reach jobs, walking
 * home), as opposed to vanilla's AI. Paper's EntityPathfindEvent comes from both; while one of
 * these calls runs, mine() is true, so a listener can tell them apart (GolemCauldrons keeps an
 * idle golem's own wandering away from a cauldron, but never the plugin's jobs). Main thread only.
 *
 * Every plugin walk and teleport of a golem goes through here, so with trace-golems on each one
 * is logged with where the golem was, where it was sent and which code sent it.
 */
final class PluginPaths {

    private static int depth;

    /** Where trace lines go while trace-golems is on; null when it's off. */
    static volatile Consumer<String> trace;

    /** Told of every walk and teleport (it logs only with debug on); null while the plugin is off. */
    static volatile LidWatch lidWatch;

    private PluginPaths() {
    }

    /** True while the plugin itself is asking for a path. */
    static boolean mine() {
        return depth > 0;
    }

    /** Run a path call as the plugin's own. */
    static <T> T mine(java.util.function.Supplier<T> call) {
        depth++;
        try {
            return call.get();
        } finally {
            depth--;
        }
    }

    /** Walk somewhere. A golem sitting on a cushion stands up first (it can't walk seated). */
    static boolean moveTo(Mob mob, Location to) {
        trace(mob, "walk to " + at(to));
        leaving(mob, "to walk", to);
        Seats.standUp(mob);
        return mine(() -> mob.getPathfinder().moveTo(to, 1.0));
    }

    static boolean moveTo(Mob mob, Pathfinder.PathResult path) {
        trace(mob, "walk to " + (path == null || path.getFinalPoint() == null ? "nowhere" : at(path.getFinalPoint())));
        leaving(mob, "to walk", path == null ? null : path.getFinalPoint());
        Seats.standUp(mob);
        return mine(() -> mob.getPathfinder().moveTo(path, 1.0));
    }

    static Pathfinder.PathResult findPath(Mob mob, Location to) {
        return mine(() -> mob.getPathfinder().findPath(to));
    }

    static Pathfinder.PathResult findPath(Mob mob, LivingEntity target) {
        return mine(() -> mob.getPathfinder().findPath(target));
    }

    /** Teleport a golem (logged with trace-golems, like walks). */
    static boolean teleport(Entity golem, Location to) {
        trace(golem, "teleport to " + at(to));
        if (golem instanceof Mob mob) {
            leaving(mob, "by teleport", to);
        }
        return golem.teleport(to);
    }

    /** Tell the lid watch (debug) a mob is being sent off: how ("to walk", "by teleport") and where (or null). */
    private static void leaving(Mob mob, String how, Location to) {
        LidWatch watch = lidWatch;
        if (watch != null) {
            watch.sentAway(mob, how, to);
        }
    }

    private static void trace(Entity golem, String what) {
        Consumer<String> out = trace;
        if (out == null) {
            return;
        }
        out.accept("trace golem " + golem.getUniqueId().toString().substring(0, 8) + " at " + at(golem.getLocation())
                + ": plugin " + what + " (" + caller() + ")");
    }

    /** The first frame outside this class (and LidWatch, which asks from in here): the code that sent the golem. */
    static String caller() {
        return StackWalker.getInstance().walk(frames -> frames
                .filter(f -> !f.getClassName().equals(PluginPaths.class.getName())
                        && !f.getClassName().equals(LidWatch.class.getName()))
                .map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "."
                        + f.getMethodName() + ":" + f.getLineNumber())
                .findFirst().orElse("?"));
    }

    /** x, y, z with y to 2 decimals (64.06 is on a carpet, 64.00 inside it). */
    static String at(Location l) {
        return String.format(Locale.ROOT, "%.1f,%.2f,%.1f", l.getX(), l.getY(), l.getZ());
    }
}
