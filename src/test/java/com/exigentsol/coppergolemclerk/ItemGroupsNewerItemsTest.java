package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Items from a newer Minecraft named in groups.yml are skipped quietly on an older server. */
class ItemGroupsNewerItemsTest {

    @Test
    void newerItemsAndPatternsThatOnlyMatchThemAreRecognised() {
        assertTrue(ItemGroups.onlyNewerItems("ICICLE"));
        assertTrue(ItemGroups.onlyNewerItems("minecraft:icicle"));
        assertTrue(ItemGroups.onlyNewerItems("SNOW_BRICK*"));
        assertFalse(ItemGroups.onlyNewerItems("ICICEL"), "a typo still warns");
        assertFalse(ItemGroups.onlyNewerItems("NOPE*"), "a pattern matching nothing at all still warns");
        assertFalse(ItemGroups.onlyNewerItems("#minecraft:logs"));
        assertFalse(ItemGroups.onlyNewerItems("@fuel"));
    }
}
