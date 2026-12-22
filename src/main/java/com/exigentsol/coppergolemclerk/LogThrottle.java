package com.exigentsol.coppergolemclerk;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Keeps a debug line that would repeat many times a second to once a window per key.
 *
 * A golem walking to a chest asks again and again whether it may target each chest it passes,
 * and with debug on each answer was a log line: 11,000 to 13,000 a day on a busy server, the
 * same line thousands of times, burying the lines that explain what golems did.
 */
final class LogThrottle {

    private final long windowMillis;
    private final int maxKeys;
    /** Per key: when it was last let through, and how many were held back since. */
    private final Map<Object, long[]> seen;

    LogThrottle(long windowMillis, int maxKeys) {
        this.windowMillis = windowMillis;
        this.maxKeys = maxKeys;
        this.seen = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Object, long[]> eldest) {
                return size() > LogThrottle.this.maxKeys;
            }
        };
    }

    /**
     * -1 if a line with this key was let through less than a window ago (hold this one back);
     * otherwise how many were held back since the last one let through (0 the first time).
     */
    int admit(Object key, long now) {
        long[] entry = seen.get(key);
        if (entry != null && now - entry[0] < windowMillis) {
            entry[1]++;
            return -1;
        }
        int held = entry == null ? 0 : (int) Math.min(Integer.MAX_VALUE, entry[1]);
        seen.put(key, new long[] {now, 0});
        return held;
    }

    /** " (N more like it since it was last logged)", or "" for none. */
    static String heldNote(int held) {
        return held <= 0 ? "" : " (" + held + " more like it since it was last logged)";
    }
}
