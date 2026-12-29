package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * /cgc getmanual: a written book that explains to players how to set up sorting with copper golems.
 *
 * It's written when it's handed out, from the settings then and the commands that player may use, so
 * it never explains something this server has turned off. A player who already carries one gets it
 * replaced by a fresh one instead of a second copy.
 *
 * A book page shows 14 lines of 114 pixels, and anything past that is cut off: ManualBookPaperTest
 * checks that every page fits.
 */
final class ManualBook {

    static final String TITLE = "Copper Golem Manual";
    private static final String AUTHOR = "Copper Golem Clerk";
    /** Contents lines on the first page (under the title) and on each further contents page. */
    private static final int CONTENTS_PER_PAGE = 10;

    /** Replaced in unit tests: MockBukkit has no component pages. */
    static BiConsumer<BookMeta, List<Component>> writePages = (meta, pages) -> meta.addPages(pages.toArray(Component[]::new));

    /** One page: a heading, shown in the contents too, and its text. */
    record Page(String heading, String text) {
    }

    private final CopperGolemClerk plugin;
    private final NamespacedKey key;

    ManualBook(CopperGolemClerk plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "manual");
    }

    /** /cgc getmanual [player]: naming someone else is for admins (and the only form for the console). */
    void run(CommandSender sender, String[] args) {
        if (args.length > 2) {
            throw new IllegalArgumentException("Usage: /cgc getmanual [player]");
        }
        if (args.length == 2 && !sender.hasPermission("coppergolemclerk.admin")) {
            throw new IllegalArgumentException("Only admins can give the manual to someone else. Use /cgc getmanual.");
        }
        Player to = args.length == 2 ? plugin.getServer().getPlayerExact(args[1]) : sender instanceof Player p ? p : null;
        if (to == null) {
            throw new IllegalArgumentException(args.length == 2 ? "No player named '" + args[1] + "' is online."
                    : "From the console: /cgc getmanual <player>");
        }
        boolean self = to.equals(sender);
        switch (give(to)) {
            case GIVEN -> {
                to.sendMessage(Component.text("You got the " + TITLE + ". Hold it and right-click to read it.",
                        NamedTextColor.GREEN));
                if (!self) {
                    sender.sendMessage(Component.text("Gave " + to.getName() + " the " + TITLE + ".", NamedTextColor.GREEN));
                }
            }
            case REPLACED -> sender.sendMessage(Component.text((self ? "You already have" : to.getName() + " already has")
                    + " the " + TITLE + "; it's up to date now.", NamedTextColor.GREEN));
            case NO_ROOM -> throw new IllegalArgumentException((self ? "Your" : to.getName() + "'s")
                    + " inventory is full. Make room for the book and try again.");
        }
    }

    enum Result { GIVEN, REPLACED, NO_ROOM }

    Result give(Player to) {
        ItemStack book = book(to);
        PlayerInventory inventory = to.getInventory();
        boolean replaced = false;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (isManual(item)) {
                inventory.setItem(slot, book.asQuantity(item.getAmount()));
                replaced = true;
            }
        }
        if (replaced) {
            return Result.REPLACED;
        }
        return inventory.addItem(book).isEmpty() ? Result.GIVEN : Result.NO_ROOM;
    }

    boolean isManual(ItemStack item) {
        return item != null && item.getType() == Material.WRITTEN_BOOK
                && item.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    ItemStack book(Player reader) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        book.editMeta(BookMeta.class, meta -> {
            meta.setTitle(TITLE);
            meta.setAuthor(AUTHOR);
            writePages.accept(meta, render(pages(reader)));
            meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        });
        return book;
    }

    /** The contents (each line turns to its page), then the pages. */
    static List<Component> render(List<Page> pages) {
        int contents = (pages.size() + CONTENTS_PER_PAGE - 1) / CONTENTS_PER_PAGE;
        List<Component> out = new ArrayList<>();
        for (int c = 0; c < contents; c++) {
            Component page = heading(c == 0 ? TITLE : "Contents");
            for (int i = c * CONTENTS_PER_PAGE; i < Math.min(pages.size(), (c + 1) * CONTENTS_PER_PAGE); i++) {
                page = page.append(Component.newline()).append(Component.text(pages.get(i).heading(), NamedTextColor.DARK_BLUE)
                        .clickEvent(ClickEvent.changePage(contents + i + 1)));
            }
            out.add(page);
        }
        for (Page p : pages) {
            out.add(heading(p.heading()).append(Component.newline()).append(Component.text(p.text())));
        }
        return out;
    }

    /** A bold heading with an empty line under it; what's appended starts after that. */
    private static Component heading(String text) {
        return Component.empty().append(Component.text(text, NamedTextColor.GOLD, TextDecoration.BOLD))
                .append(Component.newline());
    }

    List<Page> pages(Player reader) {
        List<Page> out = new ArrayList<>();
        out.add(new Page("Getting started", "1. Place a copper chest.\n"
                + "2. Place other chests near it.\n"
                + "3. Put a carved pumpkin on a copper block: that's a golem.\n"
                + "4. Fill the copper chest. The golem sorts it into the others."));
        out.add(new Page("How far they go", "Golems use chests up to " + plugin.searchDistance()
                + " blocks away, and 8 blocks up or down.\n\n"
                + "They only work while a player is nearby."));
        out.add(new Page("Which chest?", whichChest()));
        if (plugin.matchModeAll()) {
            out.add(new Page("Keep chests tidy", "A chest without a label takes more of its own kind, like all logs.\n\n"
                    + "One stray item stops that, so take strays out or label the chest."));
        }
        if (plugin.signLabels()) {
            out.add(new Page("Sign labels", "Put a sign on a chest and write what goes in, in square brackets:\n\n"
                    + "[logs]\n[oak log]\n[ores] [ingots]\n\n"
                    + "The first is a group, the second one item."));
            out.add(new Page("Special labels", "[Overflow]\nanything with no other chest\n\n"
                    + "[No Golems]\ngolems leave it alone\n\n"
                    + "[Only logs]\non a copper chest: take only logs out"));
        }
        if (plugin.itemFrameLabels()) {
            out.add(new Page("Item frames", "An item frame on a chest is a label too.\n\n"
                    + "Golems put only the item in the frame into that chest."));
        }
        if (plugin.furnaceFeeding() && plugin.signLabels()) {
            out.add(new Page("Furnaces", "Golems can run furnaces. Put a sign on the furnace with what to cook:\n\n"
                    + "[raw iron]\n\n"
                    + "They bring items and fuel, and take out what's done."));
            out.add(new Page("Furnace chests", "Golems need these chests for it:\n\n"
                    + "[Furnace Supply]\nthe items to cook\n\n"
                    + "[Fuel]\ncoal or other fuel"));
        }
        out.add(new Page("Chests they skip", "Golems can't use a chest that\n"
                + "- has a block or a cat on top\n"
                + "- is locked\n"
                + "- is under water"
                + (plugin.hopperFedLabelsOnly() ? "\n- a hopper fills, unless it has a label" : "")));
        out.add(new Page("Rust", "Copper golems weather, and in the end turn into a statue.\n\n"
                + "Honeycomb keeps a golem as it is. An axe scrapes it clean."));
        if (plugin.rescueLostGolems()) {
            out.add(new Page("Lost golems", "A golem that strays walks back to its copper chest.\n\n"
                    + "Give it stairs, not ladders. Cover holes it could fall into."));
        }
        Material toggle = plugin.golemToggleItem();
        if (toggle != null && !toggle.isAir()) {
            String item = toggle.getKey().getKey().replace('_', ' ');
            if (plugin.statusLabels()) {
                out.add(new Page("What's it doing?", "Hold this to see what each golem near you is doing:\n\n" + item));
            }
            if (reader.hasPermission("coppergolemclerk.toggle")) {
                out.add(new Page("Vanilla golems", "Right-click a golem with this to make it a plain vanilla golem, "
                        + "and again to switch it back:\n\n" + item));
            }
        }
        List<String> commands = new ArrayList<>();
        command(commands, reader, "check", "explains the chest you look at");
        command(commands, reader, "label", "what to write on its sign");
        command(commands, reader, "route", "where the item in your hand goes");
        command(commands, reader, "find", "<item>", "which chests hold it");
        command(commands, reader, "storage", "how full your chests are");
        command(commands, reader, "overflow", "what has no chest yet");
        command(commands, reader, "stats", "how much was sorted");
        command(commands, reader, "golems", "where your golems are");
        command(commands, reader, "help", "all commands");
        for (int i = 0; i < commands.size(); i += 3) {
            out.add(new Page("Commands" + (i == 0 ? "" : " " + (i / 3 + 1)),
                    String.join("\n\n", commands.subList(i, Math.min(commands.size(), i + 3)))));
        }
        return out;
    }

    private String whichChest() {
        List<String> order = new ArrayList<>();
        if (plugin.signLabels() || plugin.itemFrameLabels()) {
            order.add("one labelled for it");
        }
        order.add("one with the same item");
        order.add("one with its kind of item");
        String overflow = plugin.signLabels() ? "an [Overflow] chest" : null;
        String empty = plugin.allowEmptyChests() ? "an empty chest" : null;
        for (String last : plugin.overflowBeforeEmpty() ? new String[] {overflow, empty} : new String[] {empty, overflow}) {
            if (last != null) {
                order.add(last);
            }
        }
        StringBuilder text = new StringBuilder("For each item, golems look for:\n");
        for (int i = 0; i < order.size(); i++) {
            text.append('\n').append(i + 1).append(". ").append(order.get(i));
        }
        return text.toString();
    }

    private void command(List<String> out, Player reader, String name, String what) {
        command(out, reader, name, "", what);
    }

    private void command(List<String> out, Player reader, String name, String argument, String what) {
        if (plugin.mayUse(reader, name)) {
            out.add("/cgc " + (name + " " + argument).strip().toLowerCase(Locale.ROOT) + "\n" + what);
        }
    }
}
