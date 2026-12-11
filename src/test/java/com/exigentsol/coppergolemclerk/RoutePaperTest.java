package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/** /cgc route: which chest golems at a container would take an item to, and why. */
class RoutePaperTest extends PaperTest {

    private CommandTargetPaperTest.Looker looker(Block at, Material held) {
        var p = new CommandTargetPaperTest.Looker(server, "Router");
        server.addPlayer(p);
        p.target = at;
        if (held != null) {
            p.getInventory().setItemInMainHand(item(held, 1));
        }
        return p;
    }

    private List<String> run(CommandSender p, String line) {
        assertTrue(server.dispatchCommand(p, line));
        return CommandDispatchPaperTest.drain(p);
    }

    private static String all(List<String> told) {
        return String.join("\n", told);
    }

    @Test
    void aLabelledChestBeatsAnUnlabelledGroupChest() {
        Block source = copperChest(0, 3);
        chest(8, 3, item(Material.BIRCH_LOG, 1));       // group match, near
        Block labelled = chest(20, 3);
        sign(labelled, "[oak log]");
        String told = all(run(looker(source, Material.OAK_LOG), "cgc route"));
        assertTrue(told.startsWith("Golems at 0 64 3 with oak log:"), told);
        assertTrue(told.contains("20 64 3, 20 blocks: "), told);
        assertFalse(told.contains("8 64 3, 8 blocks: ") && told.indexOf("8 64 3") < told.indexOf("Also match"), told);
        assertTrue(told.contains("Also match, but a more specific chest wins:\n  8 64 3, 8 blocks: "), told);
    }

    @Test
    void anExactChestBeatsAGroupChest() {
        Block source = copperChest(0, 3);
        chest(6, 3, item(Material.BIRCH_LOG, 1));
        chest(15, 3, item(Material.OAK_LOG, 1));
        String told = all(run(looker(source, Material.OAK_LOG), "cgc route"));
        assertTrue(told.contains("They take it to a matching chest:\n  15 64 3, 15 blocks: "), told);
        assertTrue(told.contains("Also match, but a more specific chest wins:\n  6 64 3"), told);
    }

    @Test
    void anEmptyChestIsOnlyUsedWhenNothingMatches() {
        Block source = copperChest(0, 3);
        chest(5, 3);                                     // empty
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("an empty chest (no chest matches)"), told);
        assertTrue(told.contains("5 64 3, 5 blocks: "), told);

