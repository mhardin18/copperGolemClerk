"""hunt: edge cases from the 2026-12-13 and 2026-12-17 bug hunts that reading the code couldn't settle."""
from arena import Trigger, conserved, expect, scenario
from suite_alerts import alerts
from suite_furnace import furnace, slot
from suite_furnace_edge import no_errors


@scenario("hunt-divider-sign", "hunt", 90, "A chest with a decorative [-] sign stands between the copper chest and an unlabelled chest of stone: the stone goes to the stone chest; the [-] chest takes nothing.")
def _(c):
    c.chest("copper", 2, 10, [("stone", 8)], block="waxed_copper_chest")
    c.chest("divider", 8, 10)
    c.sign(8, 10, "[-]")
    c.chest("stonechest", 16, 10, [("stone", 1)])
    c.golem(4, 10)
    return lambda: [expect(c, "stonechest", "stone", 9), expect(c, "divider", "stone", 0), no_errors(c)]


@scenario("hunt-hopper-drains-while-tidying", "hunt", 180, "A hopper under the destination chest drains it into another chest while golems deliver and tidy: cobblestone is never lost or duplicated, and the copper chest empties.")
def _(c):
    c.chest("copper", 2, 10, [("cobblestone", 64), ("cobblestone", 64), ("stone", 20)], block="waxed_copper_chest")
    c.chest("dest", 12, 10, [("cobblestone", 1), ("stone", 1)])
    c.chest("hopper", 12, 10, block="hopper", dy=-1, facing="east")
    c.chest("sink", 13, 10, dy=-1)
    c.golem(4, 10)
    c.golem(4, 12)
    worst, last = [], [None]

    def check():
        # The chests are read one after another, so an item the hopper moves between two reads
        # can be counted twice (or not at all) once: only a count off two polls running is real.
        now = (c.total("cobblestone"), c.total("stone"))
        if now != (129, 21) and last[0] == now:
            worst.append(now)
        last[0] = now
        return [(not worst, f"cobblestone/stone stay 129/21 (saw {worst[:3]} two polls running)"),
                expect(c, "copper", "*", 0), no_errors(c)]
    return check


@scenario("hunt-cauldron-unreachable", "hunt", 180, "The only lava cauldron is walled in with glass (no golem can stand beside it); [Fuel] holds an empty bucket and coal; a [raw iron] furnace with 64 raw iron has no fuel: golems still bring it coal (not stuck carrying the bucket back and forth).")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    furnace(c, "furnace", 8, 10, input=("raw_iron", 64), label="[raw iron]")
    c.chest("fuelchest", 14, 10, [("bucket", 1), ("coal", 8)])
    c.sign(14, 10, "[Fuel]")
    c.block(16, 4, "lava_cauldron")
    for ddx, ddz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        c.block(16 + ddx, 4 + ddz, "glass")
        c.block(16 + ddx, 4 + ddz, "glass", dy=1)
    c.block(16, 4, "glass", dy=1)
    c.golem(4, 10)

    def check():
        fuel = slot(c, "furnace", 1)
        made = c.count("furnace", "iron_ingot") + c.total("iron_ingot")
        return [(fuel.startswith("coal") or made > 0, f"the furnace got coal (fuel slot '{fuel}', {made} ingots)"),
                no_errors(c)]
    return check


