package com.exigentsol.coppergolemclerk;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.inventory.ItemStack;

/**
 * /cgc golems: where the copper golems are.
 *
 * Loaded golems are read live. The plugin also remembers where every copper golem was
 * last seen (golems.yml, updated every 30 seconds and when a golem's chunk unloads), so
 * golems in unloaded chunks are listed too, with their last known spot. A golem that
 * dies, turns into a statue or is removed is forgotten, and so is one not seen for 30 days.
 */
final class GolemFinder implements Listener {

    /** Where a golem was last seen. */
    record Seen(String world, int x, int y, int z, long millis, String name) {
    }

    private static final int MAX_NEAR = 10;
    /** Without GriefPrevention, players' /cgc golems lists golems this close to them. */
    private static final double PLAYER_RANGE_WITHOUT_CLAIMS = 48;
    private static final int MAX_ALL = 100;

    private final CopperGolemClerk plugin;
    private final File file;
    private final Map<UUID, Seen> seen = new HashMap<>();
    private boolean dirty;

    GolemFinder(CopperGolemClerk plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "golems.yml");
        load();
    }

    // ---- remembering

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = DataFiles.load(file, plugin.getLogger()); // an unreadable file is copied aside first
        for (String key : yaml.getKeys(false)) {
            try {
                var s = yaml.getConfigurationSection(key);
                if (s != null) {
                    seen.put(UUID.fromString(key), new Seen(s.getString("world"), s.getInt("x"), s.getInt("y"),
                            s.getInt("z"), s.getLong("seen"), s.getString("name")));
                }
            } catch (IllegalArgumentException e) {
                // not a UUID: skip
            }
        }
    }

    /** Write golems.yml if anything changed. */
    void save() {
        // A golem killed in the last second is still in its world (the death animation) and only
        // removed after it: when the server stops then, this plugin is already off and never hears of
        // it, and the golem stayed in /cgc golems as "last seen" for 30 days. Drop those now.
        if (seen.keySet().removeIf(id -> plugin.getServer().getEntity(id) instanceof CopperGolem golem
                && (golem.isDead() || golem.getHealth() <= 0))) {
            dirty = true;
        }
        if (!dirty) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        seen.forEach((id, s) -> {
            String k = id.toString();
            yaml.set(k + ".world", s.world());
            yaml.set(k + ".x", s.x());
            yaml.set(k + ".y", s.y());
            yaml.set(k + ".z", s.z());
            yaml.set(k + ".seen", s.millis());
            if (s.name() != null) {
                yaml.set(k + ".name", s.name());
            }
        });
        try {
            DataFiles.writeAtomically(file, yaml.saveToString()); // never left cut short
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().warning("Couldn't save golems.yml: " + e.getMessage());
        }
    }

    private void note(CopperGolem golem) {
        if (golem.isDead() || golem.getHealth() <= 0) {
            return; // dying: it's forgotten when it's removed, so don't remember it again in between
        }
        Location l = golem.getLocation();
        Seen before = seen.get(golem.getUniqueId());
        Seen now = new Seen(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(),
                System.currentTimeMillis(), nameOf(golem));
        seen.put(golem.getUniqueId(), now);
        if (before == null || before.x() != now.x() || before.y() != now.y() || before.z() != now.z()
                || !before.world().equals(now.world()) || !java.util.Objects.equals(before.name(), now.name())) {
            dirty = true;
        }
    }

    /** Golems not seen for this long are forgotten (gone some way the plugin didn't see, e.g. a reset chunk). */
    static final long FORGET_AFTER_MILLIS = 30L * 24 * 3_600_000;

    /** Runs every 30 seconds: note where each loaded golem is, forget long-unseen ones, then save. */
    void tick() {
        for (World world : plugin.getServer().getWorlds()) {
            for (CopperGolem golem : world.getEntitiesByClass(CopperGolem.class)) {
                note(golem);
            }
        }
        long cutoff = System.currentTimeMillis() - FORGET_AFTER_MILLIS;
        if (seen.values().removeIf(s -> s.millis() < cutoff)) {
            dirty = true;
        }
        save();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof CopperGolem golem) {
            note(golem);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent event) {
        if (!(event.getEntity() instanceof CopperGolem golem)) {
            return;
        }
        // A killed golem stays in the world for its death animation; if its chunk unloads then,
        // it's removed as UNLOAD although it's gone for good.
        boolean gone = golem.isDead() || golem.getHealth() <= 0;
        switch (event.getCause()) {
            case UNLOAD, PLAYER_QUIT -> {
                if (gone) {
                    if (seen.remove(golem.getUniqueId()) != null) {
                        dirty = true;
                    }
                } else {
                    note(golem); // still exists (a golem changing world is noted again as it arrives)
                }
            }
            default -> { // died, statue, /kill, removed by a plugin...
                if (seen.remove(golem.getUniqueId()) != null) {
                    dirty = true;
                }
            }
        }
    }

    // ---- /cgc golems

    private record Row(UUID id, CopperGolem live, Seen seen, double distance) {
    }

    /**
     * List golems: the nearest to a spot (the player, or a position given), or with "all"
     * (and from the console without a position) every golem in every world.
     */
    void report(CommandSender sender, boolean all, Location spot) {
        report(sender, all, spot, null);
    }

    /**
     * As above; with a radius, only golems within that many blocks of the spot (or the player) along
     * each axis, as /cgc find counts it; nearest first.
     */
    void report(CommandSender sender, boolean all, Location spot, Integer radius) {
        Player player = sender instanceof Player p ? p : null;
        Location here = spot != null ? spot : player == null ? null : player.getLocation();
        boolean everywhere = here == null || all;

        List<Row> rows = new ArrayList<>();
        Map<UUID, Boolean> listed = new HashMap<>();
        for (World world : plugin.getServer().getWorlds()) {
            if (!everywhere && !world.equals(here.getWorld())) {
                continue;
            }
            for (CopperGolem golem : world.getEntitiesByClass(CopperGolem.class)) {
                note(golem);
                listed.put(golem.getUniqueId(), true);
                rows.add(new Row(golem.getUniqueId(), golem, seen.get(golem.getUniqueId()), distance(here, golem.getLocation())));
            }
        }
        for (var e : seen.entrySet()) {
            Seen s = e.getValue();
            if (listed.containsKey(e.getKey()) || (!everywhere && !s.world().equals(here.getWorld().getName()))) {
                continue;
            }
            if (plugin.getServer().getEntity(e.getKey()) instanceof CopperGolem) {
                continue; // loaded in a world we skipped
            }
            World w = plugin.getServer().getWorld(s.world());
            double d = here == null || w == null || !w.equals(here.getWorld()) ? Double.MAX_VALUE
                    : distance(here, new Location(w, s.x() + 0.5, s.y(), s.z() + 0.5));
            rows.add(new Row(e.getKey(), null, s, d));
        }
        if (player != null && !player.hasPermission(Claims.ALL_CLAIMS)) {
            rows.removeIf(r -> !mine(player, r)); // players see their own golems only
        }
        if (radius != null && !everywhere) {
            rows.removeIf(r -> !withinBox(here, r, radius));
        }
        rows.sort(Comparator.comparingDouble(Row::distance)
                .thenComparing(r -> r.seen() == null ? "" : r.seen().world())
                .thenComparingInt(r -> r.seen() == null ? 0 : r.seen().x()));

        long loaded = rows.stream().filter(r -> r.live() != null).count();
        String scope = everywhere ? "on the server"
                : spot != null ? "near " + spot.getBlockX() + " " + spot.getBlockY() + " " + spot.getBlockZ() + " in " + here.getWorld().getName()
                : "in " + here.getWorld().getName();
        if (radius != null && !everywhere) {
            scope += " within " + radius + " blocks";
        }
        if (rows.isEmpty()) {
            boolean ownOnly = player != null && !player.hasPermission(Claims.ALL_CLAIMS);
            sender.sendMessage(Component.text("No copper golems " + scope + (ownOnly ? " in or belonging to your claims."
                    : " that the plugin knows of."), NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text("Copper golems " + scope + ": " + loaded + " loaded"
                + (rows.size() > loaded ? ", " + (rows.size() - loaded) + " in unloaded chunks (last seen)" : "")
                + (everywhere ? "" : ", nearest first") + ":", NamedTextColor.GOLD));
        int max = everywhere ? MAX_ALL : MAX_NEAR;
        for (int i = 0; i < rows.size() && i < max; i++) {
            sender.sendMessage(line(i + 1, rows.get(i), player, everywhere, here));
        }
        if (rows.size() > max) {
            sender.sendMessage(Component.text("...and " + (rows.size() - max) + " more"
                    + (everywhere ? "." : radius != null ? ", farther away." : ". /cgc golems all lists every one."),
                    NamedTextColor.GRAY));
        }
    }

    /** A golem in a claim the player owns, or whose copper chest is in one (no GriefPrevention: near the player). */
    private boolean mine(Player player, Row row) {
        Claims claims = plugin.claims();
        if (!claims.present()) {
            // No GriefPrevention, so no claims: the golems near the player.
            return row.distance() <= PLAYER_RANGE_WITHOUT_CLAIMS;
        }
        Location at = row.live() != null ? row.live().getLocation() : locationOf(row.seen());
        if (at != null && claims.ownsClaimAt(player, at)) {
            return true;
        }
        if (row.live() != null && plugin.rescue() != null) {
            GolemRescue.Home home = plugin.rescue().homeOf(row.live());
            World w = home == null ? null : plugin.getServer().getWorld(home.world());
            return w != null && claims.ownsClaimAt(player, new Location(w, home.x(), home.y(), home.z()));
        }
        return false;
    }

    /**
     * Within the radius the way /cgc find counts it: at most that many blocks away along each axis
     * (sideways and up/down), not in a straight line.
     */
    private boolean withinBox(Location here, Row row, int radius) {
        Location at = row.live() != null ? row.live().getLocation() : locationOf(row.seen());
        return at != null && at.getWorld().equals(here.getWorld())
                && Math.abs(at.getBlockX() - here.getBlockX()) <= radius
                && Math.abs(at.getBlockY() - here.getBlockY()) <= radius
                && Math.abs(at.getBlockZ() - here.getBlockZ()) <= radius;
    }

    private Location locationOf(Seen s) {
        World w = s == null ? null : plugin.getServer().getWorld(s.world());
        return w == null ? null : new Location(w, s.x() + 0.5, s.y(), s.z() + 0.5);
    }

    private Component line(int n, Row row, Player player, boolean showWorld, Location here) {
        Seen s = row.seen();
        String world = row.live() != null ? row.live().getWorld().getName() : s.world();
        int x, y, z;
        if (row.live() != null) {
            Location l = row.live().getLocation();
            x = l.getBlockX();
            y = l.getBlockY();
            z = l.getBlockZ();
        } else {
            x = s.x();
            y = s.y();
            z = s.z();
        }
        String name = row.live() != null ? nameOf(row.live()) : s.name();
        Component out = Component.text(n + ". ", NamedTextColor.GRAY);
        if (name != null) {
            out = out.append(Component.text("\"" + name + "\" ", NamedTextColor.WHITE));
        }
        Component where = Component.text(x + " " + y + " " + z + (showWorld ? " in " + world : ""), NamedTextColor.AQUA);
        World tpWorld = plugin.getServer().getWorld(world); // null: a remembered golem's world isn't loaded
        if (tpWorld != null && player != null && player.hasPermission("coppergolemclerk.admin")) { // the click runs /tp: admins only
            String tp = "/execute in " + tpWorld.getKey() + " run tp @s "
                    + x + " " + (y + 1) + " " + z;
            where = where.clickEvent(ClickEvent.runCommand(tp))
                    .hoverEvent(HoverEvent.showText(Component.text("Click to teleport there")));
        }
        out = out.append(where);
        if (row.distance() != Double.MAX_VALUE && here != null && here.getWorld().getName().equals(world)) {
            out = out.append(Component.text(" (" + away(Math.round(row.distance()), here, x, y, z) + ")", NamedTextColor.GRAY));
        }
        List<String> notes = row.live() != null ? describe(row.live()) : List.of("not loaded, last seen " + ago(s.millis()));
        if (!notes.isEmpty()) {
            out = out.append(Component.text(" - " + String.join(", ", notes), NamedTextColor.GRAY));
        }
        return out;
    }

    /** Short notes about a loaded golem: what it carries, its copper, its mode. */
    List<String> describe(CopperGolem golem) {
        List<String> notes = new ArrayList<>();
        ItemStack held = golem.getEquipment().getItemInMainHand();
        notes.add(held.isEmpty() ? "empty-handed" : "carrying " + held.getAmount() + " " + itemName(held));
        String copper = golem.getWeatheringState().name().toLowerCase(Locale.ROOT);
        boolean waxed = golem.getOxidizing() instanceof CopperGolem.Oxidizing.Waxed;
        notes.add((waxed ? "waxed " : "") + copper);
        if (!plugin.manages(golem)) {
            notes.add(plugin.enabledIn(golem.getWorld()) ? "vanilla mode" : "plugin off in this world");
        }
        String rescue = plugin.rescue() == null ? null : plugin.rescue().note(golem);
        if (rescue != null) {
            notes.add(rescue);
        }
        if (golem.isLeashed()) {
            notes.add("on a lead");
        }
        if (Seats.onCushion(golem)) {
            notes.add("sitting on a cushion");
        } else if (golem.isInsideVehicle()) {
            notes.add("riding");
        }
        return notes;
    }

    private static String itemName(ItemStack item) {
        return item.getType().getKey().getKey().replace('_', ' ');
    }

    private static String nameOf(Entity golem) {
        return golem.customName() == null ? null
                : PlainTextComponentSerializer.plainText().serialize(golem.customName());
    }

    private static double distance(Location from, Location to) {
        return from == null || !from.getWorld().equals(to.getWorld()) ? Double.MAX_VALUE : from.distance(to);
    }

    /** Compass direction from a spot to a block, e.g. "NE". */
    /** "1 block", "12 blocks". */
    static String blocks(long n) {
        return n + (n == 1 ? " block" : " blocks");
    }

    /** "12 blocks NE"; "here" for a spot within a block or so, and "N blocks up/down" straight above or below. */
    static String away(long distance, Location from, int x, int y, int z) {
        String dir = direction(from, x, z);
        if (!dir.equals("here")) {
            return blocks(distance) + " " + dir;
        }
        int dy = y - from.getBlockY();
        return Math.abs(dy) <= 1 ? "here" : blocks(Math.abs(dy)) + (dy > 0 ? " up" : " down");
    }

    static String direction(Location from, int x, int z) {
        double dx = x + 0.5 - from.getX();
        double dz = z + 0.5 - from.getZ();
        if (dx * dx + dz * dz < 4) {
            return "here";
        }
        double angle = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north (-z), 90 = east (+x)
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return names[(int) Math.floorMod(Math.round(angle / 45.0), 8)];
    }

    static String ago(long millis) {
        long s = Math.max(0, (System.currentTimeMillis() - millis) / 1000);
        if (s < 90) {
            return "just now";
        }
        long m = s / 60;
        if (m < 90) {
            return m + " minutes ago";
        }
        long h = m / 60;
        return h < 48 ? h + " hours ago" : (h / 24) + " days ago";
    }
}
