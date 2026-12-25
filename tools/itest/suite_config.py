"""config: bad config files. The plugin must warn, never crash, and never silently stop sorting.

Each scenario writes a variant of the real config.yml or groups.yml, reloads, checks the
reply and the log, then restores the originals and reloads again. (The runner also
restores them if anything goes wrong.)
"""
import os
import re
import time

from arena import CONFIG, GROUPS, scenario

ORIGINAL = {}


def original():
    if "text" not in ORIGINAL:
        ORIGINAL["text"] = open(CONFIG).read()
    return ORIGINAL["text"]


def original_groups():
    if "groups" not in ORIGINAL:
        ORIGINAL["groups"] = open(GROUPS).read()
    return ORIGINAL["groups"]


def restore(c):
    with open(CONFIG, "w") as f:
        f.write(original())
    with open(GROUPS, "w") as f:
        f.write(original_groups())
    return c.r.cmd("coppergolemclerk reload")


def try_config(c, text=None, groups=None):
    """Write config.yml and/or groups.yml, reload, restore. Returns (reply, plugin log lines, reply after restoring)."""
    original()
    original_groups()
    start = c.log.size()
    try:
        if text is not None:
            with open(CONFIG, "w") as f:
                f.write(text)
        if groups is not None:
            with open(GROUPS, "w") as f:
                f.write(groups)
        reply = re.sub(r"§.", "", c.r.cmd("coppergolemclerk reload"))
        time.sleep(1.5)  # the server writes its log file asynchronously
        lines = [l for l in c.log.since(start) if "CopperGolemClerk" in l or "Exception" in l]
    finally:
        restored = re.sub(r"§.", "", restore(c))
    return reply, lines, restored


def groups_count(reply):
    m = re.search(r"\((\d+) groups\)", reply)
    return int(m.group(1)) if m else None


def logged(lines, text):
    return any(text in l for l in lines)


@scenario("bad-group-entries", "config", 30, "Unknown tags, items and properties are reported by name; the rest of the config still loads.", alone=True)
def _(c):
    bad = ('  broken:\n    - "#minecraft:not_a_tag"\n    - NOT_AN_ITEM\n    - "@nonsense"\n'
           '  nothing:\n    - "*ZZZ_NO_SUCH*"\n')
    groups = original_groups().replace("\ngroups:\n", "\ngroups:\n" + bad, 1)
    reply, lines, restored = try_config(c, groups=groups)
    want = groups_count(restored)
    return lambda: [
        (groups_count(reply) == (want or 0) + 2, f"reply: {reply.strip()} (want {(want or 0) + 2} groups)"),
        (logged(lines, "unknown item tag #minecraft:not_a_tag"), "warned about the unknown tag"),
        (logged(lines, "unknown item NOT_AN_ITEM"), "warned about the unknown item"),
        (logged(lines, "unknown property @nonsense"), "warned about the unknown property"),
        (logged(lines, "'nothing' matches no items"), "warned that a group matches nothing"),
        (groups_count(restored) == want, f"restored: {restored.strip()}")]


@scenario("bad-match-mode", "config", 30, "An invalid match-mode is reported and 'all' is used.", alone=True)
def _(c):
    text = re.sub(r"(?m)^match-mode: .*$", "match-mode: sometimes", original())
    reply, lines, restored = try_config(c, text)
    return lambda: [(logged(lines, "match-mode must be 'all' or 'any'"), "warned about match-mode"),
                    (logged(lines, "match-mode: all"), "fell back to 'all'"),
                    ("reloaded" in reply, f"reply: {reply.strip()}")]


@scenario("bad-numbers", "config", 30, "Zero, negative and non-numeric timings load without errors (clamped to safe minimums).", alone=True)
def _(c):
    text = original()
    for key, value in (("search-distance", "-5"), ("fetchers-per-overflow-chest", "-1"),
                       ("homeless-retry-minutes", "abc")):
        text = re.sub(rf"(?m)^{key}: .*$", f"{key}: {value}", text)
    reply, lines, restored = try_config(c, text)
    return lambda: [("reloaded" in reply, f"reply: {reply.strip()}"),
                    (logged(lines, "fetchers-per-overflow-chest must be 0 (no limit) or more"), "warned about fetchers-per-overflow-chest"),
                    (not logged(lines, "Exception"), "no exception in the log")]


