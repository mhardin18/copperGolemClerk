package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class ChestTidierMorePaperTest extends PaperTest {

    private ChestTidier tidier;

    @BeforeEach
    void makeTidier() {
        tidier = new ChestTidier(plugin);
    }

    private static List<Material> types(ItemStack[] stacks) {
        List<Material> out = new ArrayList<>();
        for (ItemStack s : stacks) {
            out.add(s == null ? null : s.getType());
        }
        return out;
    }

    private static ItemStack[] slots(ItemStack... items) {
        ItemStack[] out = new ItemStack[27];
        System.arraycopy(items, 0, out, 0, items.length);
        return out;
    }

    // ---- arrange

    @Test
    void arrangeMergesPartialStacksUpToTheMaximum() {
        ItemStack[] in = slots(item(Material.DIRT, 40), null, item(Material.DIRT, 40), item(Material.DIRT, 10));
        ItemStack[] out = ChestTidier.arrange(in, plugin.groups());
        assertEquals(64, out[0].getAmount());
        assertEquals(26, out[1].getAmount());
        assertNull(out[2]);
        assertEquals(27, out.length);
        assertEquals(90, in[0].getAmount() + in[2].getAmount() + in[3].getAmount(), "input untouched");
        assertEquals(40, in[0].getAmount());
    }

    @Test
    void arrangeKeepsDifferentVersionsOfAnItemApart() {
        ItemStack named = item(Material.DIAMOND_SWORD, 1);
        named.editMeta(m -> m.displayName(net.kyori.adventure.text.Component.text("Excalibur")));
        ItemStack[] out = ChestTidier.arrange(slots(item(Material.DIAMOND_SWORD, 1), named, item(Material.DIAMOND_SWORD, 1)),
                plugin.groups());
        assertEquals(3, java.util.Arrays.stream(out).filter(s -> s != null).count(), "unstackable swords stay separate");
    }

    @Test
    void arrangeOrdersByGroupThenItemWithUngroupedLast() {
        ItemGroups groups = plugin.groups();
        Material disc = Material.MUSIC_DISC_CAT;
        Material plain = Material.DIRT;
        assertTrue(groups.groupsOf(disc).nextSetBit(0) >= 0, "a disc is in the first group");
        assertTrue(groups.groupsOf(plain) == null || groups.groupsOf(plain).isEmpty()
                || groups.groupsOf(plain).nextSetBit(0) > groups.groupsOf(disc).nextSetBit(0));
        ItemStack[] out = ChestTidier.arrange(slots(item(plain, 1), item(disc, 1), item(Material.MUSIC_DISC_13, 1)), groups);
        assertEquals(disc.ordinal() > Material.MUSIC_DISC_13.ordinal()
                ? List.of(Material.MUSIC_DISC_13, disc, plain) : List.of(disc, Material.MUSIC_DISC_13, plain),
                types(out).subList(0, 3));
    }

    @Test
    void arrangeWithoutGroupsOrdersByItemOnly() {
        ItemStack[] out = ChestTidier.arrange(slots(item(Material.STONE, 1), item(Material.DIRT, 1), item(Material.AIR, 0)), null);
        assertEquals(Material.DIRT.ordinal() < Material.STONE.ordinal()
                ? List.of(Material.DIRT, Material.STONE) : List.of(Material.STONE, Material.DIRT),
                types(out).subList(0, 2));
        assertNull(out[2]);
    }

    private static ItemStack book(Object... enchantsAndLevels) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        book.editMeta(org.bukkit.inventory.meta.EnchantmentStorageMeta.class, m -> {
            for (int i = 0; i < enchantsAndLevels.length; i += 2) {
                m.addStoredEnchant((Enchantment) enchantsAndLevels[i], (Integer) enchantsAndLevels[i + 1], true);
            }
        });
        return book;
    }

    private static List<String> books(ItemStack[] stacks) {
        List<String> out = new ArrayList<>();
        for (ItemStack s : stacks) {
            if (s != null && s.getItemMeta() instanceof org.bukkit.inventory.meta.EnchantmentStorageMeta m) {
                out.add(m.getStoredEnchants().entrySet().stream()
                        .map(e -> ChestTidier.sortName(e.getKey()) + " " + e.getValue())
                        .sorted().reduce((x, y) -> x + " + " + y).orElse("none"));
            }
        }
        return out;
    }

    @Test
    void enchantedBooksGoAToZByEnchantmentThenLowestLevelFirst() {
        ItemStack[] in = slots(book(Enchantment.UNBREAKING, 3), book(Enchantment.PROTECTION, 4), book(Enchantment.MENDING, 1),
                book(Enchantment.PROTECTION, 1), book(Enchantment.AQUA_AFFINITY, 1), book(Enchantment.BINDING_CURSE, 1),
                book(Enchantment.BANE_OF_ARTHROPODS, 5), book(Enchantment.PROTECTION, 2));
        assertEquals(List.of("aqua affinity 1", "bane of arthropods 5", "curse of binding 1", "mending 1",
                "protection 1", "protection 2", "protection 4", "unbreaking 3"),
                books(ChestTidier.arrange(in, plugin.groups())));
    }

    @Test
    void aBookWithSeveralEnchantmentsGoesByItsFirstAToZ() {
        ItemStack[] in = slots(book(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3), book(Enchantment.PROTECTION, 4),
                book(Enchantment.UNBREAKING, 1, Enchantment.MENDING, 1), book(Enchantment.PROTECTION, 3, Enchantment.UNBREAKING, 3));
        assertEquals(List.of("mending 1 + unbreaking 1", "protection 3 + unbreaking 3", "protection 4",
                "protection 4 + unbreaking 3"), books(ChestTidier.arrange(in, plugin.groups())));
    }

    @Test
    void booksSortAmongTheirGroupAndOtherItemsKeepTheirOrder() {
        ItemStack sword = item(Material.DIAMOND_SWORD, 1);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
        ItemStack plainSword = item(Material.DIAMOND_SWORD, 1);
        ItemStack[] out = ChestTidier.arrange(slots(sword, book(Enchantment.MENDING, 1), plainSword,
                item(Material.BOOK, 3), book(Enchantment.EFFICIENCY, 5)), plugin.groups());
        assertEquals(List.of("efficiency 5", "mending 1"), books(out));
        List<ItemStack> swords = java.util.Arrays.stream(out).filter(x -> x != null && x.getType() == Material.DIAMOND_SWORD).toList();
        assertEquals(List.of(sword, plainSword), swords, "enchanted tools aren't reordered");
        assertEquals(0, ChestTidier.bookOrder(sword, plainSword));
        assertEquals(0, ChestTidier.bookOrder(item(Material.BOOK, 1), book(Enchantment.MENDING, 1)));
    }

    @Test
    void sortNamesFollowTheEnglishNames() {
        assertEquals("sweeping edge", ChestTidier.sortName(Enchantment.SWEEPING_EDGE));
        assertEquals("curse of vanishing", ChestTidier.sortName(Enchantment.VANISHING_CURSE));
        assertEquals("curse of binding", ChestTidier.sortName(Enchantment.BINDING_CURSE));
        assertEquals("bane of arthropods", ChestTidier.sortName(Enchantment.BANE_OF_ARTHROPODS));
        assertEquals("sweeping edge", ChestTidier.sortName("sweeping"), "26.3 keys Sweeping Edge as sweeping");
        assertEquals("my mod enchant", ChestTidier.sortName("my_mod_enchant"), "others: the key, with spaces");
    }

    @Test
    void arrangeOfAnEmptyChestIsEmpty() {
        ItemStack[] out = ChestTidier.arrange(new ItemStack[9], plugin.groups());
        assertEquals(9, out.length);
        assertTrue(java.util.Arrays.stream(out).allMatch(s -> s == null));
    }

    // ---- tidy

    @Test
    void tidyRewritesTheChestAndReportsWhetherAnythingMoved() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(5, item(Material.DIRT, 10));
        inv.setItem(9, item(Material.DIRT, 10));
        assertTrue(tidier.tidy(inv));
        assertEquals(20, inv.getItem(0).getAmount());
        assertNull(inv.getItem(1));
        assertNull(inv.getItem(5));
        assertFalse(tidier.tidy(inv), "already tidy");
    }

    @Test
    void tidyLogsTheChangeInDebugMode() {
        assertNull(setting("debug", "true"));
        List<String> lines = new ArrayList<>();
        Handler h = new Handler() {
            @Override
            public void publish(LogRecord r) {
                lines.add(r.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        plugin.getLogger().addHandler(h);
        try {
            Inventory inv = inv(chest(4, 5));
            inv.setItem(3, item(Material.DIRT, 1));
            inv.setItem(7, item(Material.DIRT, 1));
            tidier.tidy(inv);
            assertTrue(lines.contains("Tidied chest at 4,64,5: 2 stacks -> 1"), lines.toString());
        } finally {
            plugin.getLogger().removeHandler(h);
        }
    }

    // ---- delivered / next tick

    @Test
    void deliveredTidiesOnTheNextTick() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(2, item(Material.DIRT, 10));
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        assertNull(inv.getItem(0), "not yet");
        server.getScheduler().performTicks(1);
        assertEquals(20, inv(chest).getItem(0).getAmount());
        assertNull(inv(chest).getItem(8));
    }

    @Test
    void deliveredTwiceOnTheSameChestTidiesOnce() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(2, item(Material.DIRT, 10));
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        tidier.delivered(inv);
        server.getScheduler().performTicks(1);
        assertEquals(20, inv(chest).getItem(0).getAmount());
    }

    @Test
    void deliveredIgnoredWhenTidyingIsOff() {
        assertNull(setting("tidy-chests", "false"));
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        server.getScheduler().performTicks(2);
        assertNotNull(inv(chest).getItem(8));
    }

    @Test
    void copperChestsAreLeftAlone() {
        Block chest = copperChest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        server.getScheduler().performTicks(2);
        assertNotNull(inv(chest).getItem(8));
    }

    @Test
    void settingTurnedOffBeforeTheTickStopsTheTidy() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        setting("tidy-chests", "false");
        server.getScheduler().performTicks(1);
        assertNotNull(inv(chest).getItem(8));
    }

    @Test
    void disabledWorldChestsAreLeftAlone() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        setting("disabled-worlds", "[world]");
        server.getScheduler().performTicks(1);
        assertNotNull(inv(chest).getItem(8));
    }

    @Test
    void aChestBrokenBeforeTheTickIsSkipped() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        chest.setType(Material.AIR);
        server.getScheduler().performTicks(1); // nothing to tidy, and no exception
        assertEquals(Material.AIR, chest.getType());
    }

    @Test
    void aChestInAnUnloadedChunkIsSkipped() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        world.unloadChunk(0, 0, false);
        server.getScheduler().performTicks(1);
        world.loadChunk(0, 0);
        assertNotNull(inv(chest).getItem(8));
    }

    @Test
    void aChestWithAViewerWaitsUntilTheyClose() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(2, item(Material.DIRT, 10));
        inv.setItem(8, item(Material.DIRT, 10));
        PlayerMock viewer = server.addPlayer();
        viewer.openInventory(inv);
        tidier.delivered(inv);
        server.getScheduler().performTicks(1);
        assertNotNull(inv(chest).getItem(8), "left alone while someone looks");
        server.getScheduler().performTicks(40);
        assertNotNull(inv(chest).getItem(8), "still open");
        viewer.closeInventory();
        server.getScheduler().performTicks(21);
        assertEquals(20, inv(chest).getItem(0).getAmount());
        assertNull(inv(chest).getItem(8));
    }

    @Test
    void aWaitingChestIsDroppedIfTidyingGetsTurnedOff() {
        Block chest = chest(0, 0);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        PlayerMock viewer = server.addPlayer();
        viewer.openInventory(inv);
        tidier.delivered(inv);
        server.getScheduler().performTicks(1);
        viewer.closeInventory();
        setting("tidy-chests", "false");
        server.getScheduler().performTicks(25);
        assertNotNull(inv(chest).getItem(8));
    }

    /**
     * On a real server a double chest's getInventory() is a new CompoundContainer each call, so its
     * viewers list is always empty; only each half's own inventory knows who has the chest open.
     * MockBukkit has no double chest inventory, so this models the part that matters: the viewer is
     * on the other half's block inventory, and the tidier must still wait.
     */
    @Test
    void aDoubleChestWithAViewerOnTheOtherHalfWaits() {
        Block left = world.getBlockAt(0, FLOOR, 0);
        Block right = left.getRelative(org.bukkit.block.BlockFace.EAST); // a LEFT half facing north
        left.setType(Material.CHEST);
        right.setType(Material.CHEST);
        org.bukkit.block.data.type.Chest a = (org.bukkit.block.data.type.Chest) left.getBlockData();
        a.setFacing(org.bukkit.block.BlockFace.NORTH);
        a.setType(org.bukkit.block.data.type.Chest.Type.LEFT);
        left.setBlockData(a);
        org.bukkit.block.data.type.Chest b = (org.bukkit.block.data.type.Chest) right.getBlockData();
        b.setFacing(org.bukkit.block.BlockFace.NORTH);
        b.setType(org.bukkit.block.data.type.Chest.Type.RIGHT);
        right.setBlockData(b);
        Inventory inv = inv(left);
        inv.setItem(2, item(Material.DIRT, 10));
        inv.setItem(8, item(Material.DIRT, 10));
        PlayerMock viewer = server.addPlayer();
        viewer.openInventory(((org.bukkit.block.Chest) right.getState(false)).getBlockInventory());
        tidier.delivered(inv);
        server.getScheduler().performTicks(1);
        assertNotNull(inv(left).getItem(8), "left alone while someone looks at the other half");
        viewer.closeInventory();
        server.getScheduler().performTicks(21);
        assertNull(inv(left).getItem(8), "tidied once they close it");
    }

    // ---- a chest on a jukebox (its slot order is the playlist, Paper 26.4)

    private static org.bukkit.Tag<Material> tag(Material... types) {
        return new org.bukkit.Tag<>() {
            @Override
            public boolean isTagged(Material item) {
                return getValues().contains(item);
            }

            @Override
            public java.util.Set<Material> getValues() {
                return java.util.Set.of(types);
            }

            @Override
            public org.bukkit.NamespacedKey getKey() {
                return org.bukkit.NamespacedKey.minecraft("jukebox_containers");
            }
        };
    }

    private static void half(Block block, org.bukkit.block.data.type.Chest.Type type) {
        var data = (org.bukkit.block.data.type.Chest) block.getBlockData();
        data.setFacing(org.bukkit.block.BlockFace.SOUTH);
        data.setType(type);
        block.setBlockData(data);
    }

    @Test
    void aSingleChestOnAJukeboxIsAPlaylist() {
        Block chest = chest(0, 0);
        var below = chest.getRelative(org.bukkit.block.BlockFace.DOWN);
        assertFalse(ChestTidier.isPlaylist(chest, tag(Material.CHEST)), "no jukebox under it");
        below.setType(Material.JUKEBOX);
        assertTrue(ChestTidier.isPlaylist(chest, tag(Material.CHEST)));
        assertFalse(ChestTidier.isPlaylist(chest, tag(Material.TRAPPED_CHEST)), "the game doesn't play this container");
        assertFalse(ChestTidier.isPlaylist(chest, null), "before 26.4 jukeboxes have no playlists");
    }

    @Test
    void halfOfADoubleChestOnAJukeboxIsNoPlaylist() {
        Block a = chest(0, 0);
        Block b = chest(1, 0);
        a.getRelative(org.bukkit.block.BlockFace.DOWN).setType(Material.JUKEBOX);
        assertTrue(ChestTidier.isPlaylist(a, tag(Material.CHEST)), "two single chests side by side");
        half(a, org.bukkit.block.data.type.Chest.Type.RIGHT);
        half(b, org.bukkit.block.data.type.Chest.Type.LEFT);
        assertNotNull(ChestLabels.connectedHalf(a), "a double chest");
        assertFalse(ChestTidier.isPlaylist(a, tag(Material.CHEST)));
    }

    @Test
    void withoutPlaylistsAChestOnAJukeboxIsStillTidied() {
        Block chest = chest(0, 0);
        chest.getRelative(org.bukkit.block.BlockFace.DOWN).setType(Material.JUKEBOX);
        Inventory inv = inv(chest);
        inv.setItem(8, item(Material.DIRT, 10));
        tidier.delivered(inv);
        server.getScheduler().performTicks(1);
        assertNotNull(inv(chest).getItem(0), "the test server is 26.3: no jukebox_containers tag");
    }
}
