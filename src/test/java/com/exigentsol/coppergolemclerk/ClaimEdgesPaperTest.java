package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.exigentsol.coppergolemclerk.ClaimsPaperTest.RichClaim;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.CopperGolem;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Claims where they decide something: furnace work (furnace-trusted-claims), whose golems a player sees, and what
 *  happens when GriefPrevention is installed but can't be read. West (x < 10) and east (x >= 20) are claims; between is free. */
class ClaimEdgesPaperTest extends PaperTest {

    private final RichClaim west = new RichClaim(UUID.randomUUID());
    private final RichClaim east = new RichClaim(UUID.randomUUID());

    private GriefPrevention gp() {
        GriefPrevention gp = MockBukkit.loadWith(GriefPrevention.class,
                new PluginDescriptionFile("GriefPrevention", "1", GriefPrevention.class.getName()));
        plugin.claims().reset();
        west.id = 1L;
        east.id = 2L;
        gp.dataStore.claims = l -> l.getBlockX() < 10 ? west : l.getBlockX() >= 20 ? east : null;
        return gp;
    }

    private void failing(GriefPrevention gp) {
        gp.dataStore.claims = l -> {
            throw new IllegalStateException("store");
        };
    }

    /** A golem at x whose copper chest is at homeX. */
    private CopperGolem golemFrom(int x, int homeX) {
        CopperGolem golem = golem(x, 0);
        golem.getPersistentDataContainer().set(new NamespacedKey(plugin, "home"), PersistentDataType.STRING,
                "world;" + homeX + ";" + FLOOR + ";0");
        return golem;
    }

    private boolean allows(CopperGolem golem, Block block) {
        return plugin.sortListener().furnaces().claimAllows(golem, block);
    }

    private static List<String> said(PlayerMock p) {
        List<String> out = new ArrayList<>();
        for (String m = p.nextMessage(); m != null; m = p.nextMessage()) {
            out.add(m.replaceAll("§.", ""));
        }
        return out;
    }

    private static ItemStack looting() {
        ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
        book.editMeta(EnchantmentStorageMeta.class, m -> m.addStoredEnchant(Enchantment.LOOTING, 3, true));
        return book;
    }

    // ---- furnace work

    @Test
    void golemsWorkFurnacesInTheirCopperChestsClaimOnly() {
        gp();
        assertTrue(plugin.furnaceTrustedClaims(), "on by default; nobody trusts anyone here");
        CopperGolem golem = golemFrom(25, 0); // standing in the east, from the west
        assertTrue(allows(golem, chest(5, 0)), "the same claim as its copper chest");
        assertFalse(allows(golem, chest(25, 3)), "where it stands doesn't matter");
        assertFalse(allows(golem, chest(15, 0)), "unclaimed land");
        CopperGolem free = golemFrom(5, 15);
        assertTrue(allows(free, chest(14, 0)), "both unclaimed");
        assertFalse(allows(free, chest(5, 3)));
    }

    @Test
    void aGolemWithoutAKnownCopperChestGoesByWhereItIs() {
        gp();
        assertTrue(allows(golem(5, 0), chest(3, 3)));
        assertFalse(allows(golem(5, 0), chest(25, 3)));
    }

    @Test
    void trustedClaimsNeedsContainerTrustForTheOwnerOfTheGolemsClaim() {
        gp();
        CopperGolem golem = golemFrom(5, 0);
        Block theirs = chest(25, 0);
        east.containerTrust.add(west.owner);
        assertNull(setting("furnace-trusted-claims", "false"));
        assertFalse(allows(golem, theirs), "trust doesn't count while furnace-trusted-claims is off");
        assertNull(setting("furnace-trusted-claims", "true"));
        assertTrue(allows(golem, theirs), "trusted");
        assertFalse(allows(golem, chest(15, 0)), "unclaimed land has nobody to trust them");
        east.containerTrust.clear();
        assertFalse(allows(golem, theirs), "not trusted");
        east.owner = west.owner;
        assertTrue(allows(golem, theirs), "another claim of the same owner");
    }

    @Test
    void trustedClaimsNeedsAnOwner() {
        gp();
        east.containerTrust.add(west.owner);
        assertFalse(allows(golemFrom(15, 15), chest(25, 0)), "from unclaimed land: whose trust?");
        west.owner = null;
        assertFalse(allows(golemFrom(5, 0), chest(25, 0)), "from an admin claim");
    }

    @Test
    void noFurnaceWorkWhenGriefPreventionCantBeRead() {
        GriefPrevention gp = gp();
        CopperGolem golem = golemFrom(5, 0);
        Block near = chest(3, 3);
        assertTrue(allows(golem, near));
        failing(gp);
        assertFalse(allows(golem, near), "a failing lookup");
        GriefPrevention.instance = null;
        plugin.claims().reset();
        assertTrue(plugin.claims().present());
        assertFalse(allows(golem, near), "no lookup at all");
        assertTrue(plugin.sortListener().furnaces().claimAllows(null, near), "/cgc check has no golem");
    }

