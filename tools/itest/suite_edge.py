"""edge: unusual labels, items, containers and vanilla mechanics around the golems."""
import re

from arena import Trigger, conserved, expect, scenario
from suite_options import set_options

SIGN = 'setblock {x} {y} {z} minecraft:oak_wall_sign[facing=north]{{{side}:{{messages:[{msgs}]}}}}'


def raw_sign(c, dx, dz, messages, side="front_text", dy=0):
    """Wall sign with exact SNBT messages (lets tests use colors, back sides, odd text)."""
    x, y, z = c.abs(dx, dz - 1, dy)
    c.run(SIGN.format(x=x, y=y, z=z, side=side, msgs=",".join(messages)))


def standing_sign_on_top(c, dx, dz, text):
    x, y, z = c.abs(dx, dz, 1)
    c.run(f'setblock {x} {y} {z} minecraft:oak_sign[rotation=8]{{front_text:{{messages:["{text}","","",""]}}}}')


def summon_frame(c, dx, dz, item, kind="item_frame", on_top=False):
    if on_top:
        x, y, z = c.abs(dx, dz, 1)
        facing = 1  # up
    else:
        x, y, z = c.abs(dx - 1, dz)
        facing = 4  # west
    item_nbt = f',Item:{{id:"minecraft:{item}",count:1}}' if item else ""
    c.run(f"summon minecraft:{kind} {x} {y} {z} {{Facing:{facing}b{item_nbt}}}")


def fetch_log(c):
    """(seconds, kind, item, chest) for each fetch start/take in this cell, from the debug log."""
    out = []
    for l in c.cell_lines():
        m = re.search(r"^\[(\d+):(\d+):(\d+)\].*?(is idle; fetching|took \d+) (\w+) from overflow chest at ([-\d,]+)", l)
        if m:
            t = int(m.group(1)) * 3600 + int(m.group(2)) * 60 + int(m.group(3))
            out.append((t, "start" if "fetching" in m.group(4) else "take", m.group(5), m.group(6)))
    return out


# ---------------------------------------------------------------- containers

@scenario("locked-chest", "edge", 40, "The only log chest is locked (vanilla won't use it); logs go to [Overflow] promptly, not after the 30s fallback.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    x, y, z = c.abs(14, 10)
    c.run(f'setblock {x} {y} {z} minecraft:chest[facing=south]{{lock:{{items:"minecraft:diamond"}}}}')
    c.run(f"item replace block {x} {y} {z} container.0 with minecraft:oak_log 1")
    c.chests["logs"] = [(x, y, z)]
    c.chest("overflow", 8, 4)
    c.sign(8, 4, "[Overflow]")
    c.golem(4, 10)
    return lambda: [expect(c, "overflow", "birch_log", 16), expect(c, "logs", "birch_log", 0)]


@scenario("copper-chest-not-a-destination", "edge", 180, "A second copper chest holding birch logs is never a destination; all logs end in the log chest.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("copper2", 2, 16, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 16, 10, [("oak_log", 1)])
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 32), conserved(c, "birch_log", 32)]


