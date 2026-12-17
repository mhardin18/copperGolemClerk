"""Chest lids left open. Each scenario keeps golems busy for a while and samples every lid
on its platform each round with GolemTestHooks' /golemlids (vanilla's opener count, the
Lidded.open() flag, and golems still holding a chest open). A lid open longer than any
golem visit explains (STUCK seconds) fails the scenario, naming the lid and the golems. So
does a golem more than LEFT blocks from the chest vanilla says it has open: it was moved
off mid-visit, which leaves the lid up whenever it then stays near."""
import time

from arena import SIZE, Y, Skip, Trigger, scenario
from suite_furnace import furnace
from suite_greet import boxed, hellos
from suite_options import set_options
from suite_scenes import build_room

STUCK = 20  # a vanilla visit holds the lid about 3 s, a plugin flash 2 s; queues add a few
LEFT = 3  # blocks; a golem at a chest stands next to it


class LidWatch:
    def __init__(self, c, soak):
        self.c, self.soak = c, soak
        x1, y1, z1 = c.abs(-3, -3, -1)
        x2, y2, z2 = c.abs(SIZE + 3, SIZE + 3, 6)
        self.query = f"golemlids {x1} {y1} {z1} {x2} {y2} {z2}"
        if "Unknown" in c.r.cmd(self.query) or "Usage" in c.r.cmd(self.query):
            raise Skip("needs GolemTestHooks with /golemlids on pluginDev")
        self.since, self.found, self.golems, self.opened, self.left = {}, {}, [], 0, []
        self.holders = {}  # lid -> ids of the golems holding it when last sampled

    def sample(self):
        out = self.c.r.cmd(self.query).strip()
        now = time.time()
        parts = [] if out == "none" else [p.strip() for p in out.split("|")]
        lids = {p.split()[1]: p for p in parts if p.startswith("LID ")}
        self.golems = [p for p in parts if p.startswith("GOLEM ")]
        for g in self.golems:  # GOLEM x,y,z -> x,y,z aware=...
            at, chest = (tuple(int(v) for v in t.split(",")) for t in (g.split()[1], g.split("-> ")[1].split()[0]))
            if max(abs(a - b) for a, b in zip(at, chest)) > LEFT and len(self.left) < 5:
                self.left.append(f"{g} at {self.c.elapsed():.0f}s")
        for pos in list(self.since):
            if pos not in lids:
                del self.since[pos]
                self.holders.pop(pos, None)
        for pos, line in lids.items():
            holding = self.holding(pos)
            if pos not in self.since:
                self.since[pos] = now
                self.opened += 1
            elif holding - self.holders.get(pos, set()):
                # Another golem began a use of this chest: busy, not stuck. A lid is stuck
                # when one golem (or none) has held it up for STUCK seconds.
                self.since[pos] = now
            self.holders[pos] = holding
            held = now - self.since[pos]
            if held > STUCK:
                self.found[pos] = (held, line, [g for g in self.golems if g.split("-> ")[1].split()[0] == pos])
        return lids

    def holding(self, pos):
        """Ids of the golems noted as having this chest open, or its other half (GolemTestHooks
        before ids: none, so the clock never restarts)."""
        x, y, z = (int(v) for v in pos.split(","))
        ids = set()
        for g in self.golems:
            if " id=" not in g:
                continue
            cx, cy, cz = (int(v) for v in g.split("-> ")[1].split()[0].split(","))
            if cy == y and abs(cx - x) + abs(cz - z) <= 1:
                ids.add(g.split(" id=")[1].split()[0])
        return ids

    def results(self, extra=()):
        self.sample()
        out = [(self.c.elapsed() >= self.soak, f"kept busy {self.c.elapsed():.0f}/{self.soak}s ({self.opened} lid openings seen)")]
        out += list(extra)
        if self.found:
            for pos, (held, line, golems) in sorted(self.found.items()):
                out.append((False, f"lid stuck {held:.0f}s+: {line}; golems: {', '.join(golems) or 'none holding it'}"))
        else:
            out.append((True, f"no lid open longer than {STUCK}s"))
        out.append((not self.left, f"no golem walked off with a chest still open for it"
                    + (f": {'; '.join(self.left)}" if self.left else "")))
        return out


def soak(c, seconds):
    w = LidWatch(c, seconds)
    return lambda: w.results()


MIXED = [("birch_log", 64), ("granite", 64), ("oak_log", 64), ("andesite", 64), ("white_wool", 64),
         ("spruce_log", 64), ("diorite", 64), ("black_wool", 64), ("cobblestone", 64)]


@scenario("lids-sorting-room", "lids", 300, "A 12-chest sorting room with 3 golems: no lid stays open.")
def _(c):
    build_room(c, signs=True)
    return soak(c, 240)


