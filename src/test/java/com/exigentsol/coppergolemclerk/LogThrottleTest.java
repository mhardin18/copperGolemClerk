package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LogThrottleTest {

    @Test
    void oncePerWindowPerKeyWithTheNumberHeldBack() {
        LogThrottle t = new LogThrottle(60_000, 100);
        assertEquals(0, t.admit("a", 0), "first time: let through");
        assertEquals(-1, t.admit("a", 1_000));
        assertEquals(-1, t.admit("a", 59_999));
        assertEquals(0, t.admit("b", 2_000), "another key has its own window");
        assertEquals(2, t.admit("a", 60_000), "a window later: let through, with the 2 held back");
        assertEquals(-1, t.admit("a", 60_001));
        assertEquals(1, t.admit("a", 200_000));
    }

    @Test
    void theLeastRecentlyUsedKeysAreForgotten() {
        LogThrottle t = new LogThrottle(60_000, 2);
        t.admit("a", 0);
        t.admit("b", 0);
        t.admit("c", 0); // "a" is forgotten
        assertEquals(0, t.admit("a", 1), "forgotten: logged again");
        assertEquals(-1, t.admit("c", 1));
    }

    @Test
    void heldNote() {
        assertEquals("", LogThrottle.heldNote(0));
        assertEquals(" (3 more like it since it was last logged)", LogThrottle.heldNote(3));
    }
}