@scenario("hunt-fuel-for-unreachable-furnace", "hunt", 150, "A [raw iron] furnace on top of a 5-high pillar (no golem can reach it), a [Fuel] chest of coal and an [Overflow] chest: no coal ends up in [Overflow]; all 16 stay in [Fuel] or hands.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    for dy in range(5):
        c.block(10, 10, "stone", dy=dy)
    furnace(c, "furnace", 10, 10, input=("raw_iron", 16), label="[raw iron]", dy=5)
    c.chest("fuelchest", 14, 10, [("coal", 16)])
    c.sign(14, 10, "[Fuel]")
    c.chest("overflow", 6, 16)
    c.sign(6, 16, "[Overflow]")
    c.golem(4, 10)
    return lambda: [(c.elapsed() > 120, "watched 2 minutes"), expect(c, "overflow", "coal", 0),
                    conserved(c, "coal", 16), no_errors(c)]


# ---- 2026-12-17 hunt: 3.4.2's hopper lines through droppers, crafters and chests, on a real server

@scenario("hunt-smelter-through-dropper", "hunt", 150, "A chest on a hopper that pushes into a dropper facing a furnace's side: the chest feeds the furnace, so dirt goes to the other empty chest, never into it.")
def _(c):
    c.chest("copper", 2, 10, [("dirt", 16)], block="waxed_copper_chest")
    furnace(c, "furnace", 8, 10)
    c.chest("dropper", 9, 10, block="dropper", facing="west")   # into the furnace's side
    c.chest("hopper", 10, 10, block="hopper", facing="west")    # into the dropper
    c.chest("feeder", 10, 10, dy=1)                              # on the hopper
    c.chest("empty", 16, 10)
    c.golem(4, 10)
    return lambda: [expect(c, "empty", "dirt", 16), expect(c, "feeder", "dirt", 0), no_errors(c)]


@scenario("hunt-smelter-chest-between-hoppers", "hunt", 150, "Chest, hopper, chest, hopper, furnace (the furnace set into the floor): neither chest is sorted into; the dirt goes to the other empty chest.")
def _(c):
    c.chest("copper", 2, 10, [("dirt", 16)], block="waxed_copper_chest")
    furnace(c, "furnace", 8, 10, dy=-1)
    c.chest("low", 9, 10, block="hopper", dy=-1, facing="west")   # into the furnace
    c.chest("middle", 9, 10)                                      # on that hopper
    c.chest("high", 10, 10, block="hopper", facing="west")        # into the middle chest
    c.chest("feeder", 10, 10, dy=1)                               # on that hopper
    c.chest("empty", 16, 10)
    c.golem(4, 10)
    return lambda: [expect(c, "empty", "dirt", 16), expect(c, "middle", "dirt", 0), expect(c, "feeder", "dirt", 0), no_errors(c)]


def _fed_from_below(c, block):
    """A chest holding one dirt with `block` under it (set into the floor), and an empty chest."""
    c.chest("copper", 2, 10, [("dirt", 16)], block="waxed_copper_chest")
    c.chest("fed", 8, 10, [("dirt", 1)])
    c.block(8, 10, block, dy=-1)
    c.chest("empty", 16, 10)
    c.golem(4, 10)


@scenario("hunt-crafter-fills-chest", "hunt", 150, "A crafter under a chest of dirt, facing up into it: the chest is hopper-fed (hopper-fed-chests: labels-only), so the dirt goes to the empty chest, not the one with dirt.")
def _(c):
    _fed_from_below(c, "crafter[orientation=up_north]")
    return lambda: [expect(c, "empty", "dirt", 16), expect(c, "fed", "dirt", 1), no_errors(c)]


@scenario("hunt-dropper-fills-chest", "hunt", 150, "A dropper under a chest of dirt, facing up into it: hopper-fed, so the dirt goes to the empty chest.")
def _(c):
    _fed_from_below(c, "dropper[facing=up]")
    return lambda: [expect(c, "empty", "dirt", 16), expect(c, "fed", "dirt", 1), no_errors(c)]


@scenario("hunt-crafter-facing-away", "hunt", 150, "The control: a crafter under a chest of dirt facing north (not into it): an ordinary chest, so the dirt joins the dirt there.")
def _(c):
    _fed_from_below(c, "crafter[orientation=north_up]")
    return lambda: [expect(c, "fed", "dirt", 17), expect(c, "empty", "dirt", 0), no_errors(c)]


# ---- 2026-12-20 hunt: crafters and droppers beside a chest (the real server's block states)

def _fed_from_side(c, block):
    """A chest holding one dirt with `block` east of it, and an empty chest."""
    c.chest("copper", 2, 10, [("dirt", 16)], block="waxed_copper_chest")
    c.chest("fed", 8, 10, [("dirt", 1)])
    c.block(9, 10, block)
    c.chest("empty", 16, 10)
    c.golem(4, 10)


@scenario("hunt-crafter-beside-fills-chest", "hunt", 150, "A crafter beside a chest of dirt, its front facing west into it (orientation west_up): hopper-fed, so the dirt goes to the empty chest.")
def _(c):
    _fed_from_side(c, "crafter[orientation=west_up]")
    return lambda: [expect(c, "empty", "dirt", 16), expect(c, "fed", "dirt", 1), no_errors(c)]


@scenario("hunt-dropper-beside-fills-chest", "hunt", 150, "A dropper beside a chest of dirt, facing west into it: hopper-fed, so the dirt goes to the empty chest.")
def _(c):
    _fed_from_side(c, "dropper[facing=west]")
    return lambda: [expect(c, "empty", "dirt", 16), expect(c, "fed", "dirt", 1), no_errors(c)]


@scenario("hunt-crafter-beside-facing-up", "hunt", 150, "The control: a crafter beside a chest of dirt with its front facing up (orientation up_west): it fills nothing, so the dirt joins the dirt there.")
def _(c):
    _fed_from_side(c, "crafter[orientation=up_west]")
    return lambda: [expect(c, "fed", "dirt", 17), expect(c, "empty", "dirt", 0), no_errors(c)]


# ---- 2026-12-17 hunt: 3.4.2's full-chest alerts on a real server

def _two_logs_chests(c, second_full):
    """Copper chest of 32 birch logs; a full [logs] chest; a second [logs] chest (full or with room); [Overflow]."""
    c.chest("copper", 2, 10, [("birch_log", 16), ("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs1", 10, 10, [("oak_log", 64)] * 27)
    c.sign(10, 10, "[logs]")
    c.chest("logs2", 13, 10, [("oak_log", 64)] * (27 if second_full else 5))
    c.sign(13, 10, "[logs]")
    c.chest("overflow", 16, 10)
    c.sign(16, 10, "[Overflow]")
    c.golem(4, 10)


@scenario("hunt-alert-full-but-other-has-room", "hunt", 150, "Two [logs] chests, one full and one with room: the birch logs go to the one with room and no full-chest alert is sent (3.4.2: an alert only when the item has nowhere to go).")
def _(c):
    _two_logs_chests(c, second_full=False)
    done = Trigger()

    def check():
        done.fire_when(lambda: c.count("logs2", "birch_log") == 32, lambda: None)
        full = alerts(c, "full")
        return [(done.at is not None, f"logs2 has {c.count('logs2', 'birch_log')} birch logs (want 32)"),
                (done.since() > 5, "waited 5s more"), expect(c, "overflow", "birch_log", 0),
                (not full, f"no full-chest alert (got {full[:2]})"), no_errors(c)]
    return check


@scenario("hunt-alert-all-full-one-line", "hunt", 150, "Two full [logs] chests: the birch logs go to [Overflow], and one alert names both chests ('are all full'), once across both trips; no alert for either chest alone.")
def _(c):
    _two_logs_chests(c, second_full=True)
    a, b = c.abs(10, 10), c.abs(13, 10)

    def check():
        both = alerts(c, "are all full")
        single = alerts(c, "chest at")
        single = [l for l in single if "is full" in l]
        return [expect(c, "overflow", "birch_log", 32),
                (len(both) == 1, f"one 'are all full' alert across both trips (got {len(both)})"),
                (any(f"{a[0]}, {a[1]}, {a[2]}" in l and f"{b[0]}, {b[1]}, {b[2]}" in l for l in both), f"names both chests {a} and {b}"),
                (any("birch log" in l for l in both), "names the item"),
                (not single, f"no single-chest 'is full' alert (got {single[:2]})"), no_errors(c)]
    return check


@scenario("hunt-paper-26-4-items", "hunt", 150, "Paper 26.4's new items go to their built-in groups' chests: icicle, ice ball, packed ice bricks and snow bricks to [ice and snow]; polished calcite and calcite pillars to [stone]; chiseled soulshale to [nether]. Skipped on Paper 26.3.")
def _(c):
    from arena import Skip
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    x, y, z = c.chests["copper"][0]
    if "Replaced" not in c.r.cmd(f"item replace block {x} {y} {z} container.0 with minecraft:icicle 8"):
        raise Skip("the server isn't Paper 26.4 or later (it has no icicle)")
    if "none of your groups" in c.r.cmd("cgc groups item icicle"):
        raise Skip("the server's groups.yml predates 3.4.2: add its 26.4 entries (GROUPS.md, 3.4.2)")
    for slot_, (item, n) in enumerate([("ice_ball", 8), ("packed_ice_bricks", 8), ("snow_bricks", 8),
                                       ("polished_calcite", 8), ("calcite_pillar", 8), ("chiseled_soulshale", 8)], 1):
        c.run(f"item replace block {x} {y} {z} container.{slot_} with minecraft:{item} {n}")
    for name, dx, label in [("ice", 8, "[ice and snow]"), ("stone", 12, "[stone]"), ("nether", 16, "[nether]")]:
        c.chest(name, dx, 16)
        c.sign(dx, 16, label)
    c.golem(4, 10)
    c.golem(6, 12)
    return lambda: [expect(c, "ice", "icicle", 8), expect(c, "ice", "ice_ball", 8),
                    expect(c, "ice", "packed_ice_bricks", 8), expect(c, "ice", "snow_bricks", 8),
                    expect(c, "stone", "polished_calcite", 8), expect(c, "stone", "calcite_pillar", 8),
                    expect(c, "nether", "chiseled_soulshale", 8), expect(c, "copper", "*", 0), no_errors(c)]
