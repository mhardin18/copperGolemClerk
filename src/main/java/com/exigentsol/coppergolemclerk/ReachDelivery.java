package com.exigentsol.coppergolemclerk;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.Lidded;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * deliver-reach: deliveries to chests above vanilla's reach (rows 3 and up).
 *
 * Vanilla golems can't open those, so when the chest a golem should use is one of them,
 * the plugin walks it to the spot below (Paper's pathfinder, re-issued each second) and,
 * once it's within reach, opens the lid, puts the item in and closes the lid, as a vanilla
 * delivery would. A walk is given up when the golem stops getting closer (WalkClock).
 *
 * While the walk lasts, the golem's search clock (HomeFinder's steps: matching chests, then
 * [Overflow]) is held, so a slow walk to the item's own chest can't run its time for matching
 * chests out and send the item to [Overflow]. A walk given up is tried again (MAX_TRIES walks in
 * all, a few seconds apart, the clock still held); after the last, the chest is skipped for a
 * minute and the clock runs on as before, so a chest that can't be reached at all still ends in
 * [Overflow] in time, never an item held for good.
 *
 * Another golem standing on the spot (just delivered, say) isn't a stall: the golem heads for
 * another free spot at the chest, or waits (BUSY_WAIT_MILLIS at most) for golems-give-way or
 * the other golem to clear it.
 *
 * search-distance: chests past vanilla's 32 blocks are handled the same way, at any row
 * golems reach (vanilla never offers them as targets).
 */
final class ReachDelivery {

    /**
     * chest: a chest above vanilla's reach (vs a barrel or shulker box, which vanilla never uses).
     * far: past vanilla's search distance. clock: when the walk is given up.
     */
    private record Job(UUID world, Set<HomeFinder.Pos> halves, Material type, Location target, long startedMillis,
                       boolean chest, boolean far, WalkClock clock) {
    }

    private static final long SKIP_AFTER_GIVING_UP_MILLIS = 60_000;
    /** Walks to one chest before it's skipped for SKIP_AFTER_GIVING_UP_MILLIS. */
    static final int MAX_TRIES = 3;
    /** The pause between one given-up walk and the next try. */
    static final long RETRY_AFTER_MILLIS = 5_000;
    /** How long after a given-up walk the search clock stays held waiting for the next try. */
    static final long HOLD_BETWEEN_TRIES_MILLIS = 15_000;
    /** The longest one walk waits for another golem to clear its spot. */
    static final long BUSY_WAIT_MILLIS = 30_000;
    /** The clock, a seam: tests move it on. */
    static java.util.function.LongSupplier clock = System::currentTimeMillis;

    /** Walks given up in a row on one chest: the chest, how many, and until when the search clock stays held. */
    private record Tries(Set<HomeFinder.Pos> halves, int given, long holdUntil) {
    }
    static final long LID_OPEN_TICKS = 40;

    private final CopperGolemClerk plugin;
    private final ChestMatcher matcher;
    private final HomeFinder homes;
    private final ChestTidier tidier;
    private final Map<UUID, Job> jobs = new HashMap<>();
    /** Chests a golem couldn't reach, so it doesn't try again straight away: golem -> chest -> until. */
    private final Map<UUID, Map<HomeFinder.Pos, Long>> failed = new HashMap<>();
    private final Map<UUID, Tries> tries = new HashMap<>();
    /** When tick last ran (clock), or 0. */
    private long lastTick;
    /** Milliseconds each walk has spent waiting for another golem to clear its spot. */
    private final Map<UUID, Long> busyWaited = new HashMap<>();

    ReachDelivery(CopperGolemClerk plugin, ChestMatcher matcher, HomeFinder homes, ChestTidier tidier) {
        this.plugin = plugin;
        this.matcher = matcher;
        this.homes = homes;
        this.tidier = tidier;
    }

    boolean isDelivering(UUID golem) {
        return jobs.containsKey(golem);
    }

    /** True if this golem recently gave up on this chest. */
    boolean recentlyFailed(UUID golem, HomeFinder.Pos chest) {
        Long until = failed.getOrDefault(golem, Map.of()).get(chest);
        return until != null && until > clock.getAsLong();
    }

    /**
     * True while this golem's search clock should stand still: it's walking to a chest above
     * vanilla's reach (or past its range), or a walk there was just given up and it will try again.
     */
    boolean holdsSearch(UUID golem) {
        if (jobs.containsKey(golem)) {
            return true;
        }
        Tries t = tries.get(golem);
        return t != null && t.given() < MAX_TRIES && clock.getAsLong() < t.holdUntil();
    }

