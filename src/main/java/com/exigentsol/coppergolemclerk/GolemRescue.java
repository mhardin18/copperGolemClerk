package com.exigentsol.coppergolemclerk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.CopperGolem;
import org.bukkit.persistence.PersistentDataType;

/**
 * rescue-lost-golems: golems that end up away from their work walk back, and if
 * they can't, their owner is told (or, with lost-golem-teleport-home, they're teleported).
 *
 * A golem's home is the last place it got work from (kept on the golem): the copper chest it
 * took items from, the [Overflow] chest it fetched from, the [Furnace Supply] or [Fuel]
 * container it took from, or the furnace it took finished items out of. If that place stops
 * being one (broken, sign removed), or its world is gone, the home is forgotten until the golem
 * works somewhere else.
 * Every five seconds each golem is checked:
 * - lost: no work place (copper chest, furnace, [Overflow], [Fuel] or [Furnace Supply]
 *   container) within its range, and its home more than 40 blocks away (or 8 up or down, the
 *   most a golem sees), for 10 seconds. One carrying something gets two minutes if it's no more
 *   than 12 up or down: it may be delivering to a chest up there. It walks home (Paper's
 *   pathfinder, re-aimed every second) until a work place is in range again and, unless it's
 *   carrying something, it's within 4 blocks of its home's height. If it gets no closer for 20
 *   seconds, it gives up.
 * - stuck: a copper chest is in range, but the golem has stood in one spot for two minutes
 *   more than 4 blocks from its home and there's no path there, nor to the nearest copper
 *   chest (fell into a pit, walled in).
 * A golem that gives up (or is stuck) is reported with an alert (once per alert cooldown), or
 * teleported home if allowed and there's an open spot there, and checked again five minutes
 * later. A golem moved to a new place with its own copper chest just adopts that chest as its
 * home. A golem with no home takes the nearest work place
 * in its range (in the claim it stands in, or unclaimed if it is) as home; with none in range
 * it walks to the nearest such one within 64 blocks (12 up or down), and with none that close
 * it's left alone. Golems on a lead or riding are left alone.
 */
final class GolemRescue {

    private static final long CHECK_MILLIS = 5_000;
    private static final long LOST_FOR_MILLIS = 10_000;
    /** The same for a golem with an item in hand that's a floor away at most: time to deliver it. */
    private static final long LOST_CARRYING_MILLIS = 2 * 60_000;
    private static final long NO_PROGRESS_MILLIS = 20_000;
    private static final long MAX_WALK_MILLIS = 5 * 60_000;
    private static final long STUCK_MILLIS = 2 * 60_000;
    private static final long RETRY_MILLIS = 5 * 60_000;
    private static final int FAR_SIDEWAYS = 40;
    /** How far a golem with no home looks for a place to work from. */
    private static final int SEEK_SIDEWAYS = 64;
    private static final int SEEK_UP_DOWN = 12;
    /**
     * Golems see 8 blocks up and down (HomeFinder). Any higher limit here leaves floors where a golem
     * neither sees its copper chest nor counts as lost, and wandering golems collect there.
     */
    private static final int FAR_UP_DOWN = 8;
    /** A chest a golem sees from beside its home can be this far up or down from there, or a bit more. */
    private static final int DELIVERY_UP_DOWN = 12;
    /** A golem from another floor is walked on until it's this close to its home's height. */
    private static final int SETTLED_UP_DOWN = 4;

    /** A golem's home: the last place it got work from. */
    record Home(String world, int x, int y, int z) {
        Location location(World w) {
            return new Location(w, x + 0.5, y, z + 0.5);
        }
    }

    private record Walk(Home home, long started, double best, long bestAt) {
    }

    private record Anchor(Location at, long since) {
    }

    private final CopperGolemClerk plugin;
    private final NamespacedKey homeKey;
    private final Map<UUID, Walk> walks = new HashMap<>();
    private final Map<UUID, Long> lostSince = new HashMap<>();
    private final Map<UUID, Long> retryAfter = new HashMap<>();
    private final Map<UUID, Anchor> anchors = new HashMap<>();
    /** What happened to golems that couldn't get home, for /cgc golems. */
    private final Map<UUID, String> trouble = new HashMap<>();
    private long nextCheck;

