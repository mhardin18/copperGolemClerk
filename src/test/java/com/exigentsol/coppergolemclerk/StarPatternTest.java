package com.exigentsol.coppergolemclerk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Star patterns in labels and groups ([*_log], [st*ne]) are matched by hand, not by regex. */
class StarPatternTest {

    @Test
    void matchesLikeTheOldRegexDid() {
        String[] patterns = {"*_LOG", "ST*NE", "*", "**", "OAK_*", "*_*_*", "A*B*C", "*ORE", "DIAMOND", "*Q", "*A*"};
        String[] names = {"OAK_LOG", "STONE", "STONE_BRICKS", "OAK_PLANKS", "IRON_ORE", "DEEPSLATE_IRON_ORE", "DIAMOND", "",
                "ABC", "AXBXC", "AC", "Q", "QQ", "BAMBOO", "A_B_C"};
        for (String p : patterns) {
            Pattern regex = Pattern.compile(Pattern.quote(p).replace("*", "\\E.*\\Q"));
            for (String n : names) {
                assertTrue(regex.matcher(n).matches() == ItemGroups.globMatches(p, n), p + " vs " + n);
            }
        }
    }

    @Test
    void manyStarsInARowDoNotHoldTheServer() {
        assertTimeoutPreemptively(Duration.ofMillis(500), () -> {
            for (int i = 0; i < 2000; i++) { // about every item name
                assertFalse(ItemGroups.globMatches("*********************Q", "DEEPSLATE_DIAMOND_ORE_AND_MORE"));
                assertFalse(ItemGroups.globMatches("*A*A*A*A*A*A*A*A*A*A*A*Q", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"));
            }
        });
    }
}
