package com.exigentsol.coppergolemclerk;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Sign;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Directional;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.CopperGolem;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

/**
 * Base for unit tests of the code that calls the Paper API: a MockBukkit server with the
 * plugin loaded, a flat test world, and helpers to place chests, signs and golems.
 *
 * MockBukkit can't list a chunk's block entities, so ContainerIndex.blockEntities is pointed at
 * a scan of the blocks the tests use (y FLOOR..FLOOR+6).
 */
abstract class PaperTest {

    static final int FLOOR = 64;

    ServerMock server;
    CopperGolemClerk plugin;
    WorldMock world;

    private static final java.util.function.ToDoubleFunction<Block> TRAFFIC_TOP = GolemTraffic.collisionTop;

    @BeforeEach
    void startServer() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("world");
        GolemCauldrons.listenAlways = true; // tests fire moves directly; CauldronWatchPaperTest turns it off
        plugin = MockBukkit.load(CopperGolemClerk.class);
        // MockBukkit gaps: stand-ins for calls it doesn't implement.
        ChestLabels.holderOf = inv -> inv.getHolder();
        ChestLabels.locationOf = inv -> inv.getHolder() instanceof BlockState s ? s.getLocation() : inv.getLocation();
        ManualBook.writePages = (meta, pages) -> pages.forEach(p -> meta.addPage(
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(p)));
        GolemTraffic.passable = b -> !b.getType().isSolid();
        GolemTraffic.collisionTop = b -> b.getType().isSolid() ? 1.0 : -1;
        GolemCauldrons.fits = (g, at) -> true;
        GolemCauldrons.boxOf = g -> BoundingBox.of(g.getLocation().clone().add(0, 0.5, 0), 0.25, 0.5, 0.25);
        FurnaceFeeder.dripsThrough = b -> !b.getType().isSolid();
        LoadedGolems.clear(); // tests spawn golems without an add event: ask the world each time
        CauldronIndex.clear();
        ContainerIndex.clear();
        ContainerIndex.keepMillis = 0; // tests place chests and look for them in the same instant
        ChestLabels.clearCache();
        ChestLabels.keepMillis = 0; // and change labels without events
        CauldronIndex.mayHaveCauldron = chunk -> true; // MockBukkit lacks Chunk.contains and snapshots
        CauldronIndex.scan = PaperTest::cauldronsIn;
        ItemFinder.hideFromOthers = d -> { };
        for (int cx = -4; cx <= 4; cx++) {
            for (int cz = -4; cz <= 4; cz++) {
                world.loadChunk(cx, cz); // golems only work in loaded chunks
            }
        }
        ContainerIndex.blockEntities = chunk -> {
            List<BlockState> found = new ArrayList<>();
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = FLOOR; y <= FLOOR + 6; y++) {
                        Block b = chunk.getBlock(x, y, z);
                        if (b.getType() != Material.AIR && b.getState() instanceof TileState state) {
                            found.add(state);
                        }
                    }
                }
            }
            return found.toArray(new BlockState[0]);
        };
        // A stone floor under the test area, so golems have somewhere to stand.
        for (int x = -40; x <= 40; x++) {
            for (int z = -40; z <= 40; z++) {
                world.getBlockAt(x, FLOOR - 1, z).setType(Material.STONE);
            }
        }
    }

    @AfterEach
    void stopServer() {
        ContainerIndex.blockEntities = chunk -> chunk.getTileEntities(false);
        ChestLabels.holderOf = inv -> inv.getHolder(false);
        ChestLabels.locationOf = org.bukkit.inventory.Inventory::getLocation;
        GolemTraffic.passable = org.bukkit.block.Block::isPassable;
        GolemTraffic.collisionTop = TRAFFIC_TOP;
        GolemCauldrons.fits = (g, at) -> !g.collidesAt(at);
        GolemCauldrons.boxOf = org.bukkit.entity.CopperGolem::getBoundingBox;
        CauldronIndex.clear();
        ItemFinder.hideFromOthers = d -> d.setVisibleByDefault(false);
        MockBukkit.unmock();
    }

    /** The cauldrons in these layers of a chunk, as CauldronIndex.scan gives them, without a snapshot. */
    static Map<Integer, List<HomeFinder.Pos>> cauldronsIn(org.bukkit.Chunk chunk, List<Integer> layers) {
        Map<Integer, List<HomeFinder.Pos>> found = new HashMap<>();
        for (int layer : layers) {
            List<HomeFinder.Pos> here = new ArrayList<>();
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = layer << 4; y < (layer << 4) + 16; y++) {
                        if (CauldronIndex.isCauldron(chunk.getBlock(x, y, z).getType())) {
                            here.add(new HomeFinder.Pos((chunk.getX() << 4) + x, y, (chunk.getZ() << 4) + z));
                        }
                    }
                }
            }
            found.put(layer, here);
        }
        return found;
    }

    /** How many times chunks' block entities are read while this runs: the cost of looking for containers. */
    int chunkReads(Runnable work) {
        var real = ContainerIndex.blockEntities;
        int[] reads = {0};
        ContainerIndex.blockEntities = chunk -> {
            reads[0]++;
            return real.apply(chunk);
        };
        try {
            work.run();
        } finally {
            ContainerIndex.blockEntities = real;
        }
        return reads[0];
    }

    Block block(int x, int z) {
        return world.getBlockAt(x, FLOOR, z);
    }

    /** A container block (chest by default) holding these items. */
    Block container(int x, int y, int z, Material type, ItemStack... items) {
        Block b = world.getBlockAt(x, y, z);
        b.setType(type);
        if (items.length > 0) {
            Inventory inv = ((Container) b.getState(false)).getInventory();
            for (ItemStack i : items) {
                inv.addItem(i);
            }
        }
        return b;
    }

    Block chest(int x, int z, ItemStack... items) {
        return container(x, FLOOR, z, Material.CHEST, items);
    }

    Block copperChest(int x, int z, ItemStack... items) {
        return container(x, FLOOR, z, Material.WAXED_COPPER_CHEST, items);
    }

    static ItemStack item(Material type, int amount) {
        return new ItemStack(type, amount);
    }

    Inventory inv(Block b) {
        return ((Container) b.getState(false)).getInventory();
    }

    /** A wall sign on the north side of a block, with these lines. */
    Block sign(Block on, String... lines) {
        Block s = on.getRelative(BlockFace.NORTH);
        s.setType(Material.OAK_WALL_SIGN);
        if (s.getBlockData() instanceof Directional d) {
            d.setFacing(BlockFace.NORTH);
            s.setBlockData(d);
        }
        Sign sign = (Sign) s.getState();
        for (int i = 0; i < lines.length; i++) {
            sign.getSide(Side.FRONT).line(i, Component.text(lines[i]));
        }
        sign.update(true);
        return s;
    }

    /**
     * Lock a container, as a player's named key would. MockBukkit can't lock with an item
     * (Lockable.setLockItem throws), so this is the one place the deprecated name lock is used.
     */
    @SuppressWarnings("deprecation")
    static void lock(BlockState state) {
        ((org.bukkit.block.Lockable) state).setLock("key");
        state.update(true);
    }

    /**
     * A damage event as the server makes one, with a DamageSource. Paper marks every EntityDamageEvent
     * constructor internal and for removal (plugins aren't meant to make these events), and MockBukkit's
     * LivingEntitySimulation.simulateDamage always gives the cause CUSTOM, while GolemCauldrons checks for
     * LAVA. So the tests make the event here, the one place that uses those constructors.
     */
    @SuppressWarnings("removal")
    static org.bukkit.event.entity.EntityDamageEvent damage(org.bukkit.entity.Entity entity,
            org.bukkit.event.entity.EntityDamageEvent.DamageCause cause, org.bukkit.damage.DamageType type, double amount) {
        return new org.bukkit.event.entity.EntityDamageEvent(entity, cause,
                org.bukkit.damage.DamageSource.builder(type).build(), amount);
    }

    CopperGolem golem(double x, double z) {
        return world.spawn(new Location(world, x + 0.5, FLOOR, z + 0.5), CopperGolem.class);
    }

    /** MockBukkit's copper golem doesn't implement its state (the chest animation); this one keeps it. */
    static final class StatefulGolem extends org.mockbukkit.mockbukkit.entity.CopperGolemMock {
        private CopperGolem.State state = CopperGolem.State.IDLE;

        StatefulGolem(ServerMock server) {
            super(server, java.util.UUID.randomUUID());
        }

        @Override
        public CopperGolem.State getGolemState() {
            return state;
        }

        @Override
        public void setGolemState(CopperGolem.State state) {
            this.state = state;
        }
    }

    /** A golem for code that plays the chest animation (GolemGestures): like golem(), with a state. */
    CopperGolem statefulGolem(double x, double z) {
        StatefulGolem golem = new StatefulGolem(server);
        golem.setLocation(new Location(world, x + 0.5, FLOOR, z + 0.5));
        server.registerEntity(golem);
        return golem;
    }

    /** Switch a golem to vanilla mode (or back), as right-clicking it with bamboo saves it. */
    void setVanilla(CopperGolem golem, boolean vanilla) {
        var key = new org.bukkit.NamespacedKey(plugin, "mode");
        if (vanilla) {
            golem.getPersistentDataContainer().set(key, org.bukkit.persistence.PersistentDataType.STRING, "vanilla");
        } else {
            golem.getPersistentDataContainer().remove(key);
        }
    }

    /** A player right-clicks the golem with the toggle item (bamboo): switches plugin <-> vanilla. */
    org.bukkit.event.player.PlayerInteractEntityEvent toggle(CopperGolem golem) {
        org.mockbukkit.mockbukkit.entity.PlayerMock player = server.addPlayer();
        player.getInventory().setItemInMainHand(item(Material.BAMBOO, 1));
        var event = new org.bukkit.event.player.PlayerInteractEntityEvent(player, golem,
                org.bukkit.inventory.EquipmentSlot.HAND);
        server.getPluginManager().callEvent(event);
        return event;
    }

    /** Replace config.yml's line for a setting (it must exist) and reload; returns loadSettings' problem or null. */
    String setting(String key, String value) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        try {
            String text = Files.readString(file.toPath());
            String replaced = text.replaceFirst("(?m)^" + key + ":.*$", key + ": " + value);
            if (replaced.equals(text) && !text.contains(key + ": " + value)) {
                throw new IllegalArgumentException("config.yml has no '" + key + ":' line");
            }
            Files.writeString(file.toPath(), replaced);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return plugin.loadSettings();
    }
}
