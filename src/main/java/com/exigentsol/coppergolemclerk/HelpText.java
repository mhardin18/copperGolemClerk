package com.exigentsol.coppergolemclerk;

import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /cgc help: a list of the commands, and more detail on one. */
final class HelpText {

    private record Entry(String name, String usage, String consoleUsage, String summary, List<String> details) {
    }

    private static final List<Entry> ENTRIES = List.of(
            new Entry("check", "/cgc check", "/cgc check <x> <y> <z> [world]",
                    "Explain the chest you're looking at and suggest a sign label, or explain the item in your hand.",
                    List.of("Look at a chest (within 6 blocks) and run it to see:",
                            "- what each sign or item-frame label on it means, and labels that match nothing"
                                    + " or never close (a label can carry on to the next sign line: [Only light / sources])",
                            "- what the chest takes, from its labels or its contents",
                            "- whether the item in your hand would go there, or to which more specific chest nearby instead",
                            "- anything stopping golems from using it: a block on top, a lock, a hopper"
                                    + " under it feeding a copper chest, or no room",
                            "- what to write on its sign: labels for what's in it (most specific first), what its label"
                                    + " doesn't cover, or, for an empty chest, labels for the item in your hand",
                            "Not looking at a chest: the item groups the item in your hand belongs to, and the chest golems"
                                    + " sorting where you stand would take it to.",
                            "Players can only check containers they could open (not locked, unless it's in their own claim or they've opened it with"
                                    + " its key; with GriefPrevention, unclaimed or where they have container trust).")),
            new Entry("route", "/cgc route [item]", "/cgc route <x> <y> <z> [world] <item>",
                    "Say where golems at the chest you're looking at would take an item, and why.",
                    List.of("Look at a chest (within 6 blocks) and run it with an item in your hand, or name one:"
                                    + " /cgc route pumpkin.",
                            "It runs the choice a golem standing there would make, so it answers \"why did golems"
                                    + " carry this to a chest that far away?\":",
                            "- the chest or chests they take it to, how far away each is, and why (a label, the same"
                                    + " item, a group, an empty or an [Overflow] chest)",
                            "- the order: a matching chest, else [Overflow] or empty chests (overflow-before-empty)",
                            "- matching chests that lose to a more specific one, and chests skipped for having no room",
                            "- with no chest at all: that the item has no home in range, and what to label",
                            "A chest golems would use that has no label and is far away comes with a hint to label"
                                    + " one nearer.",
                            "Players can only route from containers they could open.")),
            new Entry("label", "/cgc label", "/cgc label <x> <y> <z> [world]",
                    "Suggest a sign label for the chest you're looking at.",
                    List.of("Looks at what's in the chest and suggests what to write on its sign: the item's own label for"
                                    + " one kind of item, else the most specific group they all share, most specific first.",
                            "With no shared group it names the group most of the items fit and lists the ones that don't.",
                            "It also lists items here that golems would take to a more specific chest nearby, and the"
                                    + " label that keeps them here.",
                            "A labelled chest: says whether everything in it matches. You place the sign yourself;"
                                    + " players only get suggestions for containers they could open.")),
            new Entry("overflow", "/cgc overflow", "/cgc overflow <x> <y> <z> [world]",
                    "What's in nearby [Overflow] chests, and what to do about it.",
                    List.of("Looks at the [Overflow] chests within golem range of you (search-distance sideways,"
                                    + " 8 up and down) and sorts what's in them into:",
                            "- no chest for it: add a chest with the sign label shown",
                            "- its chest can't be used by golems: what to fix",
                            "- its chest is full: make room",
                            "- has a chest with room: idle golems will move it on their own",
                            "Players see only the [Overflow] chests they could open.")),
            new Entry("storage", "/cgc storage", "/cgc storage <x> <y> <z> [world]",
                    "How full the storage around you is.",
                    List.of("Groups the containers within golem range (search-distance sideways, 8 up or down) by their label, or for"
                                    + " unlabelled ones by what they hold, fullest first, and flags full and nearly full (90%) ones.",
                            "Also shows [Overflow] chests, how many empty chests are left for new kinds of items, and how"
                                    + " many items are waiting in copper chests. Players only see containers they could open.")),
            new Entry("golems", "/cgc golems [all | radius]", "/cgc golems [<x> <y> <z> [world]] [radius]",
                    "Where the copper golems are, nearest first.",
                    List.of("Lists the copper golems in your world, nearest first (the 10 nearest;"
                                    + " /cgc golems all lists the golems in every world, up to 100).",
                            "Give a radius (/cgc golems 50) to list only golems within that many blocks"
                                    + " (the 10 nearest still).",
                            "Players see only golems in claims they own or whose copper chest is in one (and only if"
                                    + " golems-command-for-players is on); 'all' and positions are for admins.",
                            "Each line has the golem's position (admins can click it to teleport there), how far away it is,"
                                    + " what it's carrying, its copper and its mode.",
                            "Golems in unloaded chunks are listed where they were last seen: the plugin"
                                    + " remembers every golem's last spot in golems.yml.",
                            "Give a position (/cgc golems <x> <y> <z> [world] [radius]) for the 10 nearest to it;"
                                    + " from the console without one, the golems in every world, up to 100.")),
            new Entry("find", "/cgc find <item> [radius]", "/cgc find <item> <x> <y> <z> [world] [radius]",
                    "Which containers near you hold an item; they glow for a few seconds.",
                    List.of("Lists the containers within find-radius blocks (default 32) holding an item, nearest first,"
                                    + " counting items inside shulker boxes too. They glow for you for"
                                    + " find-highlight-seconds (default 10).",
                            "Add a radius to look farther or nearer (/cgc find birch log 50), up to find-max-radius"
                                    + " (default 64) for players; only chunks that are loaded are searched. A number that ends"
                                    + " the item's name (music disc 13) is part of it; /cgc find music disc 13 50 is that disc"
                                    + " within 50 blocks.",
                            "An enchantment finds the books and gear that have it: /cgc find looting, or"
                                    + " /cgc find looting_3 for level III only."
                                    + " /cgc find mending books leaves out gear.",
                            "Search for anything a sign label takes: an item (birch log), a group (logs), a pattern"
                                    + " (*_log) or a tag (#minecraft:logs).",
                            "An item name finds just that item (torch: not copper or soul torches); an \"Also nearby\""
                                    + " line then names other items with the word in their name, and *torch* finds them all.",
                            "It only looks in GriefPrevention claims you own (a locked container only if it's in your claim or you've opened it with its key); the server can"
                                    + " allow unclaimed containers and claims where you have container trust too.")),
            new Entry("stats", "/cgc stats", "/cgc stats",
                    "How much golems have sorted: today, the last 7 days, all time.",
                    List.of("Players see what golems put into chests in their own claims: today, the last 7 days"
                                    + " and all time.",
                            "Without GriefPrevention everyone sees the server's numbers.",
                            "Admins (coppergolemclerk.allclaims) also see the whole server's numbers, the most-sorted"
                                    + " items and the busiest claims.",
                            "Players are also told what golems sorted while they were away when they join (join-summary).")),
            new Entry("getmanual", "/cgc getmanual", "/cgc getmanual <player>",
                    "Get a book that explains how to sort with copper golems.",
                    List.of("Puts the Copper Golem Manual in your inventory: setting up, sign labels, furnaces and"
                                    + " the commands you can use, as this server is set up.",
                            "If you already have one, it's brought up to date instead of giving you a second one.",
                            "Admins can give it to someone else: /cgc getmanual <player>.")),
            new Entry("reload", "/cgc reload", "/cgc reload",
                    "Reload config.yml and groups.yml.",
                    List.of("Reads plugins/CopperGolemClerk/config.yml (settings) and groups.yml (item groups) again.",
                            "If either file has a mistake, nothing changes and you're told which line to fix.")),
            new Entry("settings", "/cgc settings [all | <setting>]", "/cgc settings [all | <setting>]",
                    "Settings that differ from this version's defaults.",
                    List.of("Lists the settings in config.yml that aren't at this version's default, and why that may matter:",
                            "- still at an old default: upgrading keeps your values, so a default that changed"
                                    + " stays the old one until you change it",
                            "- not a setting (a typo?), with the nearest real name; no longer used; or missing"
                                    + " from the file (the default is used)",
                            "- problems the console reported when config.yml was last loaded",
                            "- the settings you changed, each with its default",
                            "/cgc settings all lists every setting. /cgc settings <setting> shows one, with its"
                                    + " explanation from config.yml.",
                            "Item groups and group-aliases aren't included: see /cgc groups.")),
            new Entry("config", "/cgc config <setting> <value>", "/cgc config <setting> <value>",
                    "Change one setting in config.yml, in game.",
                    List.of("Changes one setting in config.yml and applies it at once, like /cgc reload.",
                            "Only that line changes: other lines and comments stay. A setting missing from"
                                    + " the file is added at the end.",
                            "Values: true or false (on, off, yes, no work too), a whole number, or a list like"
                                    + " coal, charcoal (none for an empty list).",
                            "default puts the default back. /cgc config <setting> shows the setting.",
                            "A value the plugin refuses (carry-amount 99) is put back, and you see the warning.",
                            "A config.yml with a YAML mistake is left alone: fix it, then /cgc reload.",
                            "Item groups and group-aliases are in groups.yml: edit that file.")),
            new Entry("groups", "/cgc groups [<group> | item <item>]", "/cgc groups [<group> | item <item>]",
                    "Your item groups compared with this version's built-in ones.",
                    List.of("Upgrading never changes the groups in groups.yml, so a server keeps the groups it started"
                                    + " with. This shows:",
                            "- problems the console reported when the groups were loaded: entries that match no item,"
                                    + " group-aliases that point to no group, names signs can't use",
                            "- items you put in more than one group (other than the built-in ones), and which group"
                                    + " golems prefer for them: the one with the fewest items",
                            "- built-in groups you don't have (and older names you have instead), built-in groups"
                                    + " with other items, and your own groups",
                            "/cgc groups <group> lists one group's items, its entries, its sign label and what it"
                                    + " shares with other groups. /cgc groups item <item> shows which groups an item is in.")),
            new Entry("version", "/cgc version", "/cgc version",
                    "The installed version, and whether a newer release is out.",
                    List.of("Shows the installed version and checks GitHub for a newer release for this server.",
                            "Admins are also told about a new release when they join, once per release,",
                            "and it's logged. The check runs weekly; turn it off with update-check: false.",
                            "Nothing is downloaded: install a new version yourself.")),
            new Entry("help", "/cgc help", "/cgc help",
                    "This list. /cgc help <command> explains one command.",
                    List.of("/cgc help lists the commands; /cgc help <command> explains one.")));

