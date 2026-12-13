package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * Reports a player runs at their own chest name only chests they could open themselves: a chest in
 * someone else's claim is mentioned (golems do use it) but not where it is or what its labels say.
 */
class ReportPrivacyPaperTest extends PaperTest {

    private PlayerMock player;

    @BeforeEach
    void claimTheWest() {
        GriefPrevention gp = MockBukkit.loadWith(GriefPrevention.class,
                new PluginDescriptionFile("GriefPrevention", "1", GriefPrevention.class.getName()));
        ClaimsPaperTest.RichClaim claim = new ClaimsPaperTest.RichClaim(UUID.randomUUID());
        claim.refusal = "That belongs to someone else.";
        gp.dataStore.claims = l -> l.getBlockX() < 20 ? claim : null; // x < 20 is another player's claim
        player = server.addPlayer();
        player.teleport(new Location(world, 30.5, FLOOR, 0.5));
    }

    private String said() {
        StringBuilder out = new StringBuilder();
        String line;
        while ((line = player.nextMessage()) != null) {
            out.append(line.replaceAll("§.", "")).append('\n');
        }
        return out.toString();
    }

    private Block theirDiamondChest() {
        Block theirs = chest(10, 0, item(Material.DIAMOND, 1));
        sign(theirs, "[diamond]");
        return theirs;
    }

    @Test
    void routeSaysGolemsUseAChestTheyCantOpenWithoutSayingWhere() {
        theirDiamondChest();
        Block mine = copperChest(24, 0);
        said();
        plugin.routeReport().report(player, mine, new ItemStack(Material.DIAMOND), b -> plugin.claims().seesInto(player, b));
        String out = said();
        assertTrue(out.contains(Claims.HIDDEN), out);
        assertFalse(out.contains("10 " + FLOOR + " 0"), out);
        assertFalse(out.contains("[diamond]"), out);
    }

    @Test
    void checkNamesNoRivalChestInSomeoneElsesClaim() {
        theirDiamondChest();
        Block mine = chest(24, 0, item(Material.DIAMOND, 1));
        said();
        new ChestReports(plugin).checkChest(player, mine, new ItemStack(Material.DIAMOND));
        String out = said();
        assertTrue(out.contains("more specific chest: " + Claims.HIDDEN), out);
        assertFalse(out.contains("10 " + FLOOR + " 0"), out);
    }

    @Test
    void overflowNamesNoFullChestInSomeoneElsesClaim() {
        Block theirs = theirDiamondChest();
        for (int i = 0; i < 27; i++) {
            inv(theirs).setItem(i, item(Material.DIAMOND, 64));
        }
        Block overflow = chest(24, 0, item(Material.DIAMOND, 3));
        sign(overflow, "[Overflow]");
        said();
        new ChestReports(plugin).overflow(player, player.getLocation(), s -> plugin.claims().mayOpen(player, s));
        String out = said();
        assertTrue(out.contains(Claims.HIDDEN), out);
        assertFalse(out.contains("10," + FLOOR + ",0"), out);
    }

    @Test
    void theConsoleAndAllClaimsPlayersStillSeeWhere() {
        Block theirs = theirDiamondChest();
        assertTrue(plugin.claims().seesInto(server.getConsoleSender(), theirs));
        assertFalse(plugin.claims().seesInto(player, theirs));
        player.addAttachment(plugin, Claims.ALL_CLAIMS, true);
        assertTrue(plugin.claims().seesInto(player, theirs));
    }
}
