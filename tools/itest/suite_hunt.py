"""hunt: edge cases from the 2026-12-13 bug hunt that reading the code couldn't settle."""
from arena import Trigger, conserved, expect, scenario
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


@scenario("hunt-paper-26-4-items", "hunt", 150, "Paper 26.4's new items go to their built-in groups' chests: icicle, ice ball, packed ice bricks and snow bricks to [ice and snow]; polished calcite and calcite pillars to [stone]; chiseled soulshale to [nether]. Skipped on Paper 26.3.")
def _(c):
    from arena import Skip
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    x, y, z = c.chests["copper"][0]
    if "Replaced" not in c.r.cmd(f"item replace block {x} {y} {z} container.0 with minecraft:icicle 8"):
        raise Skip("the server isn't Paper 26.4 or later (it has no icicle)")
    if "none of your groups" in c.r.cmd("cgc groups item icicle"):
        raise Skip("the server's groups.yml predates 3.5.0: add its 26.4 entries (GROUPS.md, 3.5.0)")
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