    static List<String> names() {
        return ENTRIES.stream().map(Entry::name).toList();
    }

    /** The command list, or one command's details when topic names one: only commands this sender may use. */
    static void send(CommandSender sender, String topic, java.util.function.Predicate<String> mayUse) {
        boolean player = sender instanceof Player;
        if (topic != null) {
            String wanted = topic.toLowerCase(Locale.ROOT);
            for (Entry e : ENTRIES) {
                if (e.name().equals(wanted) && mayUse.test(e.name())) {
                    sender.sendMessage(Component.text(player ? e.usage() : e.consoleUsage(), NamedTextColor.GOLD)
                            .append(Component.text(": " + e.summary(), NamedTextColor.WHITE)));
                    for (String line : e.details()) {
                        sender.sendMessage(Component.text("  " + line, NamedTextColor.GRAY));
                    }
                    if (!player && e.consoleUsage().contains("<x>")) {
                        sender.sendMessage(Component.text("  From the console, give the position to check.",
                                NamedTextColor.GRAY));
                    }
                    return;
                }
            }
            sender.sendMessage(Component.text("No command named '" + topic + "'. Commands: "
                    + String.join(", ", names()) + ".", NamedTextColor.RED));
            return;
        }
        sender.sendMessage(Component.text("Copper Golem Clerk commands (/cgc or /coppergolemclerk):",
                NamedTextColor.GOLD));
        for (Entry e : ENTRIES) {
            if (!mayUse.test(e.name())) {
                continue;
            }
            String usage = player ? e.usage() : e.consoleUsage();
            Component name = Component.text(usage, NamedTextColor.AQUA);
            if (player) {
                name = name.clickEvent(ClickEvent.suggestCommand(e.usage() + (e.name().equals("help") ? " " : "")))
                        .hoverEvent(HoverEvent.showText(Component.text("Click to type it; /cgc help "
                                + e.name() + " for more")));
            }
            sender.sendMessage(Component.text("  ").append(name)
                    .append(Component.text(" - " + e.summary(), NamedTextColor.GRAY)));
        }
    }

    private HelpText() {
    }
}