@scenario("settings-report", "config", 30, "/cgc settings names an old default, a typo (with the real name), a retired setting and a load warning, and explains one setting.", alone=True)
def _(c):
    text = re.sub(r"(?m)^fetchers-per-overflow-chest: .*$", "fetchers-per-overflow-chest: 2", original())
    text = re.sub(r"(?m)^search-distance: .*$", "search-distance: -5", text)
    text = text.rstrip("\n") + "\ncarry-amont: 32\nmatching-chest-timeout-seconds: 30\n"
    original()
    try:
        with open(CONFIG, "w") as f:
            f.write(text)
        c.r.cmd("coppergolemclerk reload")
        report = re.sub(r"§.", "", c.r.cmd("coppergolemclerk settings"))
        one = re.sub(r"§.", "", c.r.cmd("coppergolemclerk settings fetchers-per-overflow-chest"))
    finally:
        restore(c)
    return lambda: [("fetchers-per-overflow-chest: 2 (the default until 3.3.0; now 4)" in report, "old default named"),
                    ("carry-amont: 32 (did you mean carry-amount?)" in report, "typo named, with the real setting"),
                    ("matching-chest-timeout-seconds (" in report, "retired setting named"),
                    ("search-distance must be" in report, "load warning shown"),
                    ("groups" not in report.replace("item groups: /cgc groups", "").replace("/cgc groups", ""),
                     "item groups left out"),
                    (one.startswith("fetchers-per-overflow-chest: 2") and "0 = no limit" in one,
                     f"one setting explained: {one[:120]}")]


@scenario("config-command", "config", 30, "/cgc config changes one line of config.yml and applies it at once; a value the reload refuses is put back; default restores the default.", alone=True)
def _(c):
    before = original()
    try:
        set_reply = re.sub(r"§.", "", c.r.cmd("coppergolemclerk config tidy-chests false"))
        after_set = open(CONFIG).read()
        shown = re.sub(r"§.", "", c.r.cmd("coppergolemclerk settings tidy-chests"))
        bad_reply = re.sub(r"§.", "", c.r.cmd("coppergolemclerk config carry-amount 99"))
        after_bad = open(CONFIG).read()
        default_reply = re.sub(r"§.", "", c.r.cmd("coppergolemclerk config tidy-chests default"))
        after_default = open(CONFIG).read()
    finally:
        restore(c)
    changed = [b for a, b in zip(before.split("\n"), after_set.split("\n")) if a != b]
    return lambda: [("Set tidy-chests to false" in set_reply, f"reply: {set_reply.strip()[:120]}"),
                    (changed == ["tidy-chests: false"] and len(after_set) == len(before) + 1,
                     f"only the setting's line changed: {changed}"),
                    (shown.startswith("tidy-chests: false"), f"applied without a reload: {shown[:80]}"),
                    ("carry-amount wasn't changed" in bad_reply and "must be 1 to 64" in bad_reply,
                     f"bad value refused: {bad_reply.strip()[:120]}"),
                    (after_bad == after_set, "refused value not left in config.yml"),
                    ("Set tidy-chests to true (was false)" in default_reply, f"default: {default_reply.strip()[:120]}"),
                    (after_default == before, "default put the file back as it was")]


@scenario("config-command-number-like-words", "config", 30, "/cgc config disabled-worlds 007 0x1f 2026-12-20: the world names are written as text, not read back as 7, 31 and a date.", alone=True)
def _(c):
    try:
        reply = re.sub(r"§.", "", c.r.cmd("coppergolemclerk config disabled-worlds 007 0x1f 2026-12-20"))
        written = [l for l in open(CONFIG).read().split("\n") if l.startswith("disabled-worlds:")]
        shown = re.sub(r"§.", "", c.r.cmd("coppergolemclerk settings disabled-worlds"))
    finally:
        restore(c)
    return lambda: [("Set disabled-worlds to [007, 0x1f, 2026-12-20]" in reply, f"reply: {reply.strip()[:120]}"),
                    (written == ["disabled-worlds: ['007', '0x1f', '2026-12-20']"], f"config.yml: {written}"),
                    ("007" in shown and "0x1f" in shown and "2026-12-20" in shown, f"settings: {shown.strip()[:120]}")]


