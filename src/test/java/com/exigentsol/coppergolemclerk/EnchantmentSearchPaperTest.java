package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;

/** /cgc find by enchantment: books and gear, levels, what comes first when a word is both, and the texts. */
class EnchantmentSearchPaperTest extends PaperTest {

    private static ItemStack book(Object... enchantsAndLevels) {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        book.editMeta(EnchantmentStorageMeta.class, m -> {
            for (int i = 0; i < enchantsAndLevels.length; i += 2) {
                m.addStoredEnchant((Enchantment) enchantsAndLevels[i], (Integer) enchantsAndLevels[i + 1], true);
            }
        });
        return book;
    }

    private static ItemStack gear(Material type, Enchantment enchantment, int level) {
        ItemStack out = new ItemStack(type);
        out.addUnsafeEnchantment(enchantment, level);
        return out;
    }

    private static ItemStack shulkerWith(ItemStack inside) {
        ItemStack box = new ItemStack(Material.SHULKER_BOX);
        BlockStateMeta meta = (BlockStateMeta) box.getItemMeta();
        ShulkerBox state = (ShulkerBox) meta.getBlockState();
        state.getInventory().addItem(inside);
        meta.setBlockState(state);
        box.setItemMeta(meta);
        return box;
    }

    private List<String> find(String what, Integer radius) {
        ConsoleCommandSenderMock console = server.getConsoleSender();
        while (console.nextMessage() != null) {
            // drop older messages
        }
        plugin.findItems(console, what, new Location(world, 0.5, FLOOR, 0.5), radius);
        List<String> out = new ArrayList<>();
        for (String m = console.nextMessage(); m != null; m = console.nextMessage()) {
            out.add(m.replaceAll("§.", ""));
        }
        return out;
    }

    private EnchantmentSearch parse(String text) {
        return EnchantmentSearch.parse(text, plugin.groups());
    }

    @Test
    void findsBooksAndGearWithTheLevelsBooksFirst() {
        chest(3, 0, gear(Material.DIAMOND_SWORD, Enchantment.LOOTING, 1), book(Enchantment.LOOTING, 3), book(Enchantment.MENDING, 1),
                item(Material.DIAMOND_SWORD, 1));
        List<String> said = find("looting", null);
        assertEquals("1 book and 1 other item with Looting in 1 container within 32 blocks:", said.get(0));
        assertTrue(said.get(1).startsWith("  2 in chest at "), said.get(1));
        assertTrue(said.get(1).endsWith("): book (Looting III), diamond sword (Looting I)"), said.get(1));
        assertEquals(2, said.size(), said.toString());
    }

    @Test
    void anyEnchantmentOnTheBookCountsNotOnlyTheFirst() {
        chest(3, 0, book(Enchantment.PROTECTION, 4, Enchantment.UNBREAKING, 3));
        List<String> said = find("unbreaking", null);
        assertEquals("1 book with Unbreaking in 1 container within 32 blocks:", said.get(0));
        assertTrue(said.get(1).endsWith(": book (Unbreaking III)"), said.get(1));
    }

    @Test
    void aLevelFindsOnlyThatLevel() {
        chest(3, 0, book(Enchantment.LOOTING, 1));
        chest(6, 0, book(Enchantment.LOOTING, 3));
        for (String text : List.of("looting_3", "looting iii", "Looting_III", "looting-3")) {
            List<String> said = find(text, null);
            assertEquals("1 book with Looting III in 1 container within 32 blocks:", said.get(0), text);
            assertTrue(said.get(1).contains(" at 6, "), said.get(1));
        }
        assertEquals(List.of("No books or gear with Looting II in containers within 32 blocks."), find("looting_2", null));
    }

    @Test
    void withTheWordBooksGearIsLeftOut() {
        chest(3, 0, gear(Material.DIAMOND_PICKAXE, Enchantment.MENDING, 1));
        assertEquals("1 item with Mending in 1 container within 32 blocks:", find("mending", null).get(0));
        assertEquals(List.of("No books with Mending in containers within 32 blocks."), find("mending books", null));
        assertEquals(List.of("No books with one of Aqua Affinity, Mending in containers within 32 blocks."), find("books: mending, aqua", null));
    }

    @Test
    void countsBooksInShulkerBoxes() {
        chest(3, 0, shulkerWith(book(Enchantment.LOOTING, 2)));
        List<String> said = find("looting", null);
        assertTrue(said.get(1).startsWith("  1 (1 in shulker boxes) in chest at "), said.get(1));
        assertTrue(said.get(1).endsWith(": book (Looting II)"), said.get(1));
    }

    @Test
    void theSameKindIsCountedAndALongListIsCutShort() {
        chest(3, 0, book(Enchantment.LOOTING, 1), book(Enchantment.LOOTING, 1), book(Enchantment.LOOTING, 2), book(Enchantment.LOOTING, 3),
                gear(Material.IRON_SWORD, Enchantment.LOOTING, 1), gear(Material.STONE_SWORD, Enchantment.LOOTING, 1),
                gear(Material.DIAMOND_SWORD, Enchantment.LOOTING, 1));
        List<String> said = find("looting", null);
        assertEquals("4 books and 3 other items with Looting in 1 container within 32 blocks:", said.get(0));
        assertTrue(said.get(1).endsWith(": 2 book (Looting I), book (Looting II), book (Looting III), iron sword (Looting I) and 2 more kinds"),
                said.get(1));
    }

    @Test
    void aSmallNumberIsTheDistanceAndTheReplySaysHowToAskForTheLevel() {
        chest(3, 0, book(Enchantment.LOOTING, 3));
        assertEquals("3 was taken as the distance in blocks. For level III: /cgc find looting_3", find("looting", 3).getLast());
        assertEquals(2, find("looting", 30).size(), "30 can't be a level");
        assertEquals(1, find("mending", 1).size(), "Mending has no levels");
        assertEquals(2, find("looting_3", 3).size(), "the level was given");
    }

    @Test
    void groupsAndItemsComeFirst() {
        assertNull(parse("diamond"));
        assertNull(parse("books"), "the books group");
        assertNull(parse("enchanted book"));
        assertNull(parse("music disc 13"));
        assertNull(parse("frobnitz_3"));
        assertNull(parse("diamond_3"), "a level only goes with an enchantment");
        assertNull(parse("looting_0"));
        assertNull(parse("looting_xxx"));
        assertNull(parse(""));
        assertNull(parse("_3"));
        assertThrows(IllegalArgumentException.class, () -> find("looting_0", null));
    }

    @Test
    void everyEnchantmentCanBeSearchedByTheNameTabCompletionGives() {
        for (Enchantment e : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)) {
            String name = ChestTidier.sortName(e).replace(' ', '_');
            assertTrue(EnchantmentSearch.suggestions(name).contains(name), name);
            EnchantmentSearch search = parse(name);
            assertNotNull(search, name);
            assertTrue(search.rule().enchantment().test(e), name);
            assertFalse(search.booksOnly(), name);
            assertEquals(2, parse(name + "_2").level(), name);
        }
    }

    @Test
    void tabCompletionOffersLevelsAfterTheUnderscore() {
        assertEquals(List.of("looting"), EnchantmentSearch.suggestions("loot"));
        assertEquals(List.of("looting_1", "looting_2", "looting_3"), EnchantmentSearch.suggestions("looting_"));
        assertEquals(List.of(), EnchantmentSearch.suggestions("mending_"));
    }
}
