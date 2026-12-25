"""stats: /cgc stats counts what golems sort (each delivery once, though Paper asks twice)."""
import os
import re

from arena import SERVER, Trigger, expect, scenario

STATS_FILE = SERVER + "/plugins/CopperGolemClerk/stats.yml"


def today(c):
    reply = re.sub(r"§.", "", c.r.cmd("cgc stats"))
    m = re.search(r"today ([\d,]+)", reply)
    return int(m.group(1).replace(",", "")) if m else -1


@scenario("stats-counts-deliveries", "stats", 150, "A golem sorts 32 birch logs (two trips): /cgc stats' count for today goes up by exactly 32.", alone=True)
def _(c):
    before = today(c)
    c.chest("copper", 2, 10, [("birch_log", 16), ("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 10, 10)
    c.sign(10, 10, "[logs]")
    c.golem(4, 10)
    done = Trigger()

    def check():
        done.fire_when(lambda: c.count("logs", "birch_log") == 32, lambda: None)
        now = today(c)
        return [expect(c, "logs", "birch_log", 32), (done.since() > 8, "waited 8s after the last delivery"),
                (before >= 0, f"stats readable (before: {before})"),
                (now - before == 32, f"today went up by {now - before} (want 32)")]
    return check


@scenario("stats-saved", "stats", 400, "Stats are saved to stats.yml (every 5 minutes) with the items sorted.", alone=True)
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 4)], block="waxed_copper_chest")
    c.chest("logs", 10, 10)
    c.sign(10, 10, "[logs]")
    c.golem(4, 10)

    def check():
        text = open(STATS_FILE).read() if os.path.isfile(STATS_FILE) else ""
        return [("birch_log" in text, "stats.yml lists birch_log"), ("unclaimed" in text, "under unclaimed")]
    return check


@scenario("stats-partial-fit-counted-once", "stats", 180, "A golem carrying 16 birch logs reaches a [logs] chest with room for only 4; the other 12 go to a second [logs] chest. /cgc stats' count for today goes up by exactly 16 (each item once), not 28.", alone=True)
def _(c):
    before = today(c)
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("nearly", 7, 10, [("birch_log", 64)] * 26 + [("birch_log", 60)])
    c.sign(7, 10, "[logs]")
    c.chest("logs", 13, 10)
    c.sign(13, 10, "[logs]")
    c.golem(4, 10)
    done = Trigger()

    def check():
        done.fire_when(lambda: c.count("logs", "birch_log") == 12, lambda: None)
        now = today(c)
        return [expect(c, "nearly", "birch_log", 64 * 27), expect(c, "logs", "birch_log", 12),
                (done.since() > 8, "waited 8s after the last delivery"),
                (before >= 0, f"stats readable (before: {before})"),
                (now - before == 16, f"today went up by {now - before} (want 16)")]
    return check


@scenario("stats-quick-trips-all-counted", "stats", 180, "A copper chest and a [logs] chest a step apart: a golem is back at the [logs] chest with its next 16 logs within 10 seconds. /cgc stats' count for today goes up by exactly the 64 it sorted.", alone=True)
def _(c):
    before = today(c)
    c.chest("copper", 4, 10, [("birch_log", 64)], block="waxed_copper_chest")
    c.chest("logs", 6, 10)
    c.sign(6, 10, "[logs]")
    c.golem(5, 9)
    done = Trigger()

    def check():
        done.fire_when(lambda: c.count("logs", "birch_log") == 64, lambda: None)
        now = today(c)
        return [expect(c, "logs", "birch_log", 64), (done.since() > 8, "waited 8s after the last delivery"),
                (before >= 0, f"stats readable (before: {before})"),
                (now - before == 64, f"today went up by {now - before} (want 64)")]
    return check


@scenario("stats-paused-golem-counted-once", "stats", 600, "Three golems with no player nearby, so Paper pauses them, often halfway through putting logs away (Paper reports a delivery on arrival and when the items go in, then up to a minute apart). /cgc stats' count for today goes up by exactly the 144 logs sorted.", alone=True)
def _(c):
    before = today(c)
    for i, dz in enumerate((3, 10, 17)):
        c.chest("copper", 2, dz, [("birch_log", 48)], block="waxed_copper_chest")
        c.chest("logs", 14, dz)
        c.sign(14, dz, "[logs]")
        c.golem(4, dz, awake=False)
    done = Trigger()

    def check():
        done.fire_when(lambda: c.count("logs", "birch_log") == 144, lambda: None)
        now = today(c)
        return [expect(c, "logs", "birch_log", 144), (done.since() > 8, "waited 8s after the last delivery"),
                (before >= 0, f"stats readable (before: {before})"),
                (now - before == 144, f"today went up by {now - before} (want 144)")]
    return check