@scenario("lids-crowded-chests", "lids", 300, "6 golems sort 9 stacks into a double [logs] chest, a [stone] and a [wool] chest side by side: no lid stays open.")
def _(c):
    c.chest("copper", 2, 8, MIXED[:5], block="waxed_copper_chest")
    c.chest("copper2", 2, 12, MIXED[5:], block="waxed_copper_chest")
    c.double_chest("logs", 12, 10)
    c.sign(12, 10, "[logs]")
    c.chest("stone", 13, 10)
    c.sign(13, 10, "[stone]")
    c.chest("wool", 14, 10)
    c.sign(14, 10, "[wool]")
    c.chest("overflow", 18, 10)
    c.sign(18, 10, "[Overflow]")
    for dz in (7, 9, 10, 11, 13, 14):
        c.golem(5, dz)
    return soak(c, 240)


@scenario("lids-overflow-fetch", "lids", 300, "4 golems fetch homed items back out of a full [Overflow] chest: no lid stays open.")
def _(c):
    c.chest("overflow", 10, 4, MIXED[:4] + MIXED[5:7], block="chest")
    c.sign(10, 4, "[Overflow]")
    c.chest("logs", 6, 16)
    c.sign(6, 16, "[logs]")
    c.chest("stone", 14, 16)
    c.sign(14, 16, "[stone]")
    for dx in (8, 9, 11, 12):
        c.golem(dx, 8)
    return soak(c, 240)


@scenario("lids-reach", "lids", 300, "3 golems deliver to the second chest of 2-high stacks (past vanilla's reach, opened by the plugin): no lid stays open.")
def _(c):
    c.chest("copper", 2, 10, MIXED[:4], block="waxed_copper_chest")
    for dx, low, high in ((12, "[wool]", "[logs]"), (14, "[sand]", "[stone]")):
        c.chest(f"low{dx}", dx, 10)
        c.sign(dx, 10, low)
        c.chest(f"high{dx}", dx, 10, dy=1)
        c.sign(dx, 10, high, dy=1)
    c.chest("overflow", 8, 16)
    c.sign(8, 16, "[Overflow]")
    for dz in (8, 10, 12):
        c.golem(4, dz)
    return soak(c, 240)


@scenario("lids-furnace", "lids", 300, "2 golems feed a furnace from a [Furnace Supply] chest and take out the results: no lid stays open.")
def _(c):
    c.chest("copper", 2, 10, [("raw_iron", 64), ("raw_copper", 64), ("coal", 32)], block="waxed_copper_chest")
    c.sign(2, 10, "[Furnace Supply]")
    furnace(c, "f1", 10, 8)
    furnace(c, "f2", 10, 12, block="blast_furnace")
    c.chest("ingots", 16, 10)
    c.sign(16, 10, "[Overflow]")
    c.golem(4, 9)
    c.golem(4, 11)
    return soak(c, 240)


@scenario("lids-corridor-chests", "lids", 360, "Chests open into a 1-wide corridor with a side pocket; golems meet head-on there and give way (traffic): no lid stays open.")
def _(c):
    x, z = c.x, c.z
    for z1, z2 in ((0, 8), (12, 20)):
        c.run(f"fill {x + 6} {Y} {z + z1} {x + 14} {Y + 2} {z + z2} minecraft:glass")
    c.run(f"fill {x + 10} {Y} {z + 9} {x + 10} {Y + 2} {z + 9} minecraft:air")  # the pocket
    # Destination chests in the corridor's north wall, opening into it.
    c.chest("logs", 8, 9)
    c.sign(8, 9, "[logs]")
    c.chest("stone", 12, 9)
    c.sign(12, 9, "[stone]")
    c.chest("copperW", 1, 10, MIXED[:4], block="waxed_copper_chest")
    c.chest("copperE", 19, 10, MIXED[5:7] + MIXED[2:4], block="waxed_copper_chest")
    for dx, dz in ((3, 10), (3, 11), (17, 10), (17, 11)):
        c.golem(dx, dz)
    return soak(c, 300)


@scenario("lids-idle-greeting", "lids", 420, "greet-cooldown-minutes: 0.25: 4 idle copper golems keep checking their empty copper chests and keep going off to greet an iron and a snow golem: no lid stays open.", alone=True)
def _(c):
    set_options(c, greet_cooldown_minutes="0.25")
    c.chest("copper", 2, 10, [("birch_log", 4), ("granite", 4)], block="waxed_copper_chest")
    c.chest("copper2", 2, 14, block="waxed_copper_chest")
    c.chest("logs", 8, 6)
    c.sign(8, 6, "[logs]")
    c.chest("stone", 8, 16)
    c.sign(8, 16, "[stone]")
    boxed(c, "iron_golem", 14, 8)
    boxed(c, "snow_golem", 14, 14)
    for dx, dz in ((4, 9), (4, 11), (4, 13), (4, 15)):
        c.golem(dx, dz)
    w = LidWatch(c, 360)
    return lambda: w.results([(len(hellos(c)) >= 1, f"{len(hellos(c))} hellos, "
                               f"{len(hellos(c, 'stopped going to say hello'))} visits given up, "
                               f"{len(hellos(c, 'has nothing to do; going to say hello'))} visits started")])