        chest(10, 3, item(Material.DIAMOND, 1));
        told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("a matching chest:\n  10 64 3"), told);
        assertFalse(told.contains("empty chest"), told);
    }

    @Test
    void overflowAndEmptyFollowOverflowBeforeEmpty() {
        Block source = copperChest(0, 3);
        chest(5, 3);
        Block overflow = chest(12, 3);
        sign(overflow, "[Overflow]");
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("an overflow chest (no chest matches):\n  12 64 3"), told);
        assertEquals(null, setting("overflow-before-empty", "false"));
        told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("an empty chest (no chest matches):\n  5 64 3"), told);
        assertEquals(null, setting("allow-empty-chests", "false"));
        told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("an overflow chest"), "empty chests are off: " + told);
    }

    @Test
    void tiedChestsAreListedNearestFirst() {
        Block source = copperChest(0, 3);
        chest(9, 3, item(Material.DIAMOND, 1));
        chest(4, 3, item(Material.DIAMOND, 1));
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("2 tie, and vanilla picks the nearest one it hasn't tried"), told);
        assertTrue(told.indexOf("4 64 3") < told.indexOf("9 64 3"), told);
    }

    @Test
    void aFullMatchingChestIsSkippedWithItsReason() {
        Block source = copperChest(0, 3);
        Block full = chest(7, 3);
        sign(full, "[diamond]");
        for (int i = 0; i < 27; i++) {
            inv(full).addItem(item(Material.STONE, 64));
        }
        chest(14, 3, item(Material.DIAMOND, 1));
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("Skipped, no room:\n  7 64 3, 7 blocks: "), told);
        assertTrue(told.contains("14 64 3, 14 blocks: "), told);
    }

    @Test
    void anItemWithNoHomeSaysSoAndSuggestsALabel() {
        Block source = copperChest(0, 3);
        chest(5, 3, item(Material.STONE, 1));
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("No chest in range takes diamond (search-distance 32)."), told);
        assertTrue(told.contains("Label a chest for it") && told.contains("return-unsortable-items"), told);
    }

    @Test
    void aFarUnlabelledChestGetsAHint() {
        Block source = copperChest(0, 3);
        chest(25, 3, item(Material.DIAMOND, 1));
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("That chest has no label. Label a chest nearer for diamond to keep it closer."), told);
        Block labelled = chest(26, 3);
        sign(labelled, "[diamond]");
        told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertFalse(told.contains("That chest has no label"), told);
    }

    @Test
    void anItemNamedOnTheCommandLineReplacesTheHeldOne() {
        Block source = copperChest(0, 3);
        chest(5, 3, item(Material.EMERALD, 1));
        var p = looker(source, Material.DIAMOND);
        assertTrue(all(run(p, "cgc route EMERALD")).contains("with emerald:"));
        assertTrue(all(run(p, "cgc route emerald")).contains("5 64 3, 5 blocks: "));
        assertEquals(List.of("No item named 'nonsense'."), run(p, "cgc route nonsense"));
    }

    @Test
    void routeNeedsAContainerAndAnItem() {
        var p = looker(null, Material.DIAMOND);
        assertEquals(List.of("Look at a chest to see where golems at it would take an item."), run(p, "cgc route"));
        var q = looker(copperChest(0, 3), null);
        assertEquals(List.of("Hold an item, or name one: /cgc route <item>."), run(q, "cgc route"));
    }

    @Test
    void routeRefusesAContainerThePlayerCouldntOpen() {
        MockBukkit.loadWith(GriefPrevention.class, new PluginDescriptionFile("GriefPrevention", "1", GriefPrevention.class.getName()));
        plugin.claims().reset();
        GriefPrevention.instance.dataStore.claims = l -> new Claim(UUID.randomUUID());
        var p = looker(copperChest(0, 3), Material.DIAMOND);
        assertEquals(List.of("You can't open that container (locked, or in someone else's claim), so you can't route from it either."),
                run(p, "cgc route"));
        p.addAttachment(plugin, Claims.ALL_CLAIMS, true);
        assertTrue(run(p, "cgc route").getFirst().startsWith("Golems at 0 64 3"));
    }

    @Test
    void consoleGivesAPositionAndAnItem() {
        copperChest(0, 3);
        chest(5, 3, item(Material.DIAMOND, 1));
        var console = server.getConsoleSender();
        String told = all(run(console, "cgc route 0 64 3 diamond"));
        assertTrue(told.contains("Golems at 0 64 3 with diamond:") && told.contains("5 64 3, 5 blocks: "), told);
        assertTrue(all(run(console, "cgc route 0 64 3 world emerald")).contains("with emerald:"));
    }

    @Test
    void aMatchingChestBeyondVanillaReachIsNotTheChoiceWhileANearOneExists() {
        assertNull(setting("deliver-reach", "4"));
        Block source = copperChest(0, 3);
        sign(chest(6, 3), "[diamond]");
        Block high = container(12, 64 + 3, 3, Material.CHEST);
        sign(high, "[diamond]");
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("They take it to a matching chest:\n  6 64 3, 6 blocks: "), told);
        assertFalse(told.contains("12 67 3") && told.indexOf("12 67 3") < told.indexOf("Also qualify"), told);
        assertTrue(told.contains("Also qualify, but out of vanilla's reach"), told);
        assertTrue(told.contains("12 67 3"), told);
        assertTrue(told.contains("may skip it for a while"), told);
    }

    @Test
    void aChestBeyondVanillaReachIsTheChoiceWhenNothingNearerQualifies() {
        assertNull(setting("deliver-reach", "4"));
        Block source = copperChest(0, 3);
        Block high = container(12, 64 + 3, 3, Material.CHEST);
        sign(high, "[diamond]");
        String told = all(run(looker(source, Material.DIAMOND), "cgc route"));
        assertTrue(told.contains("out of vanilla's reach (nothing nearer qualifies") && told.contains("12 67 3"), told);
    }

    private void hopperInto(Block chest, org.bukkit.block.BlockFace from) {
        Block b = chest.getRelative(from);
        b.setType(Material.HOPPER);
        org.bukkit.block.data.type.Hopper data = (org.bukkit.block.data.type.Hopper) b.getBlockData();
        data.setFacing(from.getOppositeFace());
        b.setBlockData(data);
    }

    @Test
    void aHopperFedChestIsListedAsSkipped() {
        // The sugar cane farm's chest: same group as pumpkins, but a hopper fills it.
        Block source = copperChest(0, 3);
        Block farm = chest(8, 3, item(Material.SUGAR_CANE, 10));
        hopperInto(farm, org.bukkit.block.BlockFace.UP);
        String told = all(run(looker(source, Material.PUMPKIN), "cgc route"));
        assertTrue(told.contains("No chest in range takes pumpkin"), told);
        assertTrue(told.contains("Skipped, a hopper fills it (hopper-fed-chests: labels-only; add a label to have golems fill it too):\n"
                + "  8 64 3, 8 blocks"), told);

        // A label makes it a destination again, and it's no longer listed as skipped.
        sign(farm, "[farming]");
        told = all(run(looker(source, Material.PUMPKIN), "cgc route"));
        assertTrue(told.contains("They take it to a matching chest:\n  8 64 3, 8 blocks: "), told);
        assertFalse(told.contains("a hopper fills it"), told);
    }

    @Test
    void hopperFedChestsAreNotSkippedWithAny() {
        assertNull(setting("hopper-fed-chests", "any"));
        Block source = copperChest(0, 3);
        Block farm = chest(8, 3, item(Material.SUGAR_CANE, 10));
        hopperInto(farm, org.bukkit.block.BlockFace.UP);
        String told = all(run(looker(source, Material.PUMPKIN), "cgc route"));
        assertTrue(told.contains("They take it to a matching chest:\n  8 64 3, 8 blocks: "), told);
        assertFalse(told.contains("a hopper fills it"), told);
    }

    @Test
    void routeRefusesANonContainerBothWays() {
        Block stone = world.getBlockAt(2, 64, 2);
        stone.setType(Material.STONE);
        var p = looker(stone, Material.DIAMOND);
        assertEquals(List.of("Look at a chest to see where golems at it would take an item."), run(p, "cgc route"));
        assertEquals(List.of("Look at a chest to see where golems at it would take an item."),
                run(server.getConsoleSender(), "cgc route 2 64 2 diamond"));
    }
}