@scenario("config-command-linked", "config", 30, "A config.yml that is a symbolic link (to config-linked-target.yml) stays a link after /cgc config: the file it points to gets the change.", alone=True)
def _(c):
    target = os.path.join(os.path.dirname(CONFIG), "config-linked-target.yml")
    before = original()
    os.replace(CONFIG, target)  # same file (owner, mode); config.yml becomes a link to it
    os.symlink(os.path.basename(target), CONFIG)
    try:
        reply = re.sub(r"§.", "", c.r.cmd("coppergolemclerk config tidy-chests false"))
        linked = os.path.islink(CONFIG)
        in_target = open(target).read()
    finally:
        if os.path.islink(CONFIG):
            os.remove(CONFIG)
            os.replace(target, CONFIG)
        elif os.path.exists(target):
            os.remove(target)  # the link was replaced by a plain config.yml; restore() rewrites it
        restore(c)
    changed = [b for a, b in zip(before.split("\n"), in_target.split("\n")) if a != b]
    return lambda: [("Set tidy-chests to false" in reply, f"reply: {reply.strip()[:120]}"),
                    (linked, "config.yml is still a symbolic link"),
                    (changed == ["tidy-chests: false"], f"the linked file got the change: {changed}")]


@scenario("groups-report", "config", 30, "/cgc groups names a bad entry, an item put in a second group (and which group wins), a missing built-in group with the older name kept instead, and changed groups; it shows one group and one item.", alone=True)
def _(c):
    text = original_groups().replace('  ores:\n    - "*_ORE"\n', '  ores:\n    - "*_ORE"\n    - DIAMOND\n    - "*ZZZ*"\n', 1)
    text = text.replace("  templates:\n", "  smithing-templates:\n", 1)
    original()
    try:
        with open(GROUPS, "w") as f:
            f.write(text)
        c.r.cmd("coppergolemclerk reload")
        report = re.sub(r"§.", "", c.r.cmd("coppergolemclerk groups"))
        one = re.sub(r"§.", "", c.r.cmd("coppergolemclerk groups ores"))
        item = re.sub(r"§.", "", c.r.cmd("coppergolemclerk groups item diamond"))
    finally:
        restore(c)
    return lambda: [("Group 'ores': *ZZZ* matches no items." in report, "bad entry named"),
                    ("ores + ingots-and-gems: 1 item (diamond); ingots-and-gems is preferred" in report,
                     "overlap named, with the group golems prefer"),
                    ("templates (19 items; your groups.yml has smithing-templates instead" in report,
                     "missing built-in group, with the older name kept"),
                    ("ores: 1 added" in report, "changed group counted"),
                    (one.startswith("Group ores: ") and "diamond" in one and "Not in the built-in group: diamond" in one,
                     f"one group shown: {one[:160]}"),
                    (item.startswith("diamond is in ") and "ingots-and-gems first" in item, f"item shown: {item[:160]}")]


@scenario("missing-groups", "config", 30, "A groups.yml with no groups section is reported, and loads with 0 groups.", alone=True)
def _(c):
    groups = original_groups()[:original_groups().index("\ngroups:\n")] + "\n"
    reply, lines, restored = try_config(c, groups=groups)
    return lambda: [(logged(lines, "No 'groups' section in groups.yml"), "warned about the missing groups section"),
                    (groups_count(reply) == 0, f"reply: {reply.strip()}")]


@scenario("yaml-syntax-error", "config", 30, "A YAML typo keeps the previous settings and tells you the line, instead of silently loading 0 groups.",
          alone=True, allow_errors=("config.yml could not be read", "Cannot load plugins/CopperGolemClerk/config.yml"))
def _(c):
    # An unclosed flow list is a hard YAML error (an unclosed quote isn't: quoted strings may span lines).
    text = original().rstrip("\n") + "\n  broken: [unclosed\n"
    reply, lines, restored = try_config(c, text)
    return lambda: [("could not be read" in reply, f"reply: {reply.strip()}"),
                    ("line " in reply, "reply names the line with the problem"),
                    (logged(lines, "Keeping the previous settings"), "log says the previous settings were kept"),
                    (groups_count(restored) and groups_count(restored) > 0, f"restored: {restored.strip()}")]


@scenario("groups-yaml-syntax-error", "config", 30, "A YAML typo in groups.yml keeps the previous settings and groups and names the line; a settings change made alongside it doesn't apply either.",
          alone=True, allow_errors=("groups.yml could not be read",))
def _(c):
    text = re.sub(r"(?m)^match-mode: .*$", "match-mode: any", original())
    groups = original_groups().rstrip("\n") + "\n  broken: [unclosed\n"
    reply, lines, restored = try_config(c, text, groups)
    return lambda: [("groups.yml could not be read" in reply, f"reply: {reply.strip()}"),
                    ("line " in reply, "reply names the line with the problem"),
                    (logged(lines, "Keeping the previous settings and groups"), "log says nothing changed"),
                    (not logged(lines, "match-mode: any"), "match-mode wasn't applied"),
                    (groups_count(restored) and groups_count(restored) > 0, f"restored: {restored.strip()}")]


