"""find: /cgc find <item> <x> <y> <z> [world] from the console.

The console sees every container; what players may see (claims, locks) needs a player
and is checked by hand. Searches are centred on the platform's middle (10, 10).
"""
import re

from arena import scenario
from suite_options import set_options
from suite_tidy import put_book


def find(c, what, dx=10, dz=10):
    x, y, z = c.abs(dx, dz)
    return re.sub(r"§.", "", c.r.cmd(f"cgc find {what} {x} {y} {z}"))


def has(reply, text):
    return text in reply, f"says '{text}'" + ("" if text in reply else f"; got: {reply.strip()[:300]}")


SHULKER = 'shulker_box[minecraft:container=[{slot:0,item:{id:"minecraft:diamond",count:5}}]]'


@scenario("find-item", "find", 30, "/cgc find birch_log: the total, each chest nearest first with its label, and a double chest counted once.")
def _(c):
    c.chest("near", 12, 10, [("birch_log", 10)])
    c.chest("far", 20, 18, [("birch_log", 3), ("oak_log", 7)])
    c.sign(20, 18, "[Logs]")
    c.double_chest("double", 4, 14, [("birch_log", 20)])
    c.chest("other", 16, 4, [("dirt", 5)])

    def check():
        reply = find(c, "birch_log")
        lines = [l for l in reply.splitlines() if " in chest" in l]
        order = [int(l.split()[0]) for l in lines]
        return [has(reply, "33 birch log in 3 containers"),
                (order == [10, 20, 3], f"nearest first: counts {order} (want [10, 20, 3])"),
                has(reply, "in chest [Logs] at"),
                ("dirt" not in reply, "dirt chest not listed")]
    return check


@scenario("find-group", "find", 30, "/cgc find logs (a group) counts every kind of log; several words work: /cgc find birch log.")
def _(c):
    c.chest("a", 12, 10, [("birch_log", 4)])
    c.chest("b", 14, 10, [("oak_log", 6)])

    def check():
        group = find(c, "logs")
        words = find(c, "birch log")
        return [has(group, "10 logs (group logs) in 2 containers"), has(words, "4 birch log in 1 container")]
    return check


@scenario("find-in-shulker", "find", 30, "/cgc find diamond counts diamonds inside a shulker box in a chest, and says so.")
def _(c):
    c.chest("box", 12, 10, [(SHULKER, 1), ("diamond", 2)])

    def check():
        reply = find(c, "diamond")
        return [has(reply, "7 diamond in 1 container"), has(reply, "(5 in shulker boxes)")]
    return check


@scenario("find-other-containers", "find", 30, "/cgc find looks in barrels and copper chests too.")
def _(c):
    c.chest("barrel", 12, 10, [("granite", 3)], block="barrel")
    c.chest("copper", 14, 10, [("granite", 4)], block="waxed_copper_chest")

    def check():
        reply = find(c, "granite")
        return [has(reply, "7 granite in 2 containers"), has(reply, "in barrel at"), has(reply, "in waxed copper chest at")]
    return check


@scenario("find-nothing", "find", 30, "/cgc find for an item nobody has says none; a word that isn't an item says so; no item gives the usage.")
def _(c):
    c.chest("a", 12, 10, [("dirt", 1)])
    x, y, z = c.abs(10, 10)

    def check():
        return [has(find(c, "emerald"), "No emerald in containers within"),
                has(find(c, "frobnitz"), "'frobnitz' isn't an item, group, pattern, tag or enchantment"),
                has(re.sub(r"§.", "", c.r.cmd("cgc find")), "Usage: /cgc find <item> <x> <y> <z> [world]")]
    return check


@scenario("find-enchantment", "find", 30, "/cgc find looting finds Looting books and gear with their levels, also as a book's second enchantment; looting_3 only level III; 'looting books' leaves out gear.")
def _(c):
    c.chest("near", 12, 10, [("diamond_sword[enchantments={\"minecraft:looting\":3}]", 1)])
    put_book(c, 12, 10, 5, looting=1)
    c.chest("far", 16, 10, [("diamond_sword", 1)])
    put_book(c, 16, 10, 5, fire_aspect=2, looting=3)
    c.chest("other", 20, 10)
    put_book(c, 20, 10, 0, mending=1)

    def check():
        every, third, books = find(c, "looting"), find(c, "looting_3"), find(c, "looting books")
        return [has(every, "2 books and 1 other item with Looting in 2 containers"),
                has(every, ": book (Looting I), diamond sword (Looting III)"),
                has(third, "1 book and 1 other item with Looting III in 2 containers"),
                has(books, "2 books with Looting in 2 containers"),
                has(find(c, "smite"), "No books or gear with Smite in containers within")]
    return check


@scenario("find-enchantment-in-shulker", "find", 30, "/cgc find mending counts a Mending book inside a shulker box in a chest, and says so.")
def _(c):
    c.chest("box", 12, 10, [('shulker_box[minecraft:container=[{slot:0,item:{id:"minecraft:enchanted_book",count:1,'
                             'components:{"minecraft:stored_enchantments":{"minecraft:mending":1}}}}]]', 1)])

    def check():
        reply = find(c, "mending")
        return [has(reply, "1 book with Mending in 1 container"), has(reply, "(1 in shulker boxes)"), has(reply, ": book (Mending)")]
    return check