def between_jobs(c, golems, soak, extra=lambda: [], refill=lambda: None):
    """Golems carry single logs from a copper chest to a [logs] chest; 10 s after the chest
    and their hands are empty, another log is put in. In between they are idle and look into
    the empty copper chest (empty hands while the lid is up): whatever sends them off must
    wait for the lid."""
    c.chest("copper", 2, 10, [("birch_log", 1)], block="waxed_copper_chest")
    c.chest("logs", 14, 10)
    c.sign(14, 10, "[logs]")
    for n in range(golems):
        c.golem(4, 9 + n)
    w = LidWatch(c, soak)
    x, y, z = c.chests["copper"][0]

    empty = Trigger()

    def check():
        if c.count("copper") == 0 and c.holding("birch_log") == 0:
            empty.fire_when(lambda: True, lambda: None)
            if empty.since() >= 10:
                c.run(f"item replace block {x} {y} {z} container.0 with minecraft:birch_log 1")
                empty.at = None
        refill()
        drops = c.count("logs", "birch_log")
        return w.results([(drops >= 4, f"{drops} logs delivered (want 4+)")] + extra())
    return check


@scenario("lids-greet-between-jobs", "lids", 300, "greet-cooldown-minutes: 0.25: a golem carries a log now and then to a [logs] chest with an iron golem beside it, and looks into its empty copper chest in between; it greets, but never while a lid is up for it.", alone=True)
def _(c):
    set_options(c, greet_cooldown_minutes="0.25")
    boxed(c, "iron_golem", 14, 14)
    return between_jobs(c, 1, 240, lambda: [(len(hellos(c)) >= 2, f"{len(hellos(c))} hellos (want 2+: it still greets)")])


@scenario("lids-greet-between-jobs-crowd", "lids", 360, "greet-cooldown-minutes: 0.25: as lids-greet-between-jobs with 4 golems and an iron and a snow golem, for more chances.", alone=True)
def _(c):
    set_options(c, greet_cooldown_minutes="0.25")
    boxed(c, "iron_golem", 14, 14)
    boxed(c, "snow_golem", 10, 14)
    return between_jobs(c, 4, 300, lambda: [(len(hellos(c)) >= 2, f"{len(hellos(c))} hellos (want 2+)")])


@scenario("lids-fetch-between-jobs", "lids", 300, "A golem idle between log jobs is sent to fetch granite from an [Overflow] chest to [stone] (refilled): never while a lid is up for it.")
def _(c):
    c.chest("overflow", 14, 6)
    c.sign(14, 6, "[Overflow]")
    c.chest("stone", 8, 16)
    c.sign(8, 16, "[stone]")
    ox, oy, oz = c.chests["overflow"][0]

    def refill():
        if c.count("overflow", "granite") == 0 and c.holding("granite") == 0:
            c.run(f"item replace block {ox} {oy} {oz} container.0 with minecraft:granite 1")
    return between_jobs(c, 1, 240, lambda: [(c.count("stone", "granite") >= 1, f"{c.count('stone', 'granite')} granite fetched to [stone] (want 1+)")], refill)


@scenario("lids-furnace-between-jobs", "lids", 300, "A golem idle between log jobs is sent to refuel a furnace (its fuel keeps being taken out) from a [Fuel] chest: never while a lid is up for it.")
def _(c):
    furnace(c, "f1", 14, 14, input=("raw_iron", 64))
    c.chest("fuel", 10, 14, [("coal", 64)])
    c.sign(10, 14, "[Fuel]")
    fx, fy, fz = c.chests["f1"][0]

    def refill():  # burn the fuel off again so another refuel is due
        c.r.cmd(f"item replace block {fx} {fy} {fz} container.1 with minecraft:air")
    return between_jobs(c, 1, 240, refill=refill)


@scenario("lids-golem-killed-mid-open", "lids", 120, "A golem is killed while its chest lid is open: the lid closes.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 64)], block="waxed_copper_chest")
    c.chest("logs", 12, 10)
    c.sign(12, 10, "[logs]")
    c.golem(4, 10)
    w, t = LidWatch(c, 60), Trigger()
    sel = c.selector("copper_golem")

    def check():
        t.fire_when(lambda: w.sample() and w.golems,
                    lambda: c.r.cmd(f"kill {sel}"))
        return w.results([(t.at is not None, "killed the golem while it held a lid open")])
    return check


@scenario("lids-golem-frozen-mid-open", "lids", 120, "A golem whose AI is switched off (NoAI) while its chest lid is open: vanilla keeps the lid up for good, as when any visit is cut short. CGC clears the golem's note of the open chest about 5 s later, and the lid closes.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 64)], block="waxed_copper_chest")
    c.chest("logs", 12, 10)
    c.sign(12, 10, "[logs]")
    c.golem(4, 10)
    w, t = LidWatch(c, 60), Trigger()
    sel = c.selector("copper_golem")

    def check():
        t.fire_when(lambda: w.sample() and w.golems,
                    lambda: c.r.cmd(f"data merge entity {sel[:-1]},limit=1] {{NoAI:1b}}"))
        cleared = [l for l in c.cell_lines() if "still had the chest at" in l]
        return w.results([(t.at is not None, "froze the golem while it held a lid open"),
                          (bool(cleared), "logged clearing the frozen golem's open chest" if cleared else "no clearing logged yet")])
    return check
