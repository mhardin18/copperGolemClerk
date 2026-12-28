package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** /cgc getmanual: who gets the book, what's in it, and that every page fits. */
class ManualBookPaperTest extends PaperTest {

    private String run(org.bukkit.command.CommandSender who, String line) {
        assertTrue(server.dispatchCommand(who, line));
        return String.join("\n", CommandDispatchPaperTest.drain(who));
    }

    private PlayerMock admin() {
        PlayerMock p = server.addPlayer("Admin");
        p.setOp(true);
        CommandDispatchPaperTest.drain(p);
        return p;
    }

    private List<ItemStack> manuals(PlayerMock p) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack item : p.getInventory().getContents()) {
            if (plugin.manual().isManual(item)) {
                out.add(item);
            }
        }
        return out;
    }

    private void set(String key, String value) {
        plugin.getConfig(); // written through the file, as an admin would
        java.nio.file.Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        try {
            String text = java.nio.file.Files.readString(file);
            String changed = text.replaceFirst("(?m)^" + key + ":.*$", key + ": " + value);
            assertFalse(text.equals(changed), key);
            java.nio.file.Files.writeString(file, changed);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        assertEquals(null, plugin.loadSettings());
    }

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    private String text(PlayerMock reader) {
        StringBuilder out = new StringBuilder();
        for (ManualBook.Page p : plugin.manual().pages(reader)) {
            out.append(p.heading()).append('\n').append(p.text()).append('\n');
        }
        return out.toString();
    }

    // ---- handing it out

    @Test
    void aPlayerGetsTheBook() {
        PlayerMock p = server.addPlayer();
        CommandDispatchPaperTest.drain(p);
        assertTrue(run(p, "cgc getmanual").contains("You got the Copper Golem Manual"));
        assertEquals(1, manuals(p).size());
        BookMeta meta = (BookMeta) manuals(p).getFirst().getItemMeta();
        assertEquals("Copper Golem Manual", meta.getTitle());
        assertNotNull(meta.getAuthor());
        assertTrue(meta.getPageCount() > 10, "pages: " + meta.getPageCount());
    }

    @Test
    void askingAgainReplacesTheOldCopy() {
        PlayerMock p = server.addPlayer();
        run(p, "cgc getmanual");
        set("search-distance", "48");
        assertTrue(run(p, "cgc getmanual").contains("it's up to date now"));
        assertEquals(1, manuals(p).size());
        BookMeta meta = (BookMeta) manuals(p).getFirst().getItemMeta();
        assertTrue(meta.getPages().stream().anyMatch(c -> c.contains("48 blocks")), "the new setting is in it");
    }

    @Test
    void aFullInventoryIsSaidAndLosesNothing() {
        PlayerMock p = server.addPlayer();
        CommandDispatchPaperTest.drain(p);
        for (int i = 0; i < p.getInventory().getSize(); i++) { // MockBukkit also adds items to the armor slots
            p.getInventory().setItem(i, new ItemStack(Material.STONE, 64));
        }
        assertTrue(run(p, "cgc getmanual").contains("Your inventory is full"));
        assertEquals(0, manuals(p).size());
        assertEquals(Material.STONE, p.getInventory().getItem(0).getType());
    }

    @Test
    void onlyAdminsAndTheConsoleGiveItToOthers() {
        PlayerMock steve = server.addPlayer("Steve");
        PlayerMock alex = server.addPlayer("Alex");
        CommandDispatchPaperTest.drain(steve);
        assertTrue(run(steve, "cgc getmanual Alex").contains("Only admins"));
        assertEquals(0, manuals(alex).size());
        assertTrue(run(admin(), "cgc getmanual Alex").contains("Gave Alex the Copper Golem Manual"));
        assertEquals(1, manuals(alex).size());

        var console = server.getConsoleSender();
        assertTrue(run(console, "cgc getmanual Steve").contains("Gave Steve"));
        assertEquals(1, manuals(steve).size());
        assertTrue(run(console, "cgc getmanual").contains("/cgc getmanual <player>"));
        assertTrue(run(console, "cgc getmanual Nobody").contains("No player named 'Nobody'"));
        assertTrue(run(console, "cgc getmanual a b").contains("Usage"));
    }

    @Test
    void withoutThePermissionThereIsNoBook() {
        PlayerMock p = server.addPlayer();
        p.addAttachment(plugin, "coppergolemclerk.getmanual", false);
        assertTrue(run(p, "cgc getmanual").contains("You don't have permission for /cgc getmanual."));
        assertEquals(0, manuals(p).size());
    }

    @Test
    void aPlayersOwnBookIsLeftAlone() {
        PlayerMock p = server.addPlayer();
        ItemStack own = new ItemStack(Material.WRITTEN_BOOK);
        own.editMeta(BookMeta.class, m -> {
            m.setTitle("Copper Golem Manual");
            m.setAuthor("Steve");
        });
        p.getInventory().setItem(0, own);
        run(p, "cgc getmanual");
        assertEquals("Steve", ((BookMeta) p.getInventory().getItem(0).getItemMeta()).getAuthor());
        assertEquals(1, manuals(p).size());
    }

    // ---- what it says

    @Test
    void itExplainsOnlyWhatIsOn() {
        PlayerMock p = server.addPlayer();
        String all = text(p);
        for (String part : new String[] {"Furnaces", "Sign labels", "Item frames", "Vanilla golems", "bamboo", "Lost golems", "/cgc find"}) {
            assertTrue(all.contains(part), part + " in\n" + all);
        }
        assertFalse(all.contains("/cgc reload"), "no admin commands");
        assertFalse(all.contains("/cgc golems"), "off for players by default");

        set("furnace-feeding", "false");
        set("item-frame-labels", "false");
        set("golem-toggle-item", "none");
        set("rescue-lost-golems", "false");
        set("find-enabled", "false");
        set("allow-empty-chests", "false");
        String less = text(p);
        for (String part : new String[] {"Furnace", "Item frames", "Vanilla golems", "What's it doing", "Lost golems", "/cgc find", "an empty chest"}) {
            assertFalse(less.contains(part), part + " in\n" + less);
        }
        set("sign-labels", "false");
        String none = text(p);
        assertFalse(none.contains("[Overflow]") || none.contains("Sign labels") || none.contains("labelled for it"), none);
    }

    @Test
    void theOrderFollowsOverflowBeforeEmpty() {
        PlayerMock p = server.addPlayer();
        assertTrue(text(p).contains("4. an [Overflow] chest\n5. an empty chest"), text(p));
        set("overflow-before-empty", "false");
        assertTrue(text(p).contains("4. an empty chest\n5. an [Overflow] chest"), text(p));
    }

    @Test
    void theContentsTurnToTheRightPages() {
        List<ManualBook.Page> pages = plugin.manual().pages(admin());
        List<Component> book = ManualBook.render(pages);
        int contents = book.size() - pages.size();
        for (int i = 0; i < pages.size(); i++) {
            assertTrue(plain(book.get(contents + i)).startsWith(pages.get(i).heading()), pages.get(i).heading());
        }
        List<Component> links = new ArrayList<>();
        for (Component c : book.subList(0, contents)) {
            c.children().stream().filter(l -> l.clickEvent() != null).forEach(links::add);
        }
        assertEquals(pages.size(), links.size());
        for (int i = 0; i < links.size(); i++) {
            assertEquals(pages.get(i).heading(), plain(links.get(i)));
            assertEquals(net.kyori.adventure.text.event.ClickEvent.changePage(contents + i + 1), links.get(i).clickEvent());
        }
    }

    // ---- every page fits (14 lines of 114 pixels)

    private static int width(String text, boolean bold) {
        int w = 0;
        for (char c : text.toCharArray()) {
            w += switch (c) {
                case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
                case 'l' -> 3;
                case 't', 'I', '[', ']', ' ' -> 4;
                case 'f', 'k', '<', '>', '(', ')', '"', '*' -> 5;
                case '@' -> 7;
                default -> 6;
            } + (bold ? 1 : 0);
        }
        return w;
    }

    private static int lines(String text, boolean bold) {
        int lines = 0;
        for (String line : text.split("\n", -1)) {
            int used = 0;
            lines++;
            for (String word : line.split(" ")) {
                int w = width(word, bold);
                assertTrue(w <= 114, "word too long: " + word);
                if (used > 0 && used + 4 + w > 114) {
                    lines++;
                    used = 0;
                }
                used += (used > 0 ? 4 : 0) + w;
            }
        }
        return lines;
    }

    private void everyPageFits(PlayerMock reader) {
        List<ManualBook.Page> pages = plugin.manual().pages(reader);
        for (ManualBook.Page p : pages) {
            assertEquals(1, lines(p.heading(), true), p.heading());
            int n = 2 + lines(p.text(), false);
            assertTrue(n <= 14, p.heading() + " takes " + n + " lines");
        }
        for (Component c : ManualBook.render(pages).subList(0, ManualBook.render(pages).size() - pages.size())) {
            assertTrue(plain(c).split("\n", -1).length <= 14, plain(c));
        }
    }

    @Test
    void everyPageFitsOnAPage() {
        everyPageFits(server.addPlayer());
        everyPageFits(admin());
        set("search-distance", "128");
        set("overflow-before-empty", "false");
        set("golem-toggle-item", "waxed_weathered_cut_copper_stairs");
        everyPageFits(admin());
    }
}
