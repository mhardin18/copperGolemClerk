package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** avoid-trapdoors finds the trapdoor path types by 26.3's names and by 26.4's. */
class GolemPathsTypesTest {

    /** Stand-ins for the server's PathType on each version (only the names matter). */
    enum PathType263 { WALKABLE, TRAPDOOR, ON_TOP_OF_TRAPDOOR }

    enum PathType264 { WALKABLE, DROP_DOWN, ON_TOP_OF_DROP_DOWN }

    enum Neither { WALKABLE }

    @Test
    void the263NamesAreFound() {
        assertEquals(PathType263.TRAPDOOR, GolemPaths.enumValue(PathType263.class, GolemPaths.TRAPDOOR_TYPES[0]));
        assertEquals(PathType263.ON_TOP_OF_TRAPDOOR, GolemPaths.enumValue(PathType263.class, GolemPaths.TRAPDOOR_TYPES[1]));
    }

    @Test
    void the264NamesAreFound() {
        assertEquals(PathType264.DROP_DOWN, GolemPaths.enumValue(PathType264.class, GolemPaths.TRAPDOOR_TYPES[0]));
        assertEquals(PathType264.ON_TOP_OF_DROP_DOWN, GolemPaths.enumValue(PathType264.class, GolemPaths.TRAPDOOR_TYPES[1]));
    }

    @Test
    void neitherNameFailsSoTheFeatureIsTurnedOffWithAWarning() {
        assertThrows(IllegalArgumentException.class, () -> GolemPaths.enumValue(Neither.class, GolemPaths.TRAPDOOR_TYPES[0]));
    }
}
