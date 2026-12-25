"""greet: idle copper golems say hello to iron and snow golems (greet-other-golems).

Reads the plugin's debug lines ("going to say hello", "said hello"), so pluginDev must
run with debug: true.
"""
import re

from arena import Trigger, _count, expect, scenario
from suite_modes import LUCK, golem
from suite_options import set_options


def boxed(c, kind, dx, dz):
    """An iron or snow golem kept in place by a fence ring (copper golems can still get next to it)."""
    x, y, z = c.abs(dx, dz)
    c.run(f"fill {x - 1} {y} {z - 1} {x + 1} {y} {z + 1} minecraft:oak_fence hollow")
    # Fire resistance: a cell can be in a desert, where a snow golem melts within 2 seconds.
    c.run(f"summon minecraft:{kind} {x + 0.5} {y} {z + 0.5} {{Tags:[\"itest_other\"],"
          "active_effects:[{id:\"minecraft:fire_resistance\",duration:-1,show_particles:0b}]}")


def hellos(c, text="said hello"):
    return [l for l in c.cell_lines() if text in l]


def golem_near(c, dx, dz, blocks=4):
    """True if a copper golem is within this many blocks of a spot on the platform."""
    x, y, z = c.abs(dx, dz)
    return _count(c.r.cmd(f"execute if entity @e[type=minecraft:copper_golem,x={x + 0.5},y={y},z={z + 0.5},"
                          f"distance=..{blocks}]")) > 0


@scenario("greet-iron-golem", "greet", 90, "An idle copper golem walks over to an iron golem and says hello.")
def _(c):
    boxed(c, "iron_golem", 14, 10)
    golem(c, 4, 10)
    return lambda: [(len(hellos(c)) >= 1, "said hello to the iron golem"),
                    (any("iron golem" in l for l in hellos(c)), "to the iron golem")]


@scenario("greet-snow-golem", "greet", 90, "An idle copper golem says hello to a snow golem too.")
def _(c):
    boxed(c, "snow_golem", 14, 10)
    golem(c, 4, 10)
    return lambda: [(any("snow golem" in l for l in hellos(c)), "said hello to the snow golem")]


@scenario("greet-cooldown", "greet", 75, "After saying hello, the golem goes back to its routine and doesn't greet again during the (default 5-minute) cooldown.")
def _(c):
    boxed(c, "iron_golem", 14, 10)
    golem(c, 4, 10)
    first = Trigger()
    def check():
        first.fire_when(lambda: len(hellos(c)) >= 1, lambda: None)
        if first.at is None:
            return [(False, "waiting for the first hello")]
        return [(first.since() > 45, "45 seconds since the hello"),
                (len(hellos(c)) == 1, f"only one hello (got {len(hellos(c))})")]
    return check


@scenario("greet-again-after-cooldown", "greet", 120, "greet-cooldown-minutes: 0.25: the golem says hello again once the 15-second cooldown is over.", alone=True)
def _(c):
    set_options(c, greet_cooldown_minutes="0.25")
    boxed(c, "iron_golem", 14, 10)
    golem(c, 4, 10)
    return lambda: [(len(hellos(c)) >= 2, f"two hellos (got {len(hellos(c))})")]


@scenario("greet-not-while-sorting", "greet", 180, "A golem with logs to sort doesn't go visiting until the copper chest is empty.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16), ("spruce_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 14, 4, [("oak_log", 1)])
    boxed(c, "iron_golem", 14, 16)
    golem(c, 4, 10)
    early = Trigger()
    def check():
        early.fire_when(lambda: c.count("copper") > 0 and hellos(c, "going to say hello"), lambda: None)
        return [(early.at is None, "no visit while the copper chest still had logs"),
                expect(c, "logs", "birch_log", 16), expect(c, "logs", "spruce_log", 16)]
    return check


@scenario("greet-off", "greet", 45, "greet-other-golems: false: an idle copper golem ignores the iron golem.", alone=True)
def _(c):
    set_options(c, greet_other_golems="false")
    boxed(c, "iron_golem", 14, 10)
    golem(c, 4, 10)
    return lambda: [(c.elapsed() > 30, "waited 30 seconds"), (not hellos(c, "say hello"), "no visit")]


@scenario("greet-not-vanilla-mode", "greet", 45, "A golem switched to vanilla doesn't go visiting.")
def _(c):
    boxed(c, "iron_golem", 14, 10)
    golem(c, 4, 10, vanilla=True)
    return lambda: [(c.elapsed() > 30, "waited 30 seconds"), (not hellos(c, "say hello"), "no visit")]


