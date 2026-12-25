package com.exigentsol.coppergolemclerk;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.GenericGameEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Diagnostics only, while debug is on: chest lids that stay open.
 *
 * Vanilla raises a container's lid when a copper golem opens it and lowers it about 60 ticks
 * later, when the golem is done. A golem moved off in between still counts as an opener, so
 * the lid stays up until it comes back. This keeps a record of each lid a golem opened (and of
 * the plugin's own lid flashes, ReachDelivery.flashLid), dropped when the lid closes, and logs:
 * - a golem with an open lid being sent off by one of the plugin's walks or teleports, with
 *   the code that sent it (once per opening);
 * - a lid still open after STUCK_TICKS, with what the opener was doing when it opened it and
 *   what it does now (once per opening), and how long it stayed open once it closes.
 *
 * With debug off it records nothing and keeps nothing: one boolean check per game event.
 *
 * A double chest is one record, kept under the half with the lower x (then z): vanilla opens
 * and closes each half, and a close on either half clears it.
 */
final class LidWatch implements Listener {

    /** A lid open this long is reported (20 s). */
    static final int STUCK_TICKS = 20 * 20;
    /** How often open records are checked (5 s). */
    static final int SWEEP_TICKS = 20 * 5;
    /** Records are dropped after this long, reported or not, to bound memory (10 minutes). */
    static final int FORGET_TICKS = 20 * 600;

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

    record Key(UUID world, int x, int y, int z) {
        static Key of(Block b) {
            return new Key(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ());
        }

        String at() {
            return x + "," + y + "," + z;
        }
    }

    /** One lid opening: golem null for a plugin flash or a reopening by vanilla's recheck. */
    static final class Opening {
        final UUID golem;
        final String who;
        final int tick;
        final long millis;
        final String snapshot;
        final boolean flash;
        boolean reported;
        boolean sentAwayLogged;

        Opening(UUID golem, String who, int tick, long millis, String snapshot, boolean flash) {
            this.golem = golem;
            this.who = who;
            this.tick = tick;
            this.millis = millis;
            this.snapshot = snapshot;
            this.flash = flash;
        }

        boolean flash() {
            return flash;
        }
    }

    private final CopperGolemClerk plugin;
    private final Map<Key, Opening> open = new HashMap<>();

    LidWatch(CopperGolemClerk plugin) {
        this.plugin = plugin;
    }

    /** Every game event comes through here (footsteps too), so debug is checked first. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameEvent(GenericGameEvent event) {
        if (!plugin.debug()) {
            return;
        }
        GameEvent what = event.getEvent();
        if (what == GameEvent.CONTAINER_OPEN) {
            if (event.getEntity() instanceof CopperGolem golem) {
                golemOpened(event.getLocation().getBlock(), golem);
            } else if (event.getEntity() == null) {
                reopened(event.getLocation().getBlock());
            }
        } else if (what == GameEvent.CONTAINER_CLOSE) {
            closed(event.getLocation().getBlock(), false);
        }
    }

    private void golemOpened(Block block, CopperGolem golem) {
        Key key = keyOf(block);
        Opening had = open.get(key);
        if (had != null && golem.getUniqueId().equals(had.golem)) {
            return; // the other half of the same double chest
        }
        open.put(key, new Opening(golem.getUniqueId(), describe(golem), plugin.getServer().getCurrentTick(),
                System.currentTimeMillis(), state(golem), false));
    }

    /**
     * Vanilla's recheck of a container's openers raised its lid, with no one opening it: a golem
     * that still counts as having it open came back within 3 blocks.
     */
    private void reopened(Block block) {
        Key key = keyOf(block);
        if (open.containsKey(key)) {
            return; // the other half of a double chest, or already watched
        }
        open.put(key, new Opening(null, "vanilla's recheck (a golem that still counts as having it open came back in range)",
                plugin.getServer().getCurrentTick(), System.currentTimeMillis(), "-", false));
    }

    /** ReachDelivery.flashLid raised this lid. */
    void flashOpened(Block block) {
        if (!plugin.debug()) {
            return;
        }
        open.put(keyOf(block), new Opening(null, "a plugin lid flash", plugin.getServer().getCurrentTick(),
                System.currentTimeMillis(), "-", true));
    }

    /** ReachDelivery.flashLid lowered this lid again. A golem's own opening meanwhile is left alone. */
    void flashClosed(Block block) {
        if (!plugin.debug() || open.isEmpty()
                || !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return; // an unloaded chunk's record goes in the next sweep; reading it would load it
        }
        closed(block, true);
    }

    private void closed(Block block, boolean flashOnly) {
        if (open.isEmpty()) {
            return;
        }
        Key key = keyOf(block);
        Opening o = open.get(key);
        if (o == null || (flashOnly && !o.flash())) {
            return;
        }
        open.remove(key);
        if (o.reported) {
            log(String.format(Locale.ROOT, "the %s at %s closed after %d s (opened by %s)",
                    pretty(block.getType()), key.at(), seconds(o), o.who));
        }
    }

    /**
     * PluginPaths is sending this mob somewhere (a walk or a teleport). If it's a golem holding
     * a lid open, say so, with the code that sent it.
     */
    void sentAway(Mob mob, String how, Location to) {
        if (!plugin.debug() || open.isEmpty() || !(mob instanceof CopperGolem golem)) {
            return;
        }
        UUID id = golem.getUniqueId();
        for (Map.Entry<Key, Opening> e : open.entrySet()) {
            Opening o = e.getValue();
            if (!id.equals(o.golem) || o.sentAwayLogged) {
                continue;
            }
            o.sentAwayLogged = true;
            Key k = e.getKey();
            log(String.format(Locale.ROOT, "%s sent %s %s by %s while the chest at %s it opened %d ticks ago is still open;"
                    + " now %s", o.who, how, to == null ? "nowhere" : "to " + PluginPaths.at(to), PluginPaths.caller(), k.at(),
                    plugin.getServer().getCurrentTick() - o.tick, state(golem)));
        }
    }

    /** Every SWEEP_TICKS: report lids open too long, drop records of lids that are gone. */
    void sweep() {
        if (!plugin.debug()) {
            open.clear();
            return;
        }
        if (open.isEmpty()) {
            return;
        }
        int now = plugin.getServer().getCurrentTick();
        List<String> lines = new ArrayList<>();
        for (Iterator<Map.Entry<Key, Opening>> it = open.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Key, Opening> e = it.next();
            Key k = e.getKey();
            Opening o = e.getValue();
            World world = plugin.getServer().getWorld(k.world());
            if (world == null || !world.isChunkLoaded(k.x() >> 4, k.z() >> 4)) {
                it.remove();
                if (o.reported) {
                    lines.add("stopped watching the chest at " + k.at() + ": its chunk unloaded");
                }
                continue;
            }
            Block block = world.getBlockAt(k.x(), k.y(), k.z());
            if (!(block.getState(false) instanceof Container)) {
                it.remove();
                if (o.reported) {
                    lines.add("stopped watching the chest at " + k.at() + ": it's no longer a container");
                }
                continue;
            }
            int age = now - o.tick;
            if (age >= FORGET_TICKS) {
                it.remove();
                continue;
            }
            if (!o.reported && age >= STUCK_TICKS) {
                o.reported = true;
                lines.add(stuck(world, k, block, o));
            }
        }
        lines.forEach(this::log);
    }

    private String stuck(World world, Key k, Block block, Opening o) {
        StringBuilder line = new StringBuilder(String.format(Locale.ROOT,
                "the %s at %s %s is still open %d s after %s opened it at tick %d (%s)",
                pretty(block.getType()), world.getName(), k.at(), seconds(o), o.who, o.tick,
                LocalTime.ofInstant(java.time.Instant.ofEpochMilli(o.millis), java.time.ZoneId.systemDefault())
                        .format(CLOCK)));
        if (o.flash()) {
            return line.append("; the plugin's close never ran").toString();
        }
        if (o.golem == null) {
            Location centre = new Location(world, k.x() + 0.5, k.y() + 0.5, k.z() + 0.5);
            List<String> near = new ArrayList<>();
            for (CopperGolem golem : world.getNearbyEntitiesByType(CopperGolem.class, centre, 4)) {
                near.add(describe(golem) + " " + String.format(Locale.ROOT, "%.1f blocks away, ",
                        golem.getLocation().distance(centre)) + state(golem));
            }
            return line.append(". Golems near it now: ").append(near.isEmpty() ? "none" : String.join("; ", near)).toString();
        }
        line.append(". Then: ").append(o.snapshot).append(". Now: ");
        Entity e = plugin.getServer().getEntity(o.golem);
        if (!(e instanceof CopperGolem golem) || !golem.isValid()) {
            line.append("gone or unloaded");
        } else {
            Location at = golem.getLocation();
            if (at.getWorld() != null && at.getWorld().equals(world)) {
                line.append(String.format(Locale.ROOT, "%.1f blocks away, ",
                        at.distance(new Location(world, k.x() + 0.5, k.y() + 0.5, k.z() + 0.5))));
            } else {
                line.append("in another world, ");
            }
            line.append(state(golem));
        }
        return line.toString();
    }

    /** The golem's held item, state, position and plugin jobs. */
    String state(CopperGolem golem) {
        ItemStack held = golem.getEquipment().getItemInMainHand();
        Location at = golem.getLocation();
        return String.format(Locale.ROOT, "holding %s, state %s, at %d,%d,%d, jobs: %s",
                held.isEmpty() ? "-" : held.getType() + " x" + held.getAmount(), golem.getGolemState(),
                at.getBlockX(), at.getBlockY(), at.getBlockZ(), jobs(golem));
    }

    /** Which of the plugin's jobs this golem is on, or "none". */
    String jobs(CopperGolem golem) {
        UUID id = golem.getUniqueId();
        List<String> on = new ArrayList<>();
        SortListener sort = plugin.sortListener();
        if (sort != null) {
            if (sort.fetcher().isFetching(id)) {
                on.add("overflow fetch");
            }
            if (sort.furnaces().isBusy(id)) {
                on.add("furnace job");
            }
            if (sort.reach().isDelivering(id)) {
                on.add("reach delivery");
            }
        }
        if (plugin.rescue() != null && plugin.rescue().isRescuing(id)) {
            on.add("rescue");
        }
        GolemGreetings greetings = plugin.greetings();
        if (greetings != null) {
            if (greetings.isVisiting(id)) {
                on.add("greeting");
            } else if (greetings.isBusy(id)) {
                on.add("back from greeting");
            }
        }
        if (plugin.traffic() != null && plugin.traffic().isYielding(id)) {
            on.add("giving way");
        }
        if (plugin.cushions() != null && plugin.cushions().isWalking(id)) {
            on.add("walking to a cushion");
        }
        if (Seats.riding(golem)) {
            on.add("riding");
        }
        if (golem.isLeashed()) {
            on.add("leashed");
        }
        return on.isEmpty() ? "none" : String.join(", ", on);
    }

    private static String describe(CopperGolem golem) {
        String id = golem.getUniqueId().toString().substring(0, 8);
        String name = golem.customName() == null ? null
                : PlainTextComponentSerializer.plainText().serialize(golem.customName());
        return "golem " + id + (name == null || name.isBlank() ? "" : " (" + name + ")");
    }

    private int seconds(Opening o) {
        return (plugin.getServer().getCurrentTick() - o.tick) / 20;
    }

    private static String pretty(Material type) {
        return type.getKey().getKey().replace('_', ' ');
    }

    private void log(String what) {
        plugin.getLogger().info("Lid watch: " + what);
    }

    /** The record's key: the block, or for a double chest the half with the lower x, then z. */
    static Key keyOf(Block block) {
        if (block.getBlockData() instanceof Chest chest && chest.getType() != Chest.Type.SINGLE) {
            for (BlockFace face : new BlockFace[] {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
                Block next = block.getRelative(face);
                if (next.getType() == block.getType() && next.getBlockData() instanceof Chest other
                        && other.getFacing() == chest.getFacing() && other.getType() != Chest.Type.SINGLE
                        && other.getType() != chest.getType()
                        && face != chest.getFacing() && face != chest.getFacing().getOppositeFace()) {
                    boolean nextFirst = next.getX() < block.getX()
                            || (next.getX() == block.getX() && next.getZ() < block.getZ());
                    return Key.of(nextFirst ? next : block);
                }
            }
        }
        return Key.of(block);
    }

    /** For tests: how many lids are recorded. */
    int recorded() {
        return open.size();
    }
}
