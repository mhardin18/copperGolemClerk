package com.exigentsol.coppergolemclerk;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;

/**
 * GriefPrevention claims and LuckPerms permissions, read by reflection (both optional).
 *
 * What players may see through the plugin's commands follows from here: a container is
 * "theirs to open" if, with GriefPrevention, it's unclaimed or in a claim where they have
 * container trust; and, if it's locked, they hold its key. The API can't test an item against a
 * lock, so a locked container counts as theirs once they've opened it (since the server
 * started; not as a spectator, who can look into any), or if it's in a claim they own.
 */
final class Claims implements Listener {

    /** Lets a player see into every claim (and locked containers) through /cgc find, check, overflow, stats, golems. */
    static final String ALL_CLAIMS = "coppergolemclerk.allclaims";

    private final CopperGolemClerk plugin;
    private boolean looked;
    private boolean broken;         // GriefPrevention is installed but couldn't be read
    private Object dataStore;       // GriefPrevention.instance.dataStore
    private Method getClaimAt;      // DataStore.getClaimAt(Location, boolean, Claim)
    private Method getOwnerID;      // Claim.getOwnerID()
    private Method allowContainers; // Claim.allowContainers(Player): null if allowed, else the reason
    private Method checkPermission; // Claim.checkPermission(UUID, ClaimPermission, Event): null if allowed
    private Object containerPermission; // ClaimPermission.Container

    /** Most locked containers remembered per player. */
    static final int MAX_UNLOCKED = 256;
    /** Locked containers each player has opened (so they have the key), by block. */
    private final Map<UUID, Set<Location>> unlocked = new HashMap<>();

    Claims(CopperGolemClerk plugin) {
        this.plugin = plugin;
    }

    /** A player opened a locked container: they have its key, so reports may name it to them. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || player.getGameMode() == org.bukkit.GameMode.SPECTATOR) {
            return; // vanilla lets a spectator look into any locked container: that's no key
        }
        InventoryHolder holder = event.getInventory().getHolder(); // a snapshot: opening one is rare
        Set<BlockState> blocks = new HashSet<>();
        if (holder instanceof DoubleChest pair) {
            if (pair.getLeftSide() instanceof BlockState left) {
                blocks.add(left);
            }
            if (pair.getRightSide() instanceof BlockState right) {
                blocks.add(right);
            }
        } else if (holder instanceof BlockState state) {
            blocks.add(state);
        }
        for (BlockState state : blocks) {
            if (HomeFinder.isLocked(state)) {
                Set<Location> mine = unlocked.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>());
                if (mine.size() >= MAX_UNLOCKED) {
                    mine.clear(); // rare: start over rather than grow for good
                }
                mine.add(state.getLocation().toBlockLocation());
            }
        }
    }

    /** True if this player has the key to this locked container, as far as can be told. */
    boolean hasKey(Player player, BlockState state) {
        Set<Location> mine = unlocked.get(player.getUniqueId());
        if (mine != null && mine.contains(state.getLocation().toBlockLocation())) {
            return true;
        }
        return player.getUniqueId().equals(ownerAt(state.getLocation())); // their own claim
    }

    /** True if GriefPrevention is installed (claims apply). */
    boolean present() {
        lookOnce();
        return getClaimAt != null || broken;
    }

    /** What lookUp answers when GriefPrevention is installed but can't say: that isn't "unclaimed". */
    private static final Object UNREADABLE = new Object();