@scenario("hopper-under-destination", "edge", 150, "A hopper drains the log chest into a chest below; every birch log is accounted for, none duplicated.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 14, 10, [("oak_log", 1)])
    c.chest("hopper", 14, 10, block="hopper", dy=-1, facing="down")
    c.chest("below", 14, 10, dy=-2)
    c.golem(4, 10)
    return lambda: [(c.count("below", "birch_log") >= 1, f"{c.count('below', 'birch_log')} birch logs reached the chest below"),
                    conserved(c, "birch_log", 16)]


@scenario("shulker-and-bundle-contents", "edge", 180, "A shulker box with 5 diamonds and a bundle with 3 emeralds go to [storage] with their contents intact.")
def _(c):
    shulker = 'white_shulker_box[minecraft:container=[{slot:0,item:{id:"minecraft:diamond",count:5}}]]'
    bundle = 'bundle[minecraft:bundle_contents=[{id:"minecraft:emerald",count:3}]]'
    c.chest("copper", 2, 10, [(shulker, 1), (bundle, 1)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("storage", 14, 10)
    c.sign(14, 10, "[storage]")
    c.golem(4, 10)

    def inner(path):
        x, y, z = c.chests["storage"][0]
        m = re.search(r"data: (\d+)", c.r.cmd(f"data get block {x} {y} {z} {path}"))
        return int(m.group(1)) if m else 0

    def check():
        diamonds = inner('Items[{id:"minecraft:white_shulker_box"}].components."minecraft:container"[0].item.count')
        emeralds = inner('Items[{id:"minecraft:bundle"}].components."minecraft:bundle_contents"[0].count')
        return [expect(c, "storage", "white_shulker_box", 1), expect(c, "storage", "bundle", 1),
                (diamonds == 5, f"shulker box holds {diamonds} diamonds (want 5)"),
                (emeralds == 3, f"bundle holds {emeralds} emeralds (want 3)"), expect(c, "empty", "*", 0)]
    return check


# ---------------------------------------------------------------- items

@scenario("creative-only-items", "edge", 150, "Items in no group (bedrock, a spawn egg) go to [Overflow] rather than the nearer empty chest.")
def _(c):
    c.chest("copper", 2, 10, [("bedrock", 4), ("cow_spawn_egg", 2)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("overflow", 14, 10)
    c.sign(14, 10, "[Overflow]")
    c.golem(4, 10)
    return lambda: [expect(c, "overflow", "bedrock", 4), expect(c, "overflow", "cow_spawn_egg", 2), expect(c, "empty", "*", 0)]


@scenario("renamed-stack-no-merge", "edge", 150, "The log chest's only free space is a stack of renamed birch logs; plain birch can't merge into it, so it goes to [Overflow].")
def _(c):
    renamed = 'birch_log[minecraft:custom_name="Special"]'
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 14, 10, [("oak_log", 64)] * 26 + [(renamed, 32)])
    c.chest("overflow", 8, 4)
    c.sign(8, 4, "[Overflow]")
    c.golem(4, 10)
    return lambda: [expect(c, "overflow", "birch_log", 16), expect(c, "logs", "birch_log", 32), conserved(c, "birch_log", 48)]


# ---------------------------------------------------------------- labels

@scenario("sign-back-side", "edge", 120, "A sign with [logs] written only on its back side still labels the chest.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10)
    raw_sign(c, 14, 10, ['""', '""', '""', '""'])
    x, y, z = c.abs(14, 9)
    c.run(f'data merge block {x} {y} {z} {{back_text:{{messages:["[logs]","","",""]}}}}')
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("standing-sign-on-top", "edge", 120, "A standing sign on top of a chest labels it (and doesn't count as blocking the lid).")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10)
    standing_sign_on_top(c, 14, 10, "[logs]")
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("styled-sign-text", "edge", 120, "Colored, bold sign text '[logs]' works like plain text.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10)
    raw_sign(c, 14, 10, ['{text:"[logs]",color:"red",bold:true}', '""', '""', '""'])
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("multi-line-sign", "edge", 180, "A sign with [logs] and [stone] takes both birch logs and granite.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16), ("granite", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("mixed", 14, 10)
    raw_sign(c, 14, 10, ['"[logs]"', '"[stone]"', '""', '""'])
    c.golem(4, 10)
    return lambda: [expect(c, "mixed", "birch_log", 16), expect(c, "mixed", "granite", 16), expect(c, "empty", "*", 0)]


@scenario("label-over-two-lines", "edge", 240, "Labels carried on to the next line: a chest signed [concrete-and- / terracotta] takes concrete and glazed terracotta, and the copper chest's [Only concrete / and terracotta] filter leaves its dirt alone.")
def _(c):
    c.chest("copper", 2, 10, [("white_concrete", 8), ("red_glazed_terracotta", 4), ("dirt", 5)], block="waxed_copper_chest")
    c.sign(2, 10, ["[Only concrete", "and terracotta]"])
    c.chest("empty", 6, 10)
    c.chest("ct", 14, 10)
    c.sign(14, 10, ["[concrete-and-", "terracotta]"])
    c.golem(4, 10)
    return lambda: [expect(c, "ct", "white_concrete", 8), expect(c, "ct", "red_glazed_terracotta", 4),
                    expect(c, "copper", "dirt", 5), expect(c, "empty", "*", 0)]


@scenario("renamed-group-names", "edge", 240, "The short group names from 3.1.0 work whichever names config.yml has: [foliage] takes oak leaves, [materials] takes paper, [templates] takes a smithing template.")
def _(c):
    c.chest("copper", 2, 10, [("oak_leaves", 8), ("paper", 8), ("coast_armor_trim_smithing_template", 2)],
            block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("leaves", 10, 10)
    c.sign(10, 10, "[foliage]")
    c.chest("mats", 14, 10)
    c.sign(14, 10, "[materials]")
    c.chest("tpl", 18, 10)
    c.sign(18, 10, "[templates]")
    c.golem(4, 10)
    return lambda: [expect(c, "leaves", "oak_leaves", 8), expect(c, "mats", "paper", 8),
                    expect(c, "tpl", "coast_armor_trim_smithing_template", 2), expect(c, "empty", "*", 0)]


@scenario("group-alias-signs", "edge", 240, "group-aliases: {mechanisms: redstone, cooking: [food, seeds]}: [mechanisms] takes repeaters, [cooking] takes bread and wheat seeds, the empty chest gets nothing.", alone=True)
def _(c):
    set_options(c, group_aliases="{mechanisms: redstone, cooking: [food, seeds]}")
    c.chest("copper", 2, 10, [("repeater", 8), ("bread", 8), ("wheat_seeds", 8)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("mech", 10, 10)
    c.sign(10, 10, "[mechanisms]")
    c.chest("cook", 14, 10)
    c.sign(14, 10, "[cooking]")
    c.golem(4, 10)
    return lambda: [expect(c, "mech", "repeater", 8), expect(c, "cook", "bread", 8),
                    expect(c, "cook", "wheat_seeds", 8), expect(c, "empty", "*", 0)]


@scenario("group-alias-warnings", "edge", 30, "group-aliases: an alias for a group that doesn't exist, and one that is already a group's name, are warned about at reload.", alone=True)
def _(c):
    set_options(c, group_aliases="{gadgets: no-such-group, logs: redstone}")

    def check():
        log = "\n".join(c.log_lines())
        return [("group-aliases: 'gadgets' points to 'no-such-group', which isn't a group in groups. Ignored." in log,
                 "warned about gadgets -> no-such-group"),
                ("group-aliases: 'logs' is already the name of group 'logs'" in log, "warned about logs (already a group)")]
    return check


@scenario("junk-sign-text", "edge", 120, "Signs that aren't labels ([no such thing], [[logs]], logs, [🍞]) are ignored; the chest acts on its contents.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10, [("oak_log", 1)])
    raw_sign(c, 14, 10, ['"[no such thing xyz]"', '"[[logs]]"', '"logs"', '"[🍞]"'])
    summon_frame(c, 14, 10, None)  # an empty frame is no label either
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("label-plus-overflow", "edge", 180, "One chest signed [logs] and [Overflow]: birch logs match the label, a sculk shrieker uses it as overflow.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16), ("sculk_shrieker", 1)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("both", 14, 10)
    raw_sign(c, 14, 10, ['"[logs]"', '"[Overflow]"', '""', '""'])
    c.golem(4, 10)
    return lambda: [expect(c, "both", "birch_log", 16), expect(c, "both", "sculk_shrieker", 1), expect(c, "empty", "*", 0)]


@scenario("glow-frame-label", "edge", 120, "A glow item frame works as a label like a normal frame.")
def _(c):
    c.chest("copper", 2, 10, [("stone_pickaxe", 1)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("labelled", 14, 10)
    summon_frame(c, 14, 10, "stone_pickaxe", kind="glow_item_frame")
    c.golem(4, 10)
    return lambda: [expect(c, "labelled", "stone_pickaxe", 1), expect(c, "empty", "*", 0)]


@scenario("frame-on-top-beats-group", "edge", 150, "A frame on top showing birch logs (1 item) beats a nearer chest of oak logs (logs group) for birch.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("oak", 7, 10, [("oak_log", 1)])
    c.chest("birch", 16, 10)
    summon_frame(c, 16, 10, "birch_log", on_top=True)
    c.golem(4, 10)
    return lambda: [expect(c, "birch", "birch_log", 16), expect(c, "oak", "birch_log", 0)]


# ---------------------------------------------------------------- golems

@scenario("leashed-golem-ignored", "edge", 45, "A leashed idle golem is left alone: it doesn't fetch from overflow (vanilla doesn't sort with leashed golems).")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("overflow", 8, 10, [("granite", 16)])
    c.sign(8, 10, "[Overflow]")
    c.chest("stone", 14, 10, [("andesite", 1)])
    c.block(4, 6, "oak_fence")
    x, y, z = c.abs(4, 7)
    fx, fy, fz = c.abs(4, 6)
    c.run(f'summon minecraft:copper_golem {x + 0.5} {y} {z + 0.5} {{leash:[I;{fx},{fy},{fz}],active_effects:[{{id:"minecraft:luck",duration:-1,show_particles:0b}}]}}')
    return lambda: [(c.elapsed() >= 35, f"watched {c.elapsed():.0f}s of 35s"),
                    expect(c, "overflow", "granite", 16), (c.holding() == 0, f"golem holding {c.holding()} (want 0)")]


@scenario("fetcher-limit", "edge", 300, "Six idle golems, six fetchable items in one overflow chest: never more than 4 (fetchers-per-overflow-chest's default since 3.3.0) fetch from it at once, all 6 delivered.")
def _(c):
    items = [("birch_log", "oak_log", "logs"), ("granite", "andesite", "stone"), ("orange_wool", "white_wool", "wool"),
             ("red_stained_glass", "glass", "glass"), ("blue_dye", "red_dye", "dyes"), ("iron_ore", "coal_ore", "ores")]
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.double_chest("overflow", 11, 2, [(fetch, 16) for fetch, _, _ in items])
    c.sign(11, 2, "[Overflow]")
    for n, (fetch, seed, name) in enumerate(items):
        c.chest(name, 6 + 2 * n, 18, [(seed, 1)])
    for n in range(6):
        c.golem(3 + n, 10)

    def max_concurrent():
        active, peak = set(), 0
        for t, kind, item, chest in fetch_log(c):
            if kind == "start":
                active.add(item)
            else:
                active.discard(item)
            peak = max(peak, len(active))
        return peak

    def check():
        peak = max_concurrent()
        return [(peak <= 4, f"at most {peak} golems fetched from the overflow chest at once (want 4 or fewer)")] + \
               [expect(c, name, fetch, 16) for fetch, _, name in items]
    return check


@scenario("homeless-item-skipped", "edge", 480, "After a no-home item is returned, a birch log added behind it in the copper chest is taken first.")
def _(c):
    c.chest("copper", 2, 10, [("sculk_shrieker", 1)], block="waxed_copper_chest")
    c.chest("logs", 16, 10, [("oak_log", 1)])
    c.golem(4, 10)
    picked, added = Trigger(), Trigger()
    x, y, z = c.chests["copper"][0]

    def returned():
        return picked.at is not None and c.count("copper", "sculk_shrieker") == 1 and c.holding() == 0

    def check():
        picked.fire_when(lambda: c.holding("sculk_shrieker") > 0, lambda: None)
        added.fire_when(returned, lambda: c.run(f"item replace block {x} {y} {z} container.5 with minecraft:birch_log 16"))
        if added.at is None:
            return [(False, "waiting for the shrieker to be returned")]
        return [expect(c, "logs", "birch_log", 16), expect(c, "copper", "sculk_shrieker", 1)]
    return check


@scenario("sign-patterns-tags-properties", "edge", 200, "Signs with [#planks], [*_ore] and [@edible] work like group signs.")
def _(c):
    c.chest("copper", 2, 10, [("spruce_planks", 16), ("iron_ore", 8), ("bread", 8)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("planks", 10, 16)
    c.sign(10, 16, "[#planks]")
    c.chest("ores", 14, 16)
    c.sign(14, 16, "[*_ore]")
    c.chest("food", 18, 16)
    c.sign(18, 16, "[@edible]")
    c.golem(4, 10)
    return lambda: [expect(c, "planks", "spruce_planks", 16), expect(c, "ores", "iron_ore", 8),
                    expect(c, "food", "bread", 8), expect(c, "empty", "*", 0)]


@scenario("sign-on-wrong-block", "edge", 120, "A wall sign next to a chest but hung on a different block isn't the chest's label.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 14, 10)
    c.chest("logs", 8, 16, [("oak_log", 1)])
    # Chest at (14,10); a stone block north of it at (14,8) carries a sign at (14,9) facing south,
    # so the sign touches the chest but belongs to the stone block.
    c.block(14, 8, "stone")
    x, y, z = c.abs(14, 9)
    c.run(f'setblock {x} {y} {z} minecraft:oak_wall_sign[facing=south]{{front_text:{{messages:["[logs]","","",""]}}}}')
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("frame-on-wrong-block", "edge", 120, "An item frame on the block beside a chest (facing it) isn't the chest's label.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 14, 10)
    c.chest("logs", 8, 16, [("oak_log", 1)])
    # Stone at (12,10); a frame at (13,10) hangs on the stone facing east (toward the chest at 14,10).
    c.block(12, 10, "stone")
    x, y, z = c.abs(13, 10)
    c.run(f'summon minecraft:item_frame {x} {y} {z} {{Facing:5b,Item:{{id:"minecraft:birch_log",count:1}}}}')
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("unreachable-copper-chest-overflow-still-fetched", "edge", 200, "Two copper chests with items golems can't take: one walled in with glass, one under a stone block. An idle golem still fetches granite from [Overflow] into the stone chest.")
def _(c):
    c.chest("walled", 6, 4, [("dirt", 16)], block="waxed_copper_chest")
    for dx, dz in ((5, 4), (7, 4), (6, 3), (6, 5), (5, 3), (7, 3), (5, 5), (7, 5)):
        for dy in range(3):
            c.block(dx, dz, "glass", dy=dy)
    c.chest("covered", 14, 4, [("dirt", 16)], block="waxed_copper_chest")
    c.block(14, 4, "stone", dy=1)
    c.chest("overflow", 8, 14, [("granite", 16)])
    c.sign(8, 14, "[Overflow]")
    c.chest("stone", 14, 14, [("andesite", 1)])
    c.golem(8, 9)
    return lambda: [expect(c, "stone", "granite", 16), expect(c, "overflow", "granite", 0),
                    expect(c, "walled", "dirt", 16), expect(c, "covered", "dirt", 16)]


@scenario("unreachable-home-no-ping-pong", "edge", 150, "Granite's only home is walled off: an idle golem fetches it from overflow at most twice in two minutes, not over and over.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("overflow", 8, 10, [("granite", 16)])
    c.sign(8, 10, "[Overflow]")
    c.chest("stone", 16, 10, [("andesite", 1)])
    x, y, z = c.abs(16, 10)
    c.run(f"fill {x - 1} {y} {z - 1} {x + 1} {y + 1} {z + 1} minecraft:glass replace minecraft:air")  # glass box, chest inside
    c.golem(4, 10)

    def takes():
        return sum(1 for l in c.cell_lines() if "took" in l and "GRANITE" in l)

    def check():
        n = takes()
        return [(c.elapsed() >= 120, f"watched {c.elapsed():.0f}s of 120s"),
                (n <= 2, f"granite fetched {n} times (want 2 or fewer)"), conserved(c, "granite", 16)]
    return check


@scenario("home-just-out-of-range-up", "edge", 120, "The only log chest is 9 blocks up (vanilla's search reaches 8): it's ignored, the logs go to [Overflow].")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("high", 10, 16, [("oak_log", 1)], dy=9)
    c.chest("overflow", 14, 10)
    c.sign(14, 10, "[Overflow]")
    c.golem(4, 10)
    return lambda: [expect(c, "overflow", "birch_log", 16), expect(c, "high", "birch_log", 0)]


@scenario("home-out-of-range-side", "edge", 120, "The only log chest is beyond 32 blocks sideways (vanilla's search range): it's ignored, the logs go to [Overflow].")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    x, y, z = c.abs(54, 10)  # over 32 blocks from anywhere on the platform (x 0-20)
    c.chests["far"] = [(x, y, z)]  # first, so clear() removes it and the glowstone even if setup fails
    c.r.cmd(f"fill {x} {y - 1} {z} {x} {y} {z} minecraft:air")  # leftovers from an interrupted run
    c.run(f"setblock {x} {y - 1} {z} minecraft:glowstone")
    c.run(f"setblock {x} {y} {z} minecraft:chest[facing=south]")
    c.run(f"item replace block {x} {y} {z} container.0 with minecraft:oak_log 1")
    c.chest("overflow", 14, 10)
    c.sign(14, 10, "[Overflow]")
    c.golem(4, 10)
    return lambda: [expect(c, "overflow", "birch_log", 16), expect(c, "far", "birch_log", 0)]


@scenario("hopper-stream-into-copper-chest", "edge", 300, "A hopper feeds 64 birch logs into the copper chest bit by bit; the golem sorts the whole stream.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("hopper", 2, 10, block="hopper", dy=1, facing="down")
    c.chest("feed", 2, 10, [("birch_log", 64)], dy=2)
    c.chest("logs", 14, 10, [("oak_log", 1)])
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 64), (c.total("birch_log") == 64, f"{c.total('birch_log')} birch logs in total (want 64)")]


@scenario("frame-and-sign-together", "edge", 180, "A chest with a framed stone pickaxe and a [logs] sign takes both.")
def _(c):
    c.chest("copper", 2, 10, [("stone_pickaxe", 1), ("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("both", 14, 10)
    c.frame(14, 10, "stone_pickaxe")
    c.sign(14, 10, "[logs]")
    c.golem(4, 10)
    return lambda: [expect(c, "both", "stone_pickaxe", 1), expect(c, "both", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("fetch-goes-most-specific", "edge", 180, "A stew fetched from [Overflow] goes to the [stew] chest, not the [food] chest.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("overflow", 8, 10, [("mushroom_stew", 1)])
    c.sign(8, 10, "[Overflow]")
    c.chest("food", 12, 16)
    c.sign(12, 16, "[food]")
    c.chest("stew", 18, 16)
    c.sign(18, 16, "[stew]")
    c.golem(4, 10)
    return lambda: [expect(c, "stew", "mushroom_stew", 1), expect(c, "food", "mushroom_stew", 0)]


@scenario("label-beats-contents", "edge", 150, "A [logs] chest wins over a nearer unlabelled chest that already holds birch logs.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("has-birch", 7, 10, [("birch_log", 4)])
    c.chest("labelled", 16, 10)
    c.sign(16, 10, "[logs]")
    c.golem(4, 10)
    return lambda: [expect(c, "labelled", "birch_log", 16), expect(c, "has-birch", "birch_log", 4)]


@scenario("unreachable-best-falls-back", "edge", 200, "The most specific home (framed birch log) is walled off; the reachable [logs] chest gets the logs before [Overflow] is tried.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("framed", 16, 4)
    c.frame(16, 4, "birch_log")
    x, y, z = c.abs(16, 4)
    c.run(f"fill {x - 2} {y} {z - 1} {x + 1} {y + 1} {z + 1} minecraft:glass replace minecraft:air")  # wall it in, frame inside
    c.chest("logs", 16, 16)
    c.sign(16, 16, "[logs]")
    c.chest("overflow", 8, 16)
    c.sign(8, 16, "[Overflow]")
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "overflow", "birch_log", 0)]


@scenario("hopper-input-not-a-destination", "edge", 240, "An input chest drains through a hopper into a sunken copper chest: golems never put items back into it, so nothing loops.")
def _(c):
    c.chest("copper", 5, 10, block="waxed_copper_chest", dy=-1)   # sunk into the floor, still reachable
    c.chest("input", 6, 10, [("birch_log", 16)])
    x, y, z = c.abs(6, 10, -1)
    c.run(f"setblock {x} {y} {z} minecraft:hopper[facing=west]")  # under the input, emptying into the copper chest
    c.chests["hopper"] = [(x, y, z)]
    c.chest("logs", 16, 10, [("oak_log", 1)])
    c.golem(3, 12)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "input", "birch_log", 0), conserved(c, "birch_log", 16)]


@scenario("label-overflow-no-loop", "edge", 90, "A chest signed [logs] and [Overflow] holding birch logs: idle golems don't fetch the logs out just to put them back.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("both", 12, 10, [("birch_log", 16)])
    c.sign(12, 10, ["[logs]", "[Overflow]"])
    c.golem(4, 10)

    def fetches():
        return sum(1 for l in c.cell_lines() if "fetching" in l and "BIRCH_LOG" in l)

    def check():
        n = fetches()
        return [(c.elapsed() > 60, f"watched {c.elapsed():.0f}s of 60s"), (n == 0, f"{n} fetches of birch logs (want 0)"),
                expect(c, "both", "birch_log", 16)]
    return check


@scenario("hanging-sign-above", "edge", 120, "A hanging sign just above a chest (hung from the block over it) labels it.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10)
    c.block(14, 10, "oak_planks", dy=2)
    x, y, z = c.abs(14, 10, 1)
    c.run(f'setblock {x} {y} {z} minecraft:oak_hanging_sign{{front_text:{{messages:["[logs]","","",""]}}}}')
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("two-labels-one-line", "edge", 240, "One sign line can hold several labels: '[stone][logs]' takes granite and birch logs; a dirt block goes elsewhere.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 8), ("granite", 8), ("dirt", 4)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("both", 14, 10)
    c.sign(14, 10, "[stone][logs]")
    c.golem(4, 10)
    return lambda: [expect(c, "both", "birch_log", 8), expect(c, "both", "granite", 8), expect(c, "both", "dirt", 0),
                    expect(c, "empty", "dirt", 4)]


@scenario("fetch-skips-locked-overflow", "edge", 50, "A locked [Overflow] chest holds granite that has a home: idle golems leave it alone (vanilla golems can't open locked chests).")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")  # empty: nothing else to do
    x, y, z = c.abs(8, 10)
    c.run(f'setblock {x} {y} {z} minecraft:chest[facing=south]{{lock:{{items:"minecraft:diamond"}}}}')
    c.run(f"item replace block {x} {y} {z} container.0 with minecraft:granite 16")
    c.chests["overflow"] = [(x, y, z)]
    c.sign(8, 10, "[Overflow]")
    c.chest("stone", 14, 10, [("andesite", 1)])
    c.golem(4, 10)
    return lambda: [(c.elapsed() >= 40, f"watched {c.elapsed():.0f}s of 40s"),
                    expect(c, "overflow", "granite", 16), (c.holding() == 0, f"golem holding {c.holding()} (want 0)")]


@scenario("fetch-skips-blocked-overflow", "edge", 50, "An [Overflow] chest with a solid block on top (its lid can't open) holds granite with a home: idle golems leave it alone.")
def _(c):
    c.chest("copper", 2, 10, block="waxed_copper_chest")
    c.chest("overflow", 8, 10, [("granite", 16)])
    c.sign(8, 10, "[Overflow]")
    c.block(8, 10, "stone", dy=1)
    c.chest("stone", 14, 10, [("andesite", 1)])
    c.golem(4, 10)
    return lambda: [(c.elapsed() >= 40, f"watched {c.elapsed():.0f}s of 40s"),
                    expect(c, "overflow", "granite", 16), (c.holding() == 0, f"golem holding {c.holding()} (want 0)")]


@scenario("stacked-chests", "edge", 150, "A wall of chests stacked two high (a chest doesn't block the lid of the one below): birch logs reach the lower log chest, granite the upper stone chest.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 8), ("granite", 8)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10, [("oak_log", 1)])
    c.chest("stone", 14, 10, [("andesite", 1)], dy=1)
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 8), expect(c, "stone", "granite", 8), expect(c, "empty", "*", 0)]


@scenario("cat-on-chest", "edge", 150, "A sitting cat on the only log chest (vanilla can't open it): the birch logs go to [Overflow] instead.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 14, 10, [("oak_log", 1)])
    c.chest("overflow", 8, 4)
    c.sign(8, 4, "[Overflow]")
    x, y, z = c.abs(14, 10, 1)
    c.run(f"summon minecraft:cat {x + 0.5} {y} {z + 0.5} {{Sitting:1b,NoAI:1b,PersistenceRequired:1b}}")
    c.golem(4, 10)
    return lambda: [expect(c, "overflow", "birch_log", 16), expect(c, "logs", "birch_log", 0)]


@scenario("waterlogged-chest", "edge", 150, "A waterlogged log chest: vanilla golems walk up to it but never use it (and wait there forever), so it isn't a destination; the birch logs go to the empty chest.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    x, y, z = c.abs(14, 10)
    c.run(f"setblock {x} {y} {z} minecraft:chest[facing=south,waterlogged=true]")
    c.run(f"item replace block {x} {y} {z} container.0 with minecraft:oak_log 1")
    c.chests["logs"] = [(x, y, z)]
    c.golem(4, 10)
    return lambda: [expect(c, "empty", "birch_log", 16), expect(c, "logs", "birch_log", 0)]


@scenario("oxidized-copper-sources", "edge", 240, "Unwaxed, weathered and oxidized copper chests all work as sources, not just waxed ones.")
def _(c):
    c.chest("copper1", 2, 6, [("birch_log", 8)], block="copper_chest")
    c.chest("copper2", 2, 10, [("granite", 8)], block="weathered_copper_chest")
    c.chest("copper3", 2, 14, [("spruce_log", 8)], block="oxidized_copper_chest")
    c.chest("logs", 14, 8, [("oak_log", 1)])
    c.chest("stone", 14, 12, [("andesite", 1)])
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 8), expect(c, "logs", "spruce_log", 8), expect(c, "stone", "granite", 8)]


@scenario("junk-tag-signs", "edge", 150, "Signs reading [#], [#minecraft:] and [#a:b:c] cause no errors and are ignored: the chest still takes birch logs by its contents.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("empty", 6, 10)
    c.chest("logs", 14, 10, [("oak_log", 1)])
    c.sign(14, 10, ["[#]", "[#minecraft:]", "[#a:b:c]", "[# ]"])
    c.golem(4, 10)
    return lambda: [expect(c, "logs", "birch_log", 16), expect(c, "empty", "*", 0)]


@scenario("sealed-home-next-door", "edge", 330, "The only log chest is sealed in glass two blocks from the copper chest: the golem can never reach it, so the logs go back to the copper chest instead of being carried forever.")
def _(c):
    c.chest("copper", 2, 10, [("birch_log", 16)], block="waxed_copper_chest")
    c.chest("logs", 6, 10, [("oak_log", 1)])
    for dx, dz, dy in ((5, 10, 0), (7, 10, 0), (6, 9, 0), (6, 11, 0), (6, 10, 1),
                       (5, 10, 1), (7, 10, 1), (6, 9, 1), (6, 11, 1)):
        c.block(dx, dz, "glass", dy=dy)
    c.golem(3, 12)
    picked = []

    def check():
        in_chest, holding = c.count("copper", "birch_log"), c.holding()
        if in_chest == 0 and holding and not picked:
            picked.append(c.elapsed())
        return [(bool(picked), "golem picked the logs up"),
                (bool(picked) and in_chest == 16 and holding == 0, f"copper chest has {in_chest} birch logs back (want 16), golem holding {holding}"),
                expect(c, "logs", "birch_log", 0)]
    return check


# ---- a room with a floor above it (survival, 2026-10-29: golems upstairs never fetched)

def roofed_room(c, stairs=True):
    """Roof over the whole platform at dy=3 (golems stand on it at dy=4), a glass rail round its
    edge, and (optionally) a staircase in the north-east corner: up north from dz=5 to the roof."""
    x0, y0, z0 = c.abs(-1, -1, 3)
    x1, _, z1 = c.abs(21, 21, 3)
    c.run(f"fill {x0} {y0} {z0} {x1} {y0} {z1} minecraft:stone")
    for wall in (f"{x0} {y0 + 1} {z0} {x1} {y0 + 2} {z0}", f"{x0} {y0 + 1} {z1} {x1} {y0 + 2} {z1}",
                 f"{x0} {y0 + 1} {z0} {x0} {y0 + 2} {z1}", f"{x1} {y0 + 1} {z0} {x1} {y0 + 2} {z1}"):
        c.run(f"fill {wall} minecraft:glass")
    if stairs:
        for dz, dy in ((5, 0), (4, 1), (3, 2), (2, 3)):
            for below in range(dy):
                c.block(18, dz, "stone", dy=below)
            c.block(18, dz, "stone_stairs[facing=north]", dy=dy)
        c.block(18, 4, "air", dy=3)  # head room over the steps
        c.block(18, 3, "air", dy=3)


def golem_on_roof(c, dx, dz):
    x, y, z = c.abs(dx, dz, 4)
    c.run(f'summon minecraft:copper_golem {x + 0.5} {y} {z + 0.5} '
          '{active_effects:[{id:"minecraft:luck",duration:-1,show_particles:0b,show_icon:0b}]}')


@scenario("fetch-from-floor-above", "edge", 240, "A golem on the floor above the [Overflow] chest walks round by the stairs and fetches the granite (it used to stand on the roof over the chest forever).")
def _(c):
    roofed_room(c)
    c.chest("overflow", 10, 10, [("granite", 16)])
    c.sign(10, 10, "[Overflow]")
    c.chest("stone", 4, 10, [("andesite", 1)])
    golem_on_roof(c, 10, 10)
    return lambda: [expect(c, "stone", "granite", 16), expect(c, "overflow", "granite", 0)]


@scenario("fetch-no-path", "edge", 60, "With no way down from the roof, the golem isn't sent to stand over the [Overflow] chest: the plugin sees there's no path and skips it.")
def _(c):
    roofed_room(c, stairs=False)
    c.chest("overflow", 10, 10, [("granite", 16)])
    c.sign(10, 10, "[Overflow]")
    c.chest("stone", 4, 10, [("andesite", 1)])
    golem_on_roof(c, 10, 10)

    def check():
        skipped = [l for l in c.cell_lines() if "has no path to the overflow chest" in l]
        fetched = [l for l in c.cell_lines() if "fetching GRANITE" in l]
        return [(c.elapsed() > 20, "waited 20s"), (bool(skipped), "logged that there's no path"),
                (not fetched, f"never sent to fetch ({len(fetched)} tries)"),
                expect(c, "overflow", "granite", 16)]
    return check