    /** Send the golem to deliver its item to this high chest. False if there's no spot to stand. */
    boolean start(Entity golem, Set<HomeFinder.Pos> halves, Material type) {
        if (!(golem instanceof CopperGolem copper)) {
            return false;
        }
        // A spot the golem can walk to, not just the lowest one: it may be behind the wall.
        int maxRow = Math.max(Reach.VANILLA, plugin.deliverReach());
        Reach.Spot spot = Reach.walkableSpot(copper, halves, maxRow);
        if (spot == null) {
            return false;
        }
        if (occupant(copper, spot.target()) != null) {
            Reach.Spot free = freeSpot(copper, halves, maxRow);
            if (free != null) {
                spot = free;
            }
        }
        Tries t = tries.get(golem.getUniqueId());
        if (t != null && !t.halves().equals(halves)) {
            tries.remove(golem.getUniqueId()); // another chest: its own tries
        }
        busyWaited.remove(golem.getUniqueId());
        HomeFinder.Pos first = halves.iterator().next();
        Material container = golem.getWorld().getBlockAt(first.x(), first.y(), first.z()).getType();
        boolean far = HomeFinder.beyondVanilla(golem, halves);
        long now = clock.getAsLong();
        jobs.put(golem.getUniqueId(), new Job(golem.getWorld().getUID(), halves, type, spot.target(),
                now, HomeFinder.isVanillaTarget(container), far, new WalkClock(spot.target(), now)));
        PluginPaths.moveTo(copper, spot.target());
        if (plugin.debug()) {
            HomeFinder.Pos p = halves.iterator().next();
            Material what = golem.getWorld().getBlockAt(p.x(), p.y(), p.z()).getType();
            plugin.getLogger().info(String.format("%s carrying %s heads for the %s at %d,%d,%d (row %d, %s)",
                    golem.getType(), type, what.getKey().getKey().replace('_', ' '), p.x(), p.y(), p.z(), spot.row(),
                    far ? "past vanilla's range" : HomeFinder.isVanillaTarget(what) ? "above vanilla's reach"
                            : "vanilla golems don't use these"));
        }
        return true;
    }

    /** Runs every 10 ticks. */
    void tick() {
        long now = clock.getAsLong();
        skipLongerWhilePaused(now);
        failed.values().forEach(m -> m.values().removeIf(t -> t <= now));
        failed.values().removeIf(Map::isEmpty);
        // A try that never started again in time (the golem took up something else): forgotten.
        tries.entrySet().removeIf(e -> e.getValue().holdUntil() <= now && !jobs.containsKey(e.getKey()));
        busyWaited.keySet().retainAll(jobs.keySet());
        if (tries.size() > 256) {
            tries.keySet().removeIf(g -> plugin.getServer().getEntity(g) == null);
        }
        for (var it = jobs.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Job job = entry.getValue();
            Entity entity = plugin.getServer().getEntity(entry.getKey());
            if (!(entity instanceof CopperGolem golem) || !golem.isValid()
                    || !golem.getWorld().getUID().equals(job.world())) {
                it.remove();
                continue;
            }
            if (!plugin.manages(golem)) {
                // Over max-golems-per-claim, or its world turned off, mid-walk: nothing else stops the
                // walk (a mode switch does), and vanilla can't open the chest it's heading for.
                golem.getPathfinder().stopPathfinding();
                it.remove();
                continue;
            }
            if (golem.isLeashed() || golem.isInsideVehicle()) {
                // A player took it on a lead or put it in a boat or cart: let it go, as every other
                // job does. Walked on, it pulled against the lead until the walk stalled. Not a failed
                // walk: once it's free, its next check sends it again.
                golem.getPathfinder().stopPathfinding();
                it.remove();
                continue;
            }
            if (!HomeFinder.allLoaded(golem.getWorld(), job.halves())) {
                // The chest's chunk unloaded (players moved away): reading it would load it again.
                golem.getPathfinder().stopPathfinding();
                it.remove();
                continue;
            }
            ItemStack held = golem.getEquipment().getItemInMainHand();
            HomeFinder.Pos at = job.halves().iterator().next();
            Material container = golem.getWorld().getBlockAt(at.x(), at.y(), at.z()).getType();
            if (held.isEmpty() || held.getType() != job.type() || !HomeFinder.isDestination(container)
                    || (job.chest() && !job.far() && plugin.deliverReach() <= Reach.VANILLA)) {
                // Delivered or dropped some other way, or a reload lowered deliver-reach or dropped this
                // kind of container from destination-containers (or it was broken).
                golem.getPathfinder().stopPathfinding();
                it.remove();
                continue;
            }
            // Reach.arrived, not Reach.within: past row 2 the golem must stand on one of the chest's
            // spots, with open space up to it. Plain distance let it deliver through a floor or a
            // wall corner, e.g. from under a chest on a mezzanine.
            if (Reach.arrived(golem.getLocation(), golem.getWorld(), job.halves(),
                    Math.max(Reach.VANILLA, plugin.deliverReach()))) {
                deliver(golem, job);
                tries.remove(golem.getUniqueId());
                golem.getPathfinder().stopPathfinding();
                it.remove();
                continue;
            }
            CopperGolem onSpot = occupant(golem, job.target());
            if (onSpot != null) {
                Reach.Spot free = freeSpot(golem, job.halves(), Math.max(Reach.VANILLA, plugin.deliverReach()));
                if (free != null && !free.target().equals(job.target())) {
                    // Another spot at the same chest is free: head there, on a fresh clock.
                    Job moved = new Job(job.world(), job.halves(), job.type(), free.target(), job.startedMillis(),
                            job.chest(), job.far(), new WalkClock(free.target(), now));
                    entry.setValue(moved);
                    PluginPaths.moveTo(golem, moved.target());
                    continue;
                }
                long waited = busyWaited.merge(golem.getUniqueId(), 500L, Long::sum);
                if (waited <= BUSY_WAIT_MILLIS) {
                    job.clock().hold(now); // waiting its turn isn't stalling
                    PluginPaths.moveTo(golem, job.target());
                    continue;
                }
            }
            if (job.clock().expired(golem, now)) {
                golem.getPathfinder().stopPathfinding();
                it.remove();
                gaveUp(golem, job, onSpot, now);
                continue;
            }
            PluginPaths.moveTo(golem, job.target()); // vanilla AI may have redirected it
        }
    }