@scenario("find-radius", "find", 40, "find-radius: 5 leaves out a chest 8 blocks away.", alone=True)
def _(c):
    set_options(c, find_radius="5")
    c.chest("near", 13, 10, [("birch_log", 2)])
    c.chest("far", 18, 10, [("birch_log", 9)])
    return lambda: [has(find(c, "birch_log"), "2 birch log in 1 container within 5 blocks")]


@scenario("find-radius-argument", "find", 40, "/cgc find <item> <x> <y> <z> <radius> finds a chest 42 blocks away that the default 32 misses; 'music disc 13' stays one item, '<item> <n>' is a radius.")
def _(c):
    c.chest("near", 12, 10, [("birch_log", 2)])
    c.chest("far", 52, 10, [("birch_log", 9), ("music_disc_13", 1)])
    x, y, z = c.abs(10, 10)

    def ask(text):
        return re.sub(r"§.", "", c.r.cmd(f"cgc find {text}"))

    def check():
        default = ask(f"birch_log {x} {y} {z}")
        wide = ask(f"birch_log {x} {y} {z} 50")
        words = ask(f"birch log {x} {y} {z} 50")
        disc = ask(f"music disc 13 {x} {y} {z}")
        disc_wide = ask(f"music disc 13 {x} {y} {z} 50")
        bad = ask(f"birch_log {x} {y} {z} 0")
        return [has(default, "2 birch log in 1 container within 32 blocks"),
                has(wide, "11 birch log in 2 containers within 50 blocks"),
                has(words, "11 birch log in 2 containers within 50 blocks"),
                has(disc, "No music disc 13 in containers within 32 blocks"),
                has(disc_wide, "1 music disc 13 in 1 container within 50 blocks"),
                has(bad, "The radius must be a whole number of 1 or more.")]
    return check


@scenario("find-says-unloaded-chunks", "find", 30, "/cgc find says when chunks in range weren't loaded (so weren't searched), and says nothing when all were.")
def _(c):
    c.chest("near", 12, 10, [("birch_log", 2)])
    x, y, z = c.abs(10, 10)

    def check():
        here = ask_find(c, f"birch_log {x} {y} {z} 5")
        # far from any arena: nothing there is loaded (x 4990..5010 -> 3 chunks, z 899990..900010 -> 2)
        away = ask_find(c, f"birch_log 5000 {y} 900000 10")
        return [has(here, "2 birch log in 1 container within 5 blocks"),
                ("loaded" not in here, f"no note when every chunk in range is loaded: {here!r}"),
                has(away, "No birch log in containers within 10 blocks"),
                has(away, "6 of the 6 chunks in range aren't loaded, so they weren't searched.")]
    return check


def ask_find(c, text):
    return re.sub(r"§.", "", c.r.cmd(f"cgc find {text}"))


@scenario("find-radius-above-max", "find", 40, "find-max-radius does not limit the console: a radius of 100 over a max of 40 still finds a chest 42 away.", alone=True)
def _(c):
    set_options(c, find_max_radius="40")
    c.chest("far", 52, 10, [("birch_log", 9)])
    x, y, z = c.abs(10, 10)
    return lambda: [has(re.sub(r"§.", "", c.r.cmd(f"cgc find birch_log {x} {y} {z} 100")),
                        "9 birch log in 1 container within 100 blocks")]


@scenario("find-disabled", "find", 30, "find-enabled: false turns /cgc find off.", alone=True)
def _(c):
    set_options(c, find_enabled="false")
    c.chest("a", 12, 10, [("birch_log", 2)])
    return lambda: [has(find(c, "birch_log"), "/cgc find is turned off on this server")]


@scenario("find-related-hint", "find", 30, "/cgc find torch counts only torches, then names the copper and soul torches nearby and suggests *torch*.")
def _(c):
    c.chest("a", 12, 10, [("torch", 5), ("copper_torch", 7)])
    c.chest("b", 14, 10, [("soul_torch", 3)])

    def check():
        reply = find(c, "torch")
        return [has(reply, "5 torch in 1 container"),
                has(reply, "Also nearby: 7 copper torch, 3 soul torch. /cgc find *torch* finds everything with \"torch\" in its name.")]
    return check


@scenario("find-related-hint-when-none", "find", 30, "/cgc find torch with only copper torches nearby: none found, and the hint names the copper torches.")
def _(c):
    c.chest("a", 12, 10, [("copper_torch", 7)])

    def check():
        reply = find(c, "torch")
        return [has(reply, "No torch in containers"), has(reply, "Also nearby: 7 copper torch.")]
    return check


@scenario("find-no-hint-when-covered", "find", 30, "No hint when the search already covers every name match: /cgc find *torch and /cgc find logs.")
def _(c):
    c.chest("a", 12, 10, [("torch", 5), ("copper_torch", 7), ("oak_log", 4)])

    def check():
        pattern = find(c, "*torch")
        group = find(c, "logs")
        return [has(pattern, "12 *torch"), ("Also nearby" not in pattern, "no hint for *torch"),
                ("Also nearby" not in group, f"no hint for logs; got: {group.strip()[:200]}")]
    return check
