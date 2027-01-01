package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.CopperGolem;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

/** Putting an item back: chests that take only part of it, are locked, closed to golems or full. Nothing may get lost. */
class ReturnsMorePaperTest extends PaperTest {

    private CopperGolem holding(Material type, int amount) {
        CopperGolem golem = statefulGolem(4, 2);
        golem.getEquipment().setItemInMainHand(item(type, amount));
        return golem;
    }

    private int held(CopperGolem golem) {
        ItemStack hand = golem.getEquipment().getItemInMainHand();
        return hand.isEmpty() ? 0 : hand.getAmount();
    }

    private int in(Block chest, Material type) {
        return inv(chest).all(type).values().stream().mapToInt(ItemStack::getAmount).sum();
    }

    /** Fill every slot with cobblestone, but leave room for this many dirt on one stack. */
    private Block almostFull(int x, int z, int room) {
        Block chest = copperChest(x, z);
        for (int i = 0; i < inv(chest).getSize(); i++) {
            inv(chest).setItem(i, item(Material.COBBLESTONE, 64));
        }
        if (room > 0) {
            inv(chest).setItem(0, item(Material.DIRT, 64 - room));
        }
        return chest;
    }

    private boolean back(CopperGolem golem, Block source) {
        return plugin.sortListener().returns().returnItem(golem, world, source == null ? null : HomeFinder.Pos.of(source));
    }

    @Test
    void whatDoesNotFitGoesToTheNextCopperChest() {
        Block source = almostFull(2, 0, 3);
        Block next = copperChest(8, 0);
        CopperGolem golem = holding(Material.DIRT, 10);
        assertTrue(back(golem, source));
        assertEquals(64, in(source, Material.DIRT), "3 more fitted");
        assertEquals(7, in(next, Material.DIRT), "the rest");
        assertEquals(0, held(golem));
    }

    @Test
    void whatFitsNowhereStaysInTheGolemsHand() {
        Block source = almostFull(2, 0, 3);
        almostFull(8, 0, 0);
        CopperGolem golem = holding(Material.DIRT, 10);
        assertFalse(back(golem, source));
        assertEquals(64, in(source, Material.DIRT));
        assertEquals(7, held(golem), "none lost");
    }

    @Test
    void aLockedSourceIsLeftAlone() {
        Block source = copperChest(2, 0);
        lock(source.getState());
        Block next = copperChest(8, 0);
        assertTrue(back(holding(Material.DIRT, 5), source));
        assertEquals(0, in(source, Material.DIRT));
        assertEquals(5, in(next, Material.DIRT));
    }

    @Test
    void aNoGolemsSourceIsLeftAloneAndWithoutAnotherTheGolemKeepsIt() {
        Block source = copperChest(2, 0);
        sign(source, "[No Golems]");
        CopperGolem golem = holding(Material.DIRT, 5);
        assertFalse(back(golem, source));
        assertEquals(0, in(source, Material.DIRT));
        assertEquals(5, held(golem));
    }

    @Test
    void itsOwnChestTakesItBackWhateverItsFilterSays() {
        Block source = copperChest(2, 0);
        sign(source, "[Only Logs]");
        assertTrue(back(holding(Material.DIRT, 5), source));
        assertEquals(5, in(source, Material.DIRT), "it came from there");
    }

    @Test
    void aSourceThatIsGoneIsSkipped() {
        Block source = copperChest(2, 0);
        source.setType(Material.STONE);
        Block next = copperChest(8, 0);
        assertTrue(back(holding(Material.DIRT, 5), source));
        assertEquals(5, in(next, Material.DIRT));
    }

    @Test
    void anEmptyHandHasNothingToReturn() {
        assertTrue(back(statefulGolem(4, 2), copperChest(2, 0)));
    }
}