    // ---- whose golems a player sees

    @Test
    void playersSeeGolemsInTheirClaimAndThoseWhoseCopperChestIsInIt() {
        gp();
        PlayerMock owner = server.addPlayer();
        west.owner = owner.getUniqueId();
        owner.teleport(block(0, 0).getLocation());
        golemFrom(3, 3).customName(net.kyori.adventure.text.Component.text("Inside"));
        golemFrom(15, 2).customName(net.kyori.adventure.text.Component.text("Strayed"));
        golemFrom(16, 30).customName(net.kyori.adventure.text.Component.text("Stranger"));
        golemFrom(5, 30).customName(net.kyori.adventure.text.Component.text("Visitor"));
        golem(17, 0).customName(net.kyori.adventure.text.Component.text("Homeless"));
        said(owner);
        new GolemFinder(plugin).report(owner, false, null);
        String told = String.join("\n", said(owner));
        assertTrue(told.contains("Inside"), told);
        assertTrue(told.contains("Strayed"), "outside the claim, its copper chest inside: " + told);
        assertTrue(told.contains("Visitor"), "someone else's golem in the claim: " + told);
        assertFalse(told.contains("Stranger"), told);
        assertFalse(told.contains("Homeless"), told);
    }

    @Test
    void noGolemsAreShownWhenClaimsCantBeRead() {
        GriefPrevention gp = gp();
        PlayerMock owner = server.addPlayer();
        west.owner = owner.getUniqueId();
        owner.teleport(block(0, 0).getLocation());
        golemFrom(3, 3);
        failing(gp);
        said(owner);
        new GolemFinder(plugin).report(owner, false, null);
        assertEquals(List.of("No copper golems in world in or belonging to your claims."), said(owner));
    }

    // ---- /cgc find

    @Test
    void findHidesEverythingWhenTheClaimLookupFails() {
        GriefPrevention gp = gp();
        assertNull(setting("find-outside-own-claims", "true"));
        PlayerMock p = server.addPlayer();
        p.teleport(block(0, 0).getLocation());
        chest(15, 0, item(Material.DIAMOND, 2)); // unclaimed
        said(p);
        plugin.findItems(p, "diamond", p.getLocation());
        assertTrue(said(p).getFirst().startsWith("2 diamond in 1 container"));
        failing(gp);
        PlayerMock other = server.addPlayer(); // no cooldown
        other.teleport(block(0, 0).getLocation());
        said(other);
        plugin.findItems(other, "diamond", other.getLocation());
        assertEquals(List.of("No diamond in containers within 32 blocks that you can open."), said(other));
    }

    @Test
    void enchantmentsAreFoundInOwnClaimsOnlyAndNothingHintsAtOthers() {
        gp();
        PlayerMock p = server.addPlayer();
        west.owner = p.getUniqueId();
        p.teleport(block(0, 0).getLocation());
        chest(3, 0, looting());
        chest(25, 0, looting(), looting());
        said(p);
        plugin.findItems(p, "looting", p.getLocation());
        List<String> told = said(p);
        assertTrue(told.getFirst().startsWith("1 book with Looting in 1 container within 32 blocks"), told.toString());
        assertEquals(2, told.size(), told.toString());
        PlayerMock other = server.addPlayer();
        other.teleport(block(0, 0).getLocation());
        said(other);
        plugin.findItems(other, "looting", other.getLocation());
        assertEquals(List.of("No books or gear with Looting in containers within 32 blocks in your claims."), said(other));
    }

    @Test
    void enchantedBooksInALockedChestStayHidden() {
        assertNull(setting("find-outside-own-claims", "true"));
        PlayerMock p = server.addPlayer();
        p.teleport(block(0, 0).getLocation());
        Block locked = chest(3, 0);
        lock(locked.getState());
        inv(locked).addItem(looting());
        said(p);
        plugin.findItems(p, "looting", p.getLocation());
        assertEquals(List.of("No books or gear with Looting in containers within 32 blocks that you can open."), said(p));
    }

    @Test
    void anAdminClaimIsNobodys() {
        GriefPrevention gp = gp();
        gp.dataStore.claims = l -> new Claim(null);
        PlayerMock p = server.addPlayer();
        p.teleport(block(0, 0).getLocation());
        chest(3, 0, looting());
        said(p);
        plugin.findItems(p, "looting", p.getLocation());
        assertEquals(List.of("No books or gear with Looting in containers within 32 blocks in your claims."), said(p));
    }
}
