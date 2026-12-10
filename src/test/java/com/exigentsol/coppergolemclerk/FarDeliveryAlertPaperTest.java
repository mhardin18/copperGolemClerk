package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** far-delivery-alerts: an item taken far from its copper chest into a chest no label chose. */
class FarDeliveryAlertPaperTest extends PaperTest {

    private static final Material LOG = Material.BIRCH_LOG;

    private PlayerMock admin() {
        PlayerMock p = server.addPlayer();
        p.setOp(true);
        p.addAttachment(plugin, Alerts.PERMISSION, true);
        return p;
    }

    private static String heard(PlayerMock p) {
        return AlertsMorePaperTest.drain(p);
    }

    private ScriptGolem golem(Block source) {
        ScriptGolem g = new ScriptGolem(server);
        g.setLocation(new Location(world, 0.5, FLOOR, 0.5));
        server.registerEntity(g);
        g.getEquipment().setItemInMainHand(new ItemStack(LOG, 4));
        plugin.sortListener().homes().startSearch(g, LOG, source);
        return g;
    }

    private void deliver(ScriptGolem g, Block dest, ChestMatcher.Kind kind) {
        plugin.sortListener().homes().alertIfFar(g, new ItemStack(LOG, 4), dest, Set.of(HomeFinder.Pos.of(dest)), kind);
    }

    @Test
    void alertsAboveTheDistance() {
        PlayerMock admin = admin();
        Block source = copperChest(0, 0);
        Block dest = chest(30, 0);
        deliver(golem(source), dest, ChestMatcher.Kind.EXACT);
        String text = heard(admin);
        assertTrue(text.contains("Golems took birch log 30 blocks from the copper chest at"), text);
        assertTrue(text.contains("to an unlabelled chest at"), text);
        assertTrue(text.contains("[No Golems]"), text);
    }

    @Test
    void measuresTheLargerOfTheTwoDistances() {
        PlayerMock admin = admin();
        deliver(golem(copperChest(0, 0)), chest(10, 40), ChestMatcher.Kind.EMPTY);
        assertTrue(heard(admin).contains(" 40 blocks "));
    }

    @Test
    void noAlertAtOrBelowTheDistance() {
        PlayerMock admin = admin();
        Block source = copperChest(0, 0);
        deliver(golem(source), chest(24, 0), ChestMatcher.Kind.GROUP);
        assertEquals("", heard(admin));
        setting("far-delivery-alerts", "10");
        deliver(golem(source), chest(0, 11), ChestMatcher.Kind.GROUP);
        assertTrue(heard(admin).contains(" 11 blocks "));
    }

    @Test
    void noAlertForLabelledChests() {
        PlayerMock admin = admin();
        Block source = copperChest(0, 0);
        ScriptGolem g = golem(source);
        deliver(g, chest(30, 0), ChestMatcher.Kind.LABEL_MATCH);
        deliver(g, chest(30, 3), ChestMatcher.Kind.OVERFLOW);
        assertEquals("", heard(admin));
    }

    @Test
    void zeroTurnsItOff() {
        PlayerMock admin = admin();
        setting("far-delivery-alerts", "0");
        deliver(golem(copperChest(0, 0)), chest(30, 0), ChestMatcher.Kind.EXACT);
        assertEquals("", heard(admin));
    }

    @Test
    void negativeIsWarnedAboutAndUsesTheDefault() {
        setting("far-delivery-alerts", "-3");
        assertEquals(24, plugin.farDeliveryAlerts());
    }

    @Test
    void noSourceMeansNoAlert() {
        PlayerMock admin = admin();
        ScriptGolem g = new ScriptGolem(server);
        g.setLocation(new Location(world, 0.5, FLOOR, 0.5));
        server.registerEntity(g);
        deliver(g, chest(30, 0), ChestMatcher.Kind.EXACT);
        assertEquals("", heard(admin));
    }

    @Test
    void cooldownSuppressesARepeatPerChestAndItem() {
        PlayerMock admin = admin();
        Block source = copperChest(0, 0);
        Block dest = chest(30, 0);
        ScriptGolem g = golem(source);
        deliver(g, dest, ChestMatcher.Kind.EXACT);
        assertTrue(heard(admin).contains("Golems took"));
        deliver(g, dest, ChestMatcher.Kind.EXACT);
        assertEquals("", heard(admin));
        deliver(g, chest(30, 5), ChestMatcher.Kind.EXACT); // another chest is its own alert
        assertTrue(heard(admin).contains("Golems took"));
    }

    @Test
    void noAlertWhenTheSourceIsNotACopperChest() {
        PlayerMock admin = admin();
        Block furnace = container(0, FLOOR, 0, Material.FURNACE);
        Block overflow = chest(0, 4); // a plain chest (say an [Overflow] one)
        deliver(golem(furnace), chest(30, 0), ChestMatcher.Kind.EXACT);
        deliver(golem(overflow), chest(30, 1), ChestMatcher.Kind.EXACT);
        assertEquals("", heard(admin));
    }

    @Test
    void alertsWhenTheGolemTookTheItemFromACopperChestItself() {
        // Vanilla pickup: no startSearch, the search starts beside the copper chest.
        PlayerMock admin = admin();
        copperChest(0, 0);
        ScriptGolem g = new ScriptGolem(server);
        g.setLocation(new Location(world, 0.5, FLOOR, 1.5));
        server.registerEntity(g);
        g.getEquipment().setItemInMainHand(new ItemStack(LOG, 4));
        plugin.sortListener().homes().track(g, LOG);
        deliver(g, chest(30, 0), ChestMatcher.Kind.EXACT);
        assertTrue(heard(admin).contains("Golems took birch log 30 blocks from the copper chest at"));
    }

    @Test
    void noAlertWhenNoCopperChestWasBesideTheGolem() {
        PlayerMock admin = admin();
        copperChest(0, 0);
        ScriptGolem g = new ScriptGolem(server);
        g.setLocation(new Location(world, 0.5, FLOOR, 10.5)); // 10 blocks from it
        server.registerEntity(g);
        g.getEquipment().setItemInMainHand(new ItemStack(LOG, 4));
        plugin.sortListener().homes().track(g, LOG);
        deliver(g, chest(30, 0), ChestMatcher.Kind.EXACT);
        assertEquals("", heard(admin));
    }

    @Test
    void sortEventAlertsOnlyWhenTheItemFits() {
        PlayerMock admin = admin();
        ScriptGolem g = golem(copperChest(0, 0));
        ItemStack[] full = new ItemStack[27];
        java.util.Arrays.fill(full, new ItemStack(Material.STONE, 64));
        Block packed = chest(30, 0, full);
        Block roomy = chest(30, 5);
        sortEvent(g, packed);
        assertEquals("", heard(admin));
        sortEvent(g, roomy);
        assertTrue(heard(admin).contains("Golems took"));
    }

    private void sortEvent(ScriptGolem g, Block dest) {
        server.getPluginManager().callEvent(new io.papermc.paper.event.entity.ItemTransportingEntitySortEvent(
                g, new ItemStack(LOG, 4), ((org.bukkit.block.Container) dest.getState()).getInventory()));
    }
}