    GolemRescue(CopperGolemClerk plugin) {
        this.plugin = plugin;
        this.homeKey = new NamespacedKey(plugin, "home");
    }

    boolean isRescuing(UUID golem) {
        return walks.containsKey(golem);
    }

    // ---- homes

    /** The golem got work from this place (see isWorkPlace): that's its home. */
    void noteHome(org.bukkit.entity.Entity golem, Block chest) {
        if (!(golem instanceof CopperGolem) || chest == null || !isWorkPlace(chest)) {
            return;
        }
        String value = chest.getWorld().getName() + ";" + chest.getX() + ";" + chest.getY() + ";" + chest.getZ();
        var pdc = golem.getPersistentDataContainer();
        if (!value.equals(pdc.get(homeKey, PersistentDataType.STRING))) {
            pdc.set(homeKey, PersistentDataType.STRING, value);
        }
    }

    Home homeOf(org.bukkit.entity.Entity golem) {
        String value = golem.getPersistentDataContainer().get(homeKey, PersistentDataType.STRING);
        if (value == null) {
            return null;
        }
        try {
            String[] p = value.split(";");
            return new Home(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void clearHome(CopperGolem golem) {
        golem.getPersistentDataContainer().remove(homeKey);
    }

    /**
     * A place a golem gets work from: a copper chest, a furnace (or smoker, blast furnace), or a
     * container labelled [Overflow], [Fuel] or [Furnace Supply].
     */
    boolean isWorkPlace(Block block) {
        org.bukkit.Material type = block.getType();
        if (Returns.isCopperChest(type) || FurnaceFeeder.isFurnace(type)) {
            return true;
        }
        if (!HomeFinder.isDestination(type) || !(block.getState(false) instanceof org.bukkit.block.Container container)) {
            return false;
        }
        ChestLabels.Labels labels = ChestLabels.of(container.getInventory(), plugin.groups(), plugin.itemFrameLabels(),
                plugin.signLabels());
        return labels.overflow() || labels.fuel() || labels.supply();
    }

    /** True if any work place is in the golem's range. Copper chests and furnaces first (no signs to read). */
    private boolean workPlaceInRange(CopperGolem golem) {
        if (!HomeFinder.unsortedInRange(golem, t -> Returns.isCopperChest(t) || FurnaceFeeder.isFurnace(t)).isEmpty()) {
            return true;
        }
        for (BlockState state : HomeFinder.unsortedInRange(golem, HomeFinder::isDestination)) {
            if (isWorkPlace(state.getBlock())) {
                return true;
            }
        }
        return false;
    }

    /** "copper chest", "furnace", "[Overflow] chest" ...: what a home is, for messages. */
    private String kindOf(Home home) {
        World world = plugin.getServer().getWorld(home.world());
        if (world == null || !world.isChunkLoaded(home.x() >> 4, home.z() >> 4)) {
            return "copper chest";
        }
        Block block = world.getBlockAt(home.x(), home.y(), home.z());
        org.bukkit.Material type = block.getType();
        if (Returns.isCopperChest(type)) {
            return "copper chest";
        }
        if (FurnaceFeeder.isFurnace(type)) {
            return ChestReports.pretty(type).toLowerCase(java.util.Locale.ROOT);
        }
        if (block.getState(false) instanceof org.bukkit.block.Container container) {
            ChestLabels.Labels labels = ChestLabels.of(container.getInventory(), plugin.groups(), plugin.itemFrameLabels(),
                    plugin.signLabels());
            String what = ChestReports.pretty(type).toLowerCase(java.util.Locale.ROOT);
            return labels.overflow() ? "[Overflow] " + what : labels.supply() ? "[Furnace Supply] " + what
                    : labels.fuel() ? "[Fuel] " + what : what;
        }
        return "work place";
    }

    /** A note for /cgc golems: walking home, or why it couldn't. Null if nothing to say. */
    String note(CopperGolem golem) {
        Walk walk = walks.get(golem.getUniqueId());
        if (walk != null) {
            return "lost, walking back to its " + kindOf(walk.home());
        }
        return trouble.get(golem.getUniqueId());
    }

    // ---- every second

    void tick() {
        long now = System.currentTimeMillis();
        if (!plugin.rescueLostGolems()) {
            stopAll();
            return;
        }
        for (var it = walks.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!(plugin.getServer().getEntity(e.getKey()) instanceof CopperGolem golem) || !golem.isValid()
                    || !plugin.manages(golem) || golem.isLeashed() || golem.isInsideVehicle()) {
                if (plugin.getServer().getEntity(e.getKey()) instanceof CopperGolem g) {
                    g.getPathfinder().stopPathfinding();
                }
                it.remove();
                continue;
            }
            if (continueWalk(golem, e.getValue(), now)) {
                it.remove();
            }
        }
        if (now < nextCheck) {
            return;
        }
        nextCheck = now + CHECK_MILLIS;
        for (World world : plugin.getServer().getWorlds()) {
            for (CopperGolem golem : LoadedGolems.in(world)) {
                check(golem, now);
            }
        }
        var gone = (java.util.function.Predicate<UUID>) id -> plugin.getServer().getEntity(id) == null;
        lostSince.keySet().removeIf(gone);
        retryAfter.keySet().removeIf(gone);
        anchors.keySet().removeIf(gone);
        trouble.keySet().removeIf(gone);
    }

    private void stopAll() {
        for (UUID id : walks.keySet()) {
            if (plugin.getServer().getEntity(id) instanceof CopperGolem golem) {
                golem.getPathfinder().stopPathfinding();
            }
        }
        walks.clear();
        lostSince.clear();
        anchors.clear();
        trouble.clear();
    }

    private void check(CopperGolem golem, long now) {
        UUID id = golem.getUniqueId();
        Location at = golem.getLocation();
        Anchor anchor = anchors.get(id);
        if (anchor == null || !anchor.at().getWorld().equals(at.getWorld()) || anchor.at().distanceSquared(at) > 1) {
            if (anchor != null) {
                trouble.remove(id); // it's moving again
            }
            anchor = new Anchor(at, now);
            anchors.put(id, anchor);
        }
        if (!plugin.manages(golem) || golem.isLeashed() || golem.isInsideVehicle() || walks.containsKey(id)
                || now < retryAfter.getOrDefault(id, 0L)) {
            lostSince.remove(id);
            return;
        }
        Home home = homeOf(golem);
        if (home == null) {
            seekWork(golem, at, now);
            return;
        }
        World homeWorld = plugin.getServer().getWorld(home.world());
        if (homeWorld == null) {
            if (worldFolderExists(home.world())) {
                return; // only unloaded for now (Multiverse, say): keep the home for when it's back
            }
            // Its home's world was deleted: there's no way back to it, so forget it and treat the
            // golem as homeless rather than alerting about it forever.
            clearHome(golem);
            trouble.remove(id);
            seekWork(golem, at, now);
            return;
        }
        if (homeWorld.isChunkLoaded(home.x() >> 4, home.z() >> 4)
                && !isWorkPlace(homeWorld.getBlockAt(home.x(), home.y(), home.z()))) {
            clearHome(golem); // its work place is gone: nothing to go back to
            trouble.remove(id);
            return;
        }
        List<BlockState> copper = HomeFinder.containersInRange(golem, Returns::isCopperChest);
        if (!copper.isEmpty()) {
            lostSince.remove(id);
            Block nearest = copper.getFirst().getBlock();
            if (!homeWorld.equals(at.getWorld()) || !inRange(at, home)) {
                noteHome(golem, nearest); // moved somewhere with its own copper chest: that's home now
                home = homeOf(golem);
            }
            // Judge it by its own home if that's in range (the nearest copper chest may be a
            // neighbour's behind a wall), else by the nearest copper chest.
            Block own = inRange(at, home) && homeWorld.equals(at.getWorld())
                    ? homeWorld.getBlockAt(home.x(), home.y(), home.z()) : null;
            Block chest = own != null && isWorkPlace(own) ? own : nearest;
            if (now - anchor.since() >= STUCK_MILLIS && distance(at, chest) > 4) {
                anchors.put(id, new Anchor(at, now)); // next path check in another two minutes
                // Stuck only if it can reach neither its home nor the nearest copper chest: one it
                // can walk to means it isn't walled in.
                if (!canReach(golem, chest) && (chest.equals(nearest) || !canReach(golem, nearest))) {
                    gaveUp(golem, home, "is stuck at " + Alerts.at(at) + " and can't walk to the "
                            + (chest == own ? kindOf(home) : "copper chest") + " at " + Alerts.at(chest.getLocation()), now);
                }
            }
            return;
        }
        if (homeWorld.equals(at.getWorld()) && !far(at, home, FAR_UP_DOWN)) {
            lostSince.remove(id);
            return; // near home; its copper chest just isn't in vanilla's view from here
        }
        if (workPlaceInRange(golem)) {
            lostSince.remove(id);
            return; // no copper chest, but a furnace or [Overflow], [Fuel] or [Furnace Supply] chest to work from
        }
        long since = lostSince.computeIfAbsent(id, k -> now);
        boolean delivering = homeWorld.equals(at.getWorld()) && !golem.getEquipment().getItemInMainHand().isEmpty()
                && !far(at, home, DELIVERY_UP_DOWN);
        if (now - since < (delivering ? LOST_CARRYING_MILLIS : LOST_FOR_MILLIS)) {
            return;
        }
        lostSince.remove(id);
        if (!homeWorld.equals(at.getWorld())) {
            gaveUp(golem, home, "is in " + at.getWorld().getName() + " at " + Alerts.at(at)
                    + ", in a different world from its " + kindOf(home), now);
            return;
        }
        double d = distance(at, home);
        walks.put(id, new Walk(home, now, d, now));
        PluginPaths.moveTo(golem, target(homeWorld, home));
        plugin.getLogger().info(String.format("A copper golem at %s is lost (%d blocks from its %s at %d, %d, %d);"
                + " walking it back", Alerts.at(at), Math.round(d), kindOf(home), home.x(), home.y(), home.z()));
    }

    /**
     * A golem with no home: the nearest work place in its range (and in its claim, or unclaimed
     * like it) becomes its home. With none in range, it looks up to SEEK_SIDEWAYS blocks away
     * (SEEK_UP_DOWN up or down) and walks there.
     * With nothing that close either, it's left alone until there is.
     */
/** True if a world of this name is on disk, though not loaded now. */
    private boolean worldFolderExists(String name) {
        java.io.File container;
        try {
            container = plugin.getServer().getWorldContainer();
        } catch (RuntimeException e) { // a server that can't say (a test server)
            container = plugin.getDataFolder().getAbsoluteFile().getParentFile().getParentFile(); // plugins/<us> -> the server folder
        }
        return new java.io.File(container, name).isDirectory();
    }

    private void seekWork(CopperGolem golem, Location at, long now) {
        Block near = nearestWorkPlace(at, HomeFinder.searchDistance(), 8);
        if (near != null) {
            noteHome(golem, near);
            return;
        }
        Block far = nearestWorkPlace(at, SEEK_SIDEWAYS, SEEK_UP_DOWN);
        if (far == null) {
            return;
        }
        noteHome(golem, far);
        Home home = homeOf(golem);
        if (home == null) {
            return;
        }
        double d = distance(at, home);
        walks.put(golem.getUniqueId(), new Walk(home, now, d, now));
        PluginPaths.moveTo(golem, target(at.getWorld(), home));
        plugin.getLogger().info(String.format("A copper golem at %s has no work nearby; walking it to the %s %d blocks"
                + " away at %d, %d, %d", Alerts.at(at), kindOf(home), Math.round(d), home.x(), home.y(), home.z()));
    }

    /**
     * The nearest work place (see isWorkPlace) within h blocks sideways and v up or down, in the
     * same claim as the spot (or unclaimed, like it), or null. A homeless golem mustn't adopt a
     * work place in another player's claim: that owner would get its alerts, and with
     * lost-golem-teleport-home it could be teleported into their claim.
     */
    private Block nearestWorkPlace(Location at, int h, int v) {
        for (BlockState state : HomeFinder.containersWithin(at, h, v,
                t -> Returns.isCopperChest(t) || FurnaceFeeder.isFurnace(t) || HomeFinder.isDestination(t))) {
            if (isWorkPlace(state.getBlock()) && plugin.claims().sameClaim(at, state.getLocation())) {
                return state.getBlock();
            }
        }
        return null;
    }

    /** One step of a walk home. True when it's over (home, or gave up). */
    private boolean continueWalk(CopperGolem golem, Walk walk, long now) {
        Location at = golem.getLocation();
        World world = plugin.getServer().getWorld(walk.home().world());
        if (world == null || !world.equals(at.getWorld())) {
            golem.getPathfinder().stopPathfinding();
            return true;
        }
        Home home = walk.home();
        if (world.isChunkLoaded(home.x() >> 4, home.z() >> 4)
                && !isWorkPlace(world.getBlockAt(home.x(), home.y(), home.z()))) {
            // Its home was broken (or its sign taken down) mid-walk: nothing to walk back to, and
            // carrying on would end in a false "can't find a way back". Forget it, as check() does;
            // the next check looks for work again.
            golem.getPathfinder().stopPathfinding();
            clearHome(golem);
            trouble.remove(golem.getUniqueId());
            return true;
        }
        // Let go of at the edge of its range, halfway down the stairs, it soon wanders back up. So it
        // walks on to about its home's height, unless it has something to deliver or gets no closer.
        boolean settled = Math.abs(at.getBlockY() - home.y()) <= SETTLED_UP_DOWN
                || !golem.getEquipment().getItemInMainHand().isEmpty()
                || now - walk.bestAt() > NO_PROGRESS_MILLIS || now - walk.started() > MAX_WALK_MILLIS;
        if (inRange(at, home) && settled && workPlaceInRange(golem)) {
            golem.getPathfinder().stopPathfinding();
            trouble.remove(golem.getUniqueId());
            plugin.getLogger().info(String.format("The lost copper golem is back near its %s at %d, %d, %d (now at %s)",
                    kindOf(walk.home()), walk.home().x(), walk.home().y(), walk.home().z(), Alerts.at(at)));
            return true;
        }
        double d = distance(at, walk.home());
        if (d < walk.best() - 1) {
            walks.put(golem.getUniqueId(), walk = new Walk(walk.home(), walk.started(), d, now));
        }
        if (!Awake.is(golem) && now - walk.started() <= MAX_WALK_MILLIS) {
            // Paused by Paper, not stuck: its time to get closer starts again when it wakes.
            walks.put(golem.getUniqueId(), walk = new Walk(walk.home(), walk.started(), walk.best(), now));
        }
        if (now - walk.bestAt() > NO_PROGRESS_MILLIS || now - walk.started() > MAX_WALK_MILLIS) {
            golem.getPathfinder().stopPathfinding();
            gaveUp(golem, walk.home(), "is lost at " + Alerts.at(at) + ", " + Math.round(d)
                    + " blocks from its " + kindOf(walk.home()) + " at " + walk.home().x() + ", " + walk.home().y() + ", "
                    + walk.home().z() + ", and can't find a way back", now);
            return true;
        }
        PluginPaths.moveTo(golem, target(world, walk.home()));
        return false;
    }

    /** Couldn't get home: teleport it (if allowed) or tell its owner, and try again later. */
    private void gaveUp(CopperGolem golem, Home home, String what, long now) {
        UUID id = golem.getUniqueId();
        retryAfter.put(id, now + RETRY_MILLIS);
        World world = home == null ? null : plugin.getServer().getWorld(home.world());
        Location homeAt = world == null ? null : home.location(world);
        String name = golem.customName() == null ? "A copper golem"
                : "Copper golem \"" + net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                        .plainText().serialize(golem.customName()) + "\"";
        UUID owner = homeAt == null ? null : plugin.claims().ownerAt(homeAt);
        if (plugin.lostGolemTeleportHome() && owner != null) {
            // Only for owners allowed to have their golems teleported (LuckPerms for offline owners).
            plugin.claims().hasPermission(owner, TELEPORT_PERMISSION, allowed -> {
                // The answer may come ticks later (LuckPerms), so look at the golem again: one put on
                // a lead or in a boat meanwhile is left where it is, as check() would.
                Location to = allowed ? teleportTarget(world, home) : null;
                Location from = golem.getLocation();
                if (to != null && golem.isValid() && plugin.manages(golem) && !golem.isLeashed()
                        && !golem.isInsideVehicle() && PluginPaths.teleport(golem, to)) {
                    trouble.remove(id);
                    plugin.alerts().send("lost:" + id, homeAt, name + " " + what + "; teleported it back (from "
                            + Alerts.at(from) + ").");
                } else {
                    alertOnly(golem, id, homeAt, name, what); // not teleported (or it failed): just tell
                }
            });
            return;
        }
        alertOnly(golem, id, homeAt, name, what);
    }

    private void alertOnly(CopperGolem golem, UUID id, Location homeAt, String name, String what) {
        trouble.put(id, what.replaceFirst("^is ", ""));
        plugin.alerts().send("lost:" + id, homeAt != null ? homeAt : golem.getLocation(), name + " " + what + ".");
    }

    /** Lost golems in this player's claims may be teleported home (with lost-golem-teleport-home on). */
    static final String TELEPORT_PERMISSION = "coppergolemclerk.teleport";

    /** Where to walk to at home: beside the chest if there's room, else on it (the pathfinder gets close). */
    private static Location target(World world, Home home) {
        Reach.Spot spot = Reach.spotFor(world, Set.of(new HomeFinder.Pos(home.x(), home.y(), home.z())));
        return spot != null ? spot.target() : new Location(world, home.x() + 0.5, home.y() + 1, home.z() + 0.5);
    }

    /**
     * Where to teleport a golem home to: beside the chest if there's room, else on top of it if
     * that's open (not into, say, a hopper on a furnace), else null: no teleport.
     */
    private static Location teleportTarget(World world, Home home) {
        Reach.Spot spot = Reach.spotFor(world, Set.of(new HomeFinder.Pos(home.x(), home.y(), home.z())));
        if (spot != null) {
            return spot.target();
        }
        Block above = world.getBlockAt(home.x(), home.y() + 1, home.z());
        return GolemTraffic.canStandIn(above) ? new Location(world, home.x() + 0.5, home.y() + 1, home.z() + 0.5) : null;
    }

    private static boolean canReach(CopperGolem golem, Block chest) {
        return Reach.reachableSpot(golem, chest.getWorld(),
                HomeFinder.halvesOf(((Container) chest.getState(false)).getInventory(), chest), Reach.MAX) != null;
    }

    /** True if the golem is within vanilla's search range of its home (32 sideways, 8 up/down). */
    private static boolean inRange(Location at, Home home) {
        return Math.abs(at.getBlockX() - home.x()) <= 32 && Math.abs(at.getBlockZ() - home.z()) <= 32
                && Math.abs(at.getBlockY() - home.y()) <= 8;
    }

    private static boolean far(Location at, Home home, int upDown) {
        return Math.abs(at.getBlockX() - home.x()) > FAR_SIDEWAYS || Math.abs(at.getBlockZ() - home.z()) > FAR_SIDEWAYS
                || Math.abs(at.getBlockY() - home.y()) > upDown;
    }

    private static double distance(Location at, Home home) {
        return at.distance(new Location(at.getWorld(), home.x() + 0.5, home.y(), home.z() + 0.5));
    }

    private static double distance(Location at, Block b) {
        return at.distance(b.getLocation().clone().add(0.5, 0, 0.5));
    }
}