    /**
     * A chest skipped after MAX_TRIES is skipped for a minute of the golem running. One Paper has
     * paused (Awake) runs a few seconds a minute, too little for its search to get to another chest
     * before a minute on the wall clock was up: it went back to the same chest for good. The short
     * wait between tries (the golem has a note in `tries`) isn't stretched.
     */
    private void skipLongerWhilePaused(long now) {
        long passed = lastTick == 0 ? 0 : Math.max(0, now - lastTick);
        lastTick = now;
        if (passed == 0 || failed.isEmpty()) {
            return;
        }
        for (var e : failed.entrySet()) {
            if (!tries.containsKey(e.getKey()) && plugin.getServer().getEntity(e.getKey()) instanceof CopperGolem golem
                    && golem.isValid() && !Awake.is(golem)) {
                e.getValue().replaceAll((chest, until) -> until + passed);
            }
        }
    }

    /** A walk given up: try again soon, or after MAX_TRIES skip the chest for a minute and let the search run on. */
    private void gaveUp(CopperGolem golem, Job job, CopperGolem onSpot, long now) {
        UUID id = golem.getUniqueId();
        Tries before = tries.get(id);
        int given = (before != null && before.halves().equals(job.halves()) ? before.given() : 0) + 1;
        boolean last = given >= MAX_TRIES;
        long skip = last ? SKIP_AFTER_GIVING_UP_MILLIS : RETRY_AFTER_MILLIS;
        for (HomeFinder.Pos p : job.halves()) {
            failed.computeIfAbsent(id, k -> new HashMap<>()).put(p, now + skip);
        }
        if (last) {
            tries.remove(id);
        } else {
            tries.put(id, new Tries(job.halves(), given, now + HOLD_BETWEEN_TRIES_MILLIS));
        }
        if (plugin.debug()) {
            Location at = golem.getLocation();
            Location to = job.target();
            plugin.getLogger().info(String.format("%s couldn't get within reach of a %s chest (%s), try %d of %d; stopped at %.1f,%.1f,%.1f,"
                            + " %.1f blocks from its spot %d,%d,%d%s; %s",
                    golem.getType(), job.far() ? "far" : "high", job.clock().reason(now), given, MAX_TRIES,
                    at.getX(), at.getY(), at.getZ(), at.distance(to), to.getBlockX(), to.getBlockY(), to.getBlockZ(),
                    onSpot == null ? "" : ", another golem on it at " + String.format("%.1f,%.1f,%.1f",
                            onSpot.getX(), onSpot.getY(), onSpot.getZ()),
                    last ? "trying others" : "trying again in " + RETRY_AFTER_MILLIS / 1000 + "s"));
        }
    }

    /** Within this of a spot's middle (sideways, same block height) a golem is standing on it. */
    private static final double ON_SPOT = 0.75;

    /** Another copper golem standing on this spot, or null. */
    static CopperGolem occupant(CopperGolem golem, Location spot) {
        if (spot.getWorld() == null || !spot.getWorld().equals(golem.getWorld())) {
            return null;
        }
        for (Entity e : spot.getWorld().getNearbyEntities(spot, ON_SPOT, 0.5, ON_SPOT)) {
            if (e instanceof CopperGolem other && !other.equals(golem) && other.isValid()
                    && other.getLocation().getBlockY() == spot.getBlockY()) {
                double dx = other.getX() - spot.getX();
                double dz = other.getZ() - spot.getZ();
                if (dx * dx + dz * dz <= ON_SPOT * ON_SPOT) {
                    return other;
                }
            }
        }
        return null;
    }