@scenario("greet-other-dies-on-the-way", "greet", 60, "The iron golem is killed while the copper golem walks over: the visit ends (logged), there's no hello, and the copper golem walks back to its copper chest.")
def _(c):
    c.chest("copper", 2, 4, block="waxed_copper_chest")  # its work: empty, so the golem is idle
    x, y, z = c.abs(14, 10)  # 13 blocks from the copper chest, 12 from the golem
    c.run(f"summon minecraft:iron_golem {x + 0.5} {y} {z + 0.5} {{Tags:[\"itest_other\"],NoAI:1b}}")
    golem(c, 4, 4)
    killed = Trigger()
    back = Trigger()
    def check():
        killed.fire_when(lambda: c.elapsed() > 3 and hellos(c, "going to say hello") and not golem_near(c, 3, 4, 4),
                         lambda: c.r.cmd(f"kill {c.selector('iron_golem')}"))  # this platform's only
        # Once back it may wander off again like any idle golem: note when it got there.
        back.fire_when(lambda: killed.at is not None and golem_near(c, 2, 4, 4), lambda: None)
        return [(killed.at is not None and killed.since() > 15, "visit started, golem killed on the way, 15 seconds passed"),
                (not hellos(c), "no hello to a dead golem"),
                (bool(hellos(c, "stopped going to say hello: the golem it was visiting is gone")), "the visit's end was logged"),
                (back.at is not None, "the copper golem walked back to its copper chest after the visit ended")]
    return check