@scenario("groups-left-in-config", "config", 30, "Groups put back into config.yml are ignored with a warning; groups.yml's groups stay in use.", alone=True)
def _(c):
    text = original().rstrip("\n") + "\n\ngroups:\n  stuff:\n    - DIRT\n"
    reply, lines, restored = try_config(c, text)
    return lambda: [(logged(lines, "config.yml has groups or group-aliases, which are ignored"), "warned the groups are ignored"),
                    (groups_count(reply) == groups_count(restored), f"reply: {reply.strip()} (groups.yml's count)")]


@scenario("minimal-config", "config", 30, "An empty config.yml (no settings at all) loads with every setting at its default, and the groups from groups.yml.", alone=True)
def _(c):
    reply, lines, restored = try_config(c, "")
    return lambda: [(groups_count(reply) == groups_count(restored), f"reply: {reply.strip()}"),
                    (not logged(lines, "Exception"), "no exception in the log")]


@scenario("console-commands", "config", 30, "From the console: /cgc check explains it's for players, an unknown subcommand and bare /cgc show the help list.", alone=True)
def _(c):
    check = re.sub(r"§.", "", c.r.cmd("coppergolemclerk check"))
    usage = re.sub(r"§.", "", c.r.cmd("coppergolemclerk frobnicate"))
    alias = re.sub(r"§.", "", c.r.cmd("cgc"))
    return lambda: [("Only players" in check, f"/cgc check -> {check.strip()}"),
                    ("Unknown command 'frobnicate'" in usage and "/cgc reload" in usage, f"/cgc frobnicate -> {usage.strip()}"),
                    ("Copper Golem Clerk commands" in alias, f"/cgc -> {alias.strip()}")]


@scenario("config-name-warnings", "config", 30, "A group named 'overflow' and a misspelled disabled world are warned about.", alone=True)
def _(c):
    groups = original_groups().replace("\ngroups:\n", "\ngroups:\n  overflow:\n    - DIRT\n", 1)
    text = re.sub(r"(?m)^disabled-worlds: .*$", "disabled-worlds: [no_such_world_xyz]", original())
    reply, lines, restored = try_config(c, text, groups)
    return lambda: [(logged(lines, "Group 'overflow' can't be used on signs"), "warned about the 'overflow' group"),
                    (logged(lines, "no world named 'no_such_world_xyz'"), "warned about the unknown world"),
                    ("reloaded" in restored, f"restored: {restored.strip()}")]


@scenario("bad-mode-and-greet-settings", "config", 30, "Bad values for golem-toggle-item, mode-markers and greet-cooldown-minutes load without errors; an unknown toggle item is reported.", alone=True)
def _(c):
    text = original()
    for key, value in (("golem-toggle-item", "not_an_item"), ("mode-markers", "maybe"),
                       ("greet-other-golems", "yes please"), ("greet-cooldown-minutes", "-3")):
        if re.search(rf"(?m)^{key}: ", text):
            text = re.sub(rf"(?m)^{key}: .*$", f"{key}: {value}", text)
        else:
            text += f"\n{key}: {value}\n"
    text += "\nmode-marker-height: banana\n"
    reply, lines, restored = try_config(c, text)
    return lambda: [("reloaded" in reply, f"reply: {reply.strip()}"),
                    (logged(lines, "golem-toggle-item: no item named 'not_an_item'"), "warned about the toggle item"),
                    (not logged(lines, "Exception"), "no exception in the log")]



@scenario("toggle-item-air-and-none", "config", 30, "golem-toggle-item: air is reported (not an item); none turns switching off quietly.", alone=True)
def _(c):
    text = re.sub(r"(?m)^golem-toggle-item: .*$", "golem-toggle-item: air", original())
    reply, lines, restored = try_config(c, text)
    text2 = re.sub(r"(?m)^golem-toggle-item: .*$", "golem-toggle-item: none", original())
    reply2, lines2, _ = try_config(c, text2)
    return lambda: [(logged(lines, "golem-toggle-item: no item named 'air'"), "warned about air"),
                    (not logged(lines2, "golem-toggle-item"), "none: no warning"),
                    (not logged(lines + lines2, "Exception"), "no exception in the log")]
