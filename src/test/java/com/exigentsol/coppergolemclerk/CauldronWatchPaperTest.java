package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** avoid-cauldrons listens for mob moves only while a golem is near a filled cauldron. */
class CauldronWatchPaperTest extends PaperTest {

    GolemCauldrons cauldrons;

    @BeforeEach
    void watchForReal() {
        GolemCauldrons.listenAlways = false;
        cauldrons = new GolemCauldrons(plugin);
        cauldrons.setEnabled(true);
    }

    @Test
    void noGolemNearACauldronMeansNoMoveListener() {
        golem(0.5, 0.5);
        world.getBlockAt(20, FLOOR, 0).setType(Material.LAVA_CAULDRON); // further than WATCH_RADIUS
        assertFalse(cauldrons.listening(), "not before the first watch");
        cauldrons.watch();
        assertFalse(cauldrons.listening());
    }

    @Test
    void aGolemNearAFilledCauldronTurnsItOnAndLeavingTurnsItOff() {
        golem(0.5, 0.5);
        world.getBlockAt(3, FLOOR, 0).setType(Material.WATER_CAULDRON);
        cauldrons.watch();
        assertTrue(cauldrons.listening());
        world.getBlockAt(3, FLOOR, 0).setType(Material.AIR);
        CauldronIndex.clear();
        for (int i = 1; i < GolemCauldrons.QUIET_WATCHES; i++) {
            cauldrons.watch();
            assertTrue(cauldrons.listening(), "kept through a few quiet watches");
        }
        cauldrons.watch();
        assertFalse(cauldrons.listening());
    }

    @Test
    void anEmptyCauldronDoesNotCount() {
        golem(0.5, 0.5);
        world.getBlockAt(2, FLOOR, 0).setType(Material.CAULDRON);
        cauldrons.watch();
        assertFalse(cauldrons.listening());
    }

    @Test
    void turningTheSettingOffStopsListening() {
        golem(0.5, 0.5);
        world.getBlockAt(3, FLOOR, 0).setType(Material.LAVA_CAULDRON);
        cauldrons.watch();
        assertTrue(cauldrons.listening());
        cauldrons.setEnabled(false);
        assertFalse(cauldrons.listening());
        cauldrons.watch();
        assertFalse(cauldrons.listening(), "watch does nothing while avoid-cauldrons is off");
    }
}