@scenario("greet-stays-near-work", "greet", 45, "An iron golem 14 blocks from the copper golem but 18 from its copper chest: too far from its work, so no visit.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    boxed(c, "iron_golem", 20, 10)
    golem(c, 6, 10)
    return lambda: [(c.elapsed() > 30, "waited 30 seconds"), (not hellos(c, "going to say hello"), "no visit")]


@scenario("greet-unreachable", "greet", 60, "An iron golem sealed in a glass box: the copper golem never gets to say hello and isn't left walking at it forever.")
def _(c):
    x, y, z = c.abs(14, 10)
    c.run(f"fill {x - 2} {y} {z - 2} {x + 2} {y + 4} {z + 2} minecraft:glass hollow")
    c.run(f"fill {x - 1} {y} {z - 1} {x + 1} {y + 3} {z + 1} minecraft:air")
    c.run(f"summon minecraft:iron_golem {x + 0.5} {y} {z + 0.5}")
    golem(c, 4, 10)
    def check():
        visits = hellos(c, "going to say hello")
        gave_up = hellos(c, "stopped going to say hello")
        return [(c.elapsed() > 45, "waited 45 seconds"), (not hellos(c), "no hello through the glass"),
                (not visits or gave_up, "any visit was given up")]
    return check


@scenario("greet-not-another-floor", "greet", 60, "An iron golem on a terrace 3 blocks up, with steps the copper golem could climb: more than 2 blocks up, so no visit.")
def _(c):
    x, y, z = c.abs(14, 10)
    c.run(f"fill {x - 3} {y} {z - 3} {x + 3} {y + 2} {z + 3} minecraft:stone")
    c.run(f"fill {x - 4} {y} {z - 1} {x - 4} {y + 1} {z + 1} minecraft:stone")
    c.run(f"fill {x - 5} {y} {z - 1} {x - 5} {y} {z + 1} minecraft:stone")
    c.run(f"fill {x - 1} {y + 3} {z - 1} {x + 1} {y + 3} {z + 1} minecraft:oak_fence hollow")
    c.run(f"summon minecraft:iron_golem {x + 0.5} {y + 3} {z + 0.5} {{Tags:[\"itest_other\"]}}")
    golem(c, 4, 10)
    def from_below():  # from the first step up it's only 2 blocks below the iron golem: it may go
        return [l for l in hellos(c, "going to say hello")
                if (m := re.search(r" at -?\d+,(-?\d+),", l)) and int(m.group(1)) < y + 1]
    return lambda: [(c.elapsed() > 40, "waited 40 seconds"), (not from_below(), "no visit from the ground")]


def ledge(c):
    """A copper golem on a 2-high ledge, fenced in but for one gap facing an iron golem on the ground."""
    x, y, z = c.abs(4, 10)
    c.run(f"fill {x - 3} {y} {z - 3} {x + 3} {y + 1} {z + 3} minecraft:stone")
    c.run(f"fill {x - 3} {y + 2} {z - 3} {x + 3} {y + 2} {z + 3} minecraft:oak_fence")
    c.run(f"fill {x - 2} {y + 2} {z - 2} {x + 2} {y + 2} {z + 2} minecraft:air")  # hollow would fill a 1-high layer
    c.run(f"setblock {x + 3} {y + 2} {z} minecraft:air")
    c.run(f"summon minecraft:copper_golem {x + 0.5} {y + 2} {z + 0.5} {{active_effects:[{LUCK}]}}")
    boxed(c, "iron_golem", 12, 10)
    return x, y, z


@scenario("greet-no-way-back", "greet", 60, "The only way down from the copper golem's ledge is a 2-block drop it couldn't climb back up: it doesn't set off for the iron golem below.")
def _(c):
    x, y, z = ledge(c)
    seen = []
    def check():
        if _count(c.r.cmd(f"execute if entity @e[type=minecraft:copper_golem,x={x - 3},y={y + 2},z={z - 3},dx=6,dy=1,dz=6]")) > 0:
            seen.append(c.elapsed())
        from_ledge = [l for l in hellos(c, "going to say hello") if f",{y + 2}," in l]
        return [(c.elapsed() > 40, "waited 40 seconds"), (not from_ledge, "no visit from the ledge"),
                # Vanilla wandering may walk it off the edge later (not CGC's doing), so only its start
                # on the ledge proves the setup; "no visit from the ledge" is the real check.
                (bool(seen) and seen[0] < 10, "on the ledge at the start")]
    return check


@scenario("greet-way-back-by-steps", "greet", 90, "The same ledge with 1-block steps down from the gap: the golem can walk back, so it goes and says hello.")
def _(c):
    x, y, z = ledge(c)
    c.run(f"setblock {x + 4} {y} {z} minecraft:stone")
    return lambda: [(len(hellos(c)) >= 1, "said hello to the iron golem")]


@scenario("greet-crowd", "greet", 90, "Three idle copper golems and one iron golem: each says hello once, then waits out its cooldown.")
def _(c):
    boxed(c, "iron_golem", 14, 10)
    for dz in (4, 10, 16):
        golem(c, 4, dz)
    def check():
        n = len(hellos(c))
        return [(c.elapsed() > 60, "waited a minute"), (n == 3, f"three hellos (got {n})")]
    return check


@scenario("greet-interrupted-by-work", "greet", 120, "Logs turn up in the copper chest while the golem walks over to say hello: it drops the visit and sorts them.",
          alone=True)  # the logs must arrive during a walk of a few seconds: under parallel load the harness polls too slowly
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("logs", 2, 16, [("oak_log", 1)])
    x, y, z = c.abs(16, 4)  # within 16 blocks of the copper chest (greetings stay near work), 13 from the golem
    c.run(f"summon minecraft:iron_golem {x + 0.5} {y} {z + 0.5} {{NoAI:1b}}")
    golem(c, 4, 10)
    t = Trigger()
    sorted_ = Trigger()
    early = Trigger()
    def stock():
        cx, cy, cz = c.chests["copper"][0]
        c.r.cmd(f"item replace block {cx} {cy} {cz} container.0 with minecraft:birch_log 8")
    def hellos_after_stock():
        return [l for l in c.log_lines()[t.lines:] if "said hello" in l and c.in_cell(l)]

    def check():
        t.fire_when(lambda: hellos(c, "going to say hello"), stock, lines=c.log_lines)
        sorted_.fire_when(lambda: t.at is not None and c.count("logs", "birch_log") == 8, lambda: None)
        # A hello once the logs are sorted is fine (the golem is idle again); one after they
        # arrived but before they're sorted isn't. One before they arrived means the visit
        # ended before the harness added them: nothing was tested.
        early.fire_when(lambda: t.at is not None and sorted_.at is None and hellos_after_stock(), lambda: None)
        before = t.at is not None and any("said hello" in l and c.in_cell(l) for l in c.log_lines()[:t.lines])
        return [(not before, "the logs arrived during the visit" if not before
                 else "the hello was over before the logs arrived (harness too slow; not a plugin failure)"),
                (t.at is not None, "a visit started, then logs were added"),
                (sorted_.at is not None, "the logs were sorted"), (early.at is None, "no hello before the logs were sorted")]
    return check