    /** The nearest spot at the chest (up to maxRow) with no other golem on it, or null. */
    private static Reach.Spot freeSpot(CopperGolem golem, Set<HomeFinder.Pos> halves, int maxRow) {
        Location at = golem.getLocation();
        Reach.Spot best = null;
        for (Reach.Spot s : Reach.spotsFor(golem.getWorld(), halves)) {
            if (s.row() <= maxRow && occupant(golem, s.target()) == null
                    && (best == null || s.target().distanceSquared(at) < best.target().distanceSquared(at))) {
                best = s;
            }
        }
        return best;
    }

    private void deliver(CopperGolem golem, Job job) {
        World world = golem.getWorld();
        HomeFinder.Pos p = job.halves().iterator().next();
        Block block = world.getBlockAt(p.x(), p.y(), p.z());
        if (!(block.getState(false) instanceof Container container)) {
            return;
        }
        Inventory inventory = container.getInventory();
        EntityEquipment equipment = golem.getEquipment();
        ItemStack held = equipment.getItemInMainHand();
        ChestMatcher.Kind kind = matcher.classify(held, inventory).kind();
        if (kind == ChestMatcher.Kind.NO_GOLEMS || kind == ChestMatcher.Kind.LABEL_OTHER
                || kind == ChestMatcher.Kind.NONE || kind == ChestMatcher.Kind.HOPPER_FED || !ChestMatcher.hasRoom(held, inventory)
                || HomeFinder.refuses(block.getType(), held.getType())) {
            return; // changed while the golem walked over; its search goes on
        }
        flashLid(plugin, block);
        plugin.gestures().put(golem, block);
        int before = held.getAmount();
        Map<Integer, ItemStack> leftover = inventory.addItem(held.clone());
        ItemStack rest = leftover.isEmpty() ? ItemStack.empty() : leftover.values().iterator().next();
        equipment.setItemInMainHand(rest);
        world.playSound(block.getLocation().clone().add(0.5, 0.5, 0.5), Sound.ENTITY_ITEM_PICKUP, 0.6f, 0.8f);
        homes.accepted(golem.getUniqueId());
        if (rest.getAmount() < before) {
            homes.alertIfFar(golem, held, block, job.halves(), kind);
        }
        if (rest.isEmpty()) {
            homes.forget(golem);
        }
        tidier.delivered(inventory);
        if (plugin.stats() != null) {
            plugin.stats().delivered(golem, block.getLocation(), held.getType(), before - rest.getAmount(), false);
        }
        if (plugin.debug()) {
            plugin.getLogger().info(String.format("%s put %d %s into %s at %d,%d,%d (%s)",
                    golem.getType(), before - rest.getAmount(), held.getType(), block.getType(), p.x(), p.y(), p.z(),
                    job.far() ? "past vanilla's range" : "above vanilla's reach"));
        }
    }

    /**
     * Open a chest's, barrel's or shulker box's lid for a moment, as vanilla golems do when they
     * use one, so players can see a golem took or put something. Nothing for other blocks, or
     * if the lid is already open (another golem is at it).
     */
    static void flashLid(org.bukkit.plugin.Plugin plugin, Block block) {
        if (!(block.getState(false) instanceof Lidded lid) || lid.isOpen()) {
            return;
        }
        lid.open();
        Location key = block.getLocation();
        flashing.add(key);
        LidWatch watch = plugin instanceof CopperGolemClerk cgc ? cgc.lidWatch() : null;
        if (watch != null) {
            watch.flashOpened(block);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            flashing.remove(key);
            if (watch != null) {
                watch.flashClosed(block);
            }
            close(block);
        }, LID_OPEN_TICKS);
    }

    /** Lids flashLid has open now, waiting for their close. */
    private static final Set<Location> flashing = new java.util.HashSet<>();

    /**
     * Close every lid flashLid still has open. The plugin is stopping, so the scheduled closes
     * won't run: without this, a lid raised just before a stop or /reload stayed open for good.
     */
    static void closeFlashedLids() {
        for (Location at : flashing) {
            if (at.getWorld() != null) {
                close(at.getBlock());
            }
        }
        flashing.clear();
    }

    /** How many flashed lids are waiting for their close (tests). */
    static int flashingLids() {
        return flashing.size();
    }

    private static void close(Block block) {
        // An unloaded chunk drops the open lid anyway; don't load it again just to close it
        if (block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                && block.getState(false) instanceof Lidded l) {
            l.close();
        }
    }
}