    /** The claim at a spot, null (unclaimed, or no GriefPrevention), or UNREADABLE. */
    private Object lookUp(Location place) {
        lookOnce();
        if (broken) {
            return UNREADABLE;
        }
        if (getClaimAt == null || place == null) {
            return null;
        }
        try {
            return getClaimAt.invoke(dataStore, place, true, null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return UNREADABLE;
        }
    }

    /** The claim at a spot, or null (unclaimed, no GriefPrevention, or it can't be read). */
    private Object claimAt(Location place) {
        Object claim = lookUp(place);
        return claim == UNREADABLE ? null : claim;
    }

    /**
     * Which claim a spot is in, as "claim:<id>" for the top-level claim (a subdivision counts as
     * its parent), or null (unclaimed, or no GriefPrevention).
     */
    String claimKeyAt(Location place) {
        ClaimInfo info = claimInfoAt(place);
        return info != null ? info.key() : null;
    }

    /**
     * The top-level claim at a spot (a subdivision counts as its parent): its key ("claim:<id>"),
     * its owner (null for an admin claim) and its area in claim blocks (0 if it can't be read).
     */
    record ClaimInfo(String key, UUID owner, int area) {
    }

    /** The top-level claim at a spot, or null (unclaimed, or no GriefPrevention). */
    ClaimInfo claimInfoAt(Location place) {
        return infoOf(claimAt(place));
    }

    private static ClaimInfo infoOf(Object claim) {
        if (claim == null) {
            return null;
        }
        String key;
        try {
            for (int depth = 0; depth < 8; depth++) {
                Object parent = claim.getClass().getField("parent").get(claim);
                if (parent == null) {
                    break;
                }
                claim = parent;
            }
            Object id = claim.getClass().getMethod("getID").invoke(claim);
            key = "claim:" + (id != null ? id : "@" + System.identityHashCode(claim));
        } catch (ReflectiveOperationException | RuntimeException e) {
            key = "claim:@" + System.identityHashCode(claim);
        }
        UUID owner = null;
        try {
            owner = (UUID) claim.getClass().getMethod("getOwnerID").invoke(claim);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // an admin claim reads as null too
        }
        int area = 0;
        try {
            area = ((Number) claim.getClass().getMethod("getArea").invoke(claim)).intValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            // unknown: the claim gets just max-golems-per-claim
        }
        return new ClaimInfo(key, owner, area);
    }

    /**
     * True if both spots are in the same top-level claim, or both unclaimed. Always true
     * without GriefPrevention, and false if it can't be read.
     */
    boolean sameClaim(Location a, Location b) {
        Object claimA = lookUp(a); // one look-up each: golems ask this a lot
        Object claimB = lookUp(b);
        if (claimA == UNREADABLE || claimB == UNREADABLE) {
            return false; // GriefPrevention can't be read: fail closed, as claimed() and mayOpen() do
        }
        if (claimA == claimB) {
            return true;
        }
        return claimA != null && claimB != null && infoOf(claimA).key().equals(infoOf(claimB).key());
    }

    /** True if there's a claim here, or it can't be told. */
    boolean claimed(Location place) {
        return lookUp(place) != null;
    }

    /** The owner of the claim here, or null (no claim, an admin claim, or no GriefPrevention). */
    UUID ownerAt(Location place) {
        Object claim = claimAt(place);
        if (claim == null) {
            return null;
        }
        try {
            if (getOwnerID == null) {
                getOwnerID = claim.getClass().getMethod("getOwnerID");
            }
            return (UUID) getOwnerID.invoke(claim);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** True if the player owns the claim here (false where there's no claim). */
    boolean ownsClaimAt(Player player, Location place) {
        return player.getUniqueId().equals(ownerAt(place));
    }

    /** True if the player could open this container: not locked, and unclaimed or with container trust. */
    boolean mayOpen(Player player, BlockState state) {
        if (HomeFinder.isLocked(state) && !hasKey(player, state)) {
            return false;
        }
        Object claim = lookUp(state.getLocation());
        if (claim == UNREADABLE) {
            return false; // can't tell whose it is: don't show it
        }
        if (claim == null) {
            return true;
        }
        try {
            if (allowContainers == null) {
                allowContainers = claim.getClass().getMethod("allowContainers", Player.class);
            }
            return allowContainers.invoke(claim, player) == null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /**
     * True if this player (online or not) has container trust in the claim here, or owns it.
     * False where there's no claim or GriefPrevention can't be read.
     */
    boolean hasContainerTrust(UUID player, Location place) {
        Object claim = claimAt(place);
        if (claim == null || player == null) {
            return false;
        }
        try {
            if (player.equals(ownerAt(place))) {
                return true;
            }
            if (checkPermission == null) {
                for (Method m : claim.getClass().getMethods()) {
                    if (m.getName().equals("checkPermission") && m.getParameterCount() == 3
                            && m.getParameterTypes()[0] == UUID.class) {
                        checkPermission = m;
                        @SuppressWarnings({"unchecked", "rawtypes"})
                        Object container = Enum.valueOf((Class) m.getParameterTypes()[1], "Container");
                        containerPermission = container;
                        break;
                    }
                }
                if (checkPermission == null) {
                    return false;
                }
            }
            return checkPermission.invoke(claim, player, containerPermission, null) == null; // null = allowed
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /**
     * True if a report for this sender may name this container (where it is, its labels): the
     * console and players with coppergolemclerk.allclaims see every one, other players only those
     * they could open themselves.
     */
    boolean seesInto(org.bukkit.command.CommandSender sender, Block block) {
        return !(sender instanceof Player player) || player.hasPermission(ALL_CLAIMS) || mayOpen(player, block);
    }

    /** What a report says instead of naming a container the sender couldn't open. */
    static final String HIDDEN = "a chest you can't open (someone else's claim, or locked)";

    /** mayOpen for a block (false if it isn't a container). */
    boolean mayOpen(Player player, Block block) {
        return mayOpen(player, block.getState(false));
    }

    private void lookOnce() {
        if (looked) {
            return;
        }
        looked = true;
        Plugin gp = plugin.getServer().getPluginManager().getPlugin("GriefPrevention");
        if (gp == null || !gp.isEnabled()) {
            return;
        }
        try {
            Object instance = gp.getClass().getField("instance").get(null);
            dataStore = instance.getClass().getField("dataStore").get(instance);
            for (Method m : dataStore.getClass().getMethods()) {
                if (m.getName().equals("getClaimAt") && m.getParameterCount() == 3
                        && m.getParameterTypes()[0] == Location.class && m.getParameterTypes()[1] == boolean.class) {
                    getClaimAt = m;
                    break;
                }
            }
            broken = getClaimAt == null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
        }
        if (broken) {
            plugin.getLogger().warning("Couldn't read GriefPrevention claims: players won't see into any claimed"
                    + " container through /cgc commands, claim owners won't get alerts, and golems won't work furnaces.");
        }
    }

    /** Look again on the next use (another plugin was enabled or reloaded). */
    void reset() {
        looked = false;
        broken = false;
        getClaimAt = null;
    }

    // ---- permissions of players who may be offline

    /**
     * Whether a player (online or not) has a permission. Online players are asked directly;
     * offline ones through LuckPerms if it's installed, else the answer is no. The answer
     * comes back on the main thread.
     */
    void hasPermission(UUID player, String node, Consumer<Boolean> answer) {
        Player online = plugin.getServer().getPlayer(player);
        if (online != null) {
            answer.accept(online.hasPermission(node));
            return;
        }
        Plugin lp = plugin.getServer().getPluginManager().getPlugin("LuckPerms");
        if (lp == null || !lp.isEnabled()) {
            answer.accept(false);
            return;
        }
        try {
            ClassLoader loader = lp.getClass().getClassLoader();
            Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider", true, loader);
            Class<?> apiType = Class.forName("net.luckperms.api.LuckPerms", true, loader);
            Class<?> managerType = Class.forName("net.luckperms.api.model.user.UserManager", true, loader);
            Class<?> userType = Class.forName("net.luckperms.api.model.user.User", true, loader);
            Class<?> cachedType = Class.forName("net.luckperms.api.cacheddata.CachedDataManager", true, loader);
            Class<?> permType = Class.forName("net.luckperms.api.cacheddata.CachedPermissionData", true, loader);
            Class<?> resultType = Class.forName("net.luckperms.api.util.Tristate", true, loader);
            Object api = provider.getMethod("get").invoke(null);
            Object manager = apiType.getMethod("getUserManager").invoke(api);
            CompletableFuture<?> load = (CompletableFuture<?>) managerType.getMethod("loadUser", UUID.class).invoke(manager, player);
            load.whenComplete((user, error) -> {
                boolean result = false;
                if (error == null && user != null) {
                    try {
                        Object cached = userType.getMethod("getCachedData").invoke(user);
                        Object perms = cachedType.getMethod("getPermissionData").invoke(cached);
                        Object tristate = permType.getMethod("checkPermission", String.class).invoke(perms, node);
                        result = (Boolean) resultType.getMethod("asBoolean").invoke(tristate);
                    } catch (ReflectiveOperationException | RuntimeException e) {
                        result = false;
                    }
                }
                boolean done = result;
                if (plugin.isEnabled()) { // the server may be shutting down by now
                    plugin.getServer().getScheduler().runTask(plugin, () -> answer.accept(done));
                }
            });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            answer.accept(false);
        }
    }
}
