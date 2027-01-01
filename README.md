# Copper Golem Clerk

**Copper golems that sort your storage.**

Drop anything into a copper chest and your golems file it away. Birch logs go in with the
oak logs, a diamond pickaxe goes to the tools, and the mixed loot from your last mining
trip ends up in a dozen tidy chests. Label a chest with a sign like `[logs]` or `[Ores]`,
or put one item in it to say what it's for. Golems pick the right chest, walk straight to
it, keep the chests tidy, and tell you when one is full.

This is a Paper plugin for **Paper 26.3**, newest build (Java 25). It works out of
the box with 58 item groups that cover nearly every survival item. Everything else
is optional.

Download it from [Hangar](https://hangar.papermc.io/mhardin18/CopperGolemClerk),
[Modrinth](https://modrinth.com/plugin/copper-golem-clerk) or
[GitHub](https://github.com/mhardin18/copperGolemClerk/releases/latest).

## Features

**Sorting that understands your storage**
- **Groups:** a golem carrying birch logs uses the chest of oak logs. A stew goes with the
  food, a pickaxe with the tools. 58 groups ship ready to use. You can edit them or
  add your own, or give a group other names with `group-aliases`.
- **Sign and item frame labels:** `[logs]`, `[oak log]`, `[*_ORE]`, `[#planks]`, or an item in
  a frame. The most specific chest wins: `[stews]` beats `[food]` for a stew.
- **A chest per enchantment:** `[Mending]`, `[Efficiency]`, `[Books: Silk, Aqua]` or a range
  like `[Bk: A-E]` send enchanted books to their own chests.
- **`[Overflow]` chests** catch anything without a home. Idle golems move items back out
  once you add a chest for them.
- **`[No Golems]`** keeps golems out of a chest. **`[Only ...]`** on a copper chest makes
  golems take only some items out of it.
- Golems walk straight to the right chest instead of dropping things in the first
  empty one. They put back what they can't place.
- **Tidy chests:** partial stacks are merged and like items kept together, and enchanted
  books are put in order A to Z by enchantment.

**Bigger, faster storage rooms**
- **Taller stacks** (a setting): golems reach chests up to 6 rows high (vanilla: 2).
- **Bigger storage areas** (a setting): golems look up to 128 blocks away for chests (vanilla: 32).
- **Barrels and shulker boxes** as destinations (a setting).
- **Bigger loads** (a setting): carry up to 64 items a trip instead of 16.
- **Golems run your furnaces:** label a furnace `[raw iron]`. Golems feed it from your
  `[Furnace Supply]` chest, fuel it from your `[Fuel]` chest and sort what comes out.
- **Golems give way** to each other in narrow aisles instead of getting stuck.
- **Lids open and golems reach in** when they move items for you, so you can see which chest they used.

**Golems that look after themselves**
- **Lost golems walk home**, and you're told where one is if it's stuck.
- Golems **keep off trapdoors**, **stay out of portals** and **keep out of cauldrons** that
  hold lava, water or powder snow.
- Idle golems **say hello** to iron and snow golems and **sit on cushions**.
- Every golem death is logged with its cause.

**For players**
- **`/cgc find <item> [radius]`:** which chests near you hold something, or books and gear with an
  enchantment (`/cgc find looting`). The nearest glow.
  By default players only search their own GriefPrevention claims.
- **`/cgc check`:** explains a chest you could open and suggests a sign label from what's in
  it. Without a chest, it says which groups the item in your hand is in.
- **`/cgc route [item]`:** where golems at the chest you're looking at would take an item, and why.
- **`/cgc overflow`:** what's piling up in the overflow chests near you, and what label would
  give each item a home.
- **`/cgc label`:** what to write on a chest's sign, from what's in it.
- **`/cgc storage`:** how full the storage around you is, by label, fullest first.
- **`/cgc stats`:** what golems have sorted in your claims today, in the last 7 days and all time.
- **`/cgc golems [radius]`:** your own golems and where they are (only with `golems-command-for-players`).
- **`/cgc getmanual`:** gives you a book that explains how to set up sorting.
- **`/cgc help`:** the commands. `/cgc help <command>` explains one.
- **Full-chest alerts** go to the claim owner, even if they're offline.
- **Status labels:** hold bamboo to see what each golem is doing.
- A **join summary** of what golems sorted while you were away.
- Right-click a golem with bamboo to switch it **back to vanilla**.

**For admins**
- **`/cgc check`** explains any chest: what its labels mean, what it takes, what stops
  golems using it, and what sign label to give it.
- **`/cgc overflow`** lists what's in overflow chests and what label would give each item a home.
- **`/cgc stats`** shows how much the golems have sorted, server-wide.
- **`/cgc golems`** lists the 10 nearest golems (`/cgc golems all`: every world, up to 100): where
  each is, what it's carrying and whether it's lost.
- **`/cgc settings`** lists the settings that differ from the defaults, including old
  defaults an upgrade kept and misspelt settings.
- **`/cgc config`** changes one setting from in game and applies it at once.
- **`/cgc groups`** compares your item groups with the built-in ones and lists their
  problems, such as entries that match no item.
- **Golem limits** (optional, off by default) cap how many golems in one claim use the
  plugin.
- **Load tested** with up to 200 golems. A working golem costs about 0.1 ms per tick, the
  same as in vanilla.

Every feature has a setting. See [Settings reference](#settings-reference).

## Requirements

- A [Paper](https://papermc.io/downloads/paper) server, version **26.3**, newest build (build 279 when 3.5.0 was released).
  Build 190 of 26.3 added the golem sorting event. On older builds the plugin logs why and turns itself off.
- Java **25**

Spigot and Bukkit aren't supported. The plugin uses Paper-only golem events.

### Which Paper versions are supported

Each release supports the newest Paper version it's made for and the two before it. A release
for Paper 27.1, for example, also runs on 26.4 and 26.3. Small updates such as 26.4.1 count as
part of 26.4.

Within each supported Paper version, only its newest build is supported and tested in game.
Older builds of the same version may work, but they aren't tested or supported. If you have a
problem on one, update Paper to the newest build first.

| Copper Golem Clerk | Newest Paper build when it was released |
|---|---|
| 3.5.0 | Paper 26.3 build 279 |

This table is updated with every plugin release.

Every build of the plugin is also checked to compile against older Paper versions, down to 26.3
build 190. Nothing older than 26.3 build 190 can work, because it doesn't have the golem sorting
event.

| Paper version | Compiled against in every build | Full in-game tests before a release | Supported |
|---|---|---|---|
| Newest build of the newest three versions | yes | yes | yes |
| Older builds and older versions | yes, until one no longer compiles | no | no: it may work, but it isn't tested in game |

A feature that needs a newer Paper version does nothing on older ones. When a version is no longer
supported, or no longer compiles, the [changelog](CHANGELOG.md) says so.

## Install

1. Download `CopperGolemClerk-<version>.jar` from
   [Hangar](https://hangar.papermc.io/mhardin18/CopperGolemClerk),
   [Modrinth](https://modrinth.com/plugin/copper-golem-clerk) or the
   [latest GitHub release](https://github.com/mhardin18/copperGolemClerk/releases/latest).
   GitHub release tags name the Paper version they're for (for example `v3.4.2-paper26.3`).
2. Put the jar in your server's `plugins/` folder.
3. Restart the server (don't use `/reload`).
4. Check the console for `Enabling CopperGolemClerk`, or run `/plugins` in game.

On first start the plugin creates two files in `plugins/CopperGolemClerk/`: `config.yml`
(the settings) and `groups.yml` (the item groups: 58 that cover nearly every survival item).
The defaults work as they are. After editing either file, run `/cgc reload` to apply it
without a restart.

The plugin sends anonymous usage statistics to bStats. To turn them off, set
`enabled: false` in `plugins/bStats/config.yml` and restart. See
[Usage statistics (bStats)](#usage-statistics-bstats) for what is sent.

### Quick start

1. Place a copper chest and fill it with mixed items.
2. Place a few chests nearby (within 32 blocks sideways, 8 up or down). Put one
   item in each to say what goes there, or label it with a sign like `[logs]` or
   an item frame.
3. Build a copper golem (a carved pumpkin on top of a copper block) next to the
   copper chest.
4. Stay nearby. Golems only work in loaded chunks, and Paper slows them down
   when no player is close.

The golem now puts birch logs in your oak log chest, a diamond pickaxe in your
tools chest, and so on.

### Updating

Replace the old jar with the new one and restart. Your `config.yml` is kept and brought up
to date at startup:

- Settings that are new in that version are added, each with its explaining comment, in the
  same place as in a fresh config.
- The comment above every other setting is replaced with the new version's explanation.
- Your values are never changed.
- A note at the end of a setting's line (`carry-amount: 32  # our farm`) stays. A comment on
  its own line above a setting is replaced.
- Settings that are no longer used are removed, and the console says why.
- The old file is saved as `config-before-<version>.yml` before anything is changed.
- The console lists what was added and which explanations changed.

Your item groups are in `groups.yml`, and an update never changes them. The first start of
3.3.0 or later moves the groups and aliases out of an older `config.yml` into it, line for
line. See [GROUPS.md](GROUPS.md#what-upgrading-does-to-your-groups).

If the plugin can't write `config.yml` (a permissions problem), the console says so and new
settings use their defaults. A `config.yml` with a YAML error is left alone.

When a default changes, your old value stays. `/cgc settings` lists settings still at an old
default, so you can change them if you want the new one.

### Uninstalling

Delete the jar. Delete the `plugins/CopperGolemClerk/` folder too if you don't want to keep
the config.

### Upgrading from SmartCopperGolems

This plugin was called SmartCopperGolems until version 2.0. To upgrade:

1. Delete `SmartCopperGolems-*.jar` from `plugins/`.
2. Add `CopperGolemClerk-<version>.jar`.
3. Restart.

On first start, your `config.yml` is copied from `plugins/SmartCopperGolems/` to
`plugins/CopperGolemClerk/`. After that you can delete the old folder.

The command is now `/cgc` (or `/coppergolemclerk`). The permission is now
`coppergolemclerk.admin`. If you granted `smartcoppergolems.admin` to anyone, grant the new
one instead.

## How it works

A copper golem takes items out of a copper chest and looks for a chest to put them in.
On its own it only uses a chest that already holds that exact item, or an empty one.

With this plugin it also uses a chest whose items share a **group** with what it
carries, or a chest labelled for it. It picks the best of those in range.

Groups are defined in `groups.yml` (next to `config.yml`), and you can edit them. An entry can be:

| Entry           | Meaning                                    |
|-----------------|--------------------------------------------|
| `DIAMOND`       | one item                                   |
| `*_ORE`         | name pattern: `*` matches any run of characters (or none) in the item's ID |
| `#minecraft:logs` | vanilla or datapack item tag (`#logs` also works) |
| `@edible`, `@fuel`, `@record` | item properties              |

The same forms work on signs. See [`*` patterns, `#` tags and `@` properties](#-patterns--tags-and--properties).

### The default groups

A fresh `groups.yml` has 58 groups. They cover nearly every item you can get in survival on
Paper 26.3 and 26.4, and every name fits on one sign line. Items that only exist in Paper 26.4
are skipped without warnings on a 26.3 server. An item can be in more than one group.

**[GROUPS.md](GROUPS.md)** lists every built-in group: its sign label, its entries and every
item in it. It also covers what changed in the built-in groups in each release, and what an
upgrade does to your groups. In short, an upgrade never changes your `groups:` or
`group-aliases:`. Before 3.3.0 they were in `config.yml`; the first start of 3.3.0 moves them
to `groups.yml` line for line
([details](GROUPS.md#groups-have-their-own-file-330)). Groups renamed in a newer version still work on signs under either name.
[`/cgc groups`](#cgc-groups) shows how your groups differ from this version's.

### Other names for groups

Give a group more names with `group-aliases` in `groups.yml`. A sign with an alias works
the same as one with the group's own name:

```yaml
group-aliases:
  mechanisms: redstone        # [mechanisms] means the redstone group
  contraptions: redstone      # a group can have several aliases
  cooking: [food, seeds]      # one alias can mean several groups
```

- Aliases work everywhere a group name does: sign labels, `[Only ...]` filters,
  `/cgc find` and `/cgc check`.
- Spaces, dashes and plurals work as for group names: `[mechanism]` is `mechanisms`.
- A group's own name always wins. An alias that is already a group's name is ignored.
- These aliases are ignored, and the console says why:
  - one whose groups are all missing from `groups:` (in a list, only the missing ones are skipped)
  - one with `#`, `@` or `*` in it
  - one that would read as `[Overflow]` or `[No Golems]`
- `/cgc check` on an item in your hand lists its groups with their aliases:
  `REPEATER: redstone (also mechanisms, contraptions)`.
- When a group's name is too wide for a sign line, `/cgc label` and the other label
  suggestions use an alias that fits.

There are no aliases by default: a fresh `groups.yml` has an empty `group-aliases: {}`. Run
`/cgc reload` after editing it.

### Smarter use of empty chests

Vanilla golems walk to the nearest chest they haven't tried. They drop their item into the
first empty chest they reach, often before finding the chest where it belongs. After trying
10 chests they pause and start over from the nearest, so far-away chests seldom get used.

With `prefer-matching-chests` (on by default), a golem carrying an item first looks over
every chest in its range. That is `search-distance` blocks sideways (32 by default) and 8 up
or down, in loaded chunks.

- If a chest matches the item and has room, the golem walks straight to it. A match is a
  sign or frame label, the same item, or the same group.
- Empty chests are used only when no matching chest has room.
- If the golem hasn't delivered by the time the walk should have taken (30 seconds or
  more), for example because the chest is walled off, it works through the fallback steps in
  "Items with no home" below.

### Item frame labels

Hang an item frame (or glow item frame) with an item in it on any side of a chest. Golems
then put **only that exact item** in that chest. A label overrides groups and the
empty-chest rule. Several frames on one chest allow each framed item. Empty frames are
ignored. Turn this off with `item-frame-labels: false`.

### Sign labels and overflow chests

Put a wall sign on any side of a chest, a standing sign on top, or a hanging sign just
above. Write rules in square brackets. A line can hold one rule or several (`[ice][snow]`).
A rule too long for one line can carry on to the next
([see below](#labels-too-long-for-one-line)). The chest takes anything any rule matches:

| Line        | Accepts                         |
|-------------|---------------------------------|
| `[logs]`    | the `logs` group from `groups.yml` |
| `[oak log]` | that one item                    |
| `[*_ORE]`   | items matching the pattern       |
| `[#planks]` | items in that tag                |
| `[Mending]` | enchanted books whose first enchantment is Mending ([details](#enchanted-books-by-enchantment)) |
| `[Books: Mending, Silk]` | enchanted books with any of those as their first enchantment |
| `[Overflow]`| anything with no other home      |
| `[No Golems]`| nothing: golems leave it alone  |
| `[Only Logs]`| on a copper chest: golems take only logs out |
| `[Fuel]` or `[Fuels]` | golems take furnace fuel from it ([furnace feeding](#golems-run-your-furnaces)) |
| `[Furnace Supply]` | golems take items to cook from it ([furnace feeding](#golems-run-your-furnaces)) |

How a label is read:

- Case doesn't matter, and spaces count as underscores.
- A group name wins over an item with the same name. For one exact item that shares a
  group's name, use a framed item instead.
- Group names work singular or plural: `[Rail]` is `rails`, `[ore]` is `ores`,
  `[light source]` is `light-sources`.
- A group's other names from `group-aliases` work too
  ([see Other names for groups](#other-names-for-groups)).
- If a word matches no group and no item, it matches items with that word in their name.
  `[carpet]` is every carpet.
- An item that comes in all 16 dye colours also covers them. `[Shulker Box]`, `[Candle]`
  and `[Bundle]` take the plain item and every colour. `[Red Candle]` takes only red.
  (`[Terracotta]` is a group: plain, dyed and glazed terracotta.)

#### Enchanted books by enchantment

All enchanted books are one item to Minecraft, so `[books]`, `[Enchanted Book]` or a framed
enchanted book takes every one. To give each enchantment its own chest, name the enchantment
on the sign: `[Mending]`, `[Efficiency]`, `[Fire Protection]`. A golem takes each book to the
chest for its enchantment. One sign can name several (`[Mending]` and `[Unbreaking]` on two
lines).

**One enchantment.**

- Write the English name, in any case, with spaces, underscores or dashes. `books`, `book`,
  `bks` or `bk` may follow it: `[Efficiency bks]` is the same as `[Efficiency]`.
- Four names are too wide for one sign line, so they have short forms: `[Bane]` (Bane of
  Arthropods), `[Binding]` and `[Vanishing]` (the curses) and `[Projectile]` (Projectile
  Protection). The full names work too, carried on to the next line. `[Curse]` takes both
  curses.
- A group or item with the same name comes first. A single label is read as an enchantment
  only when it names no group or item, so `[Soul]` still means the items with "soul" in their name
  (soul sand, soul soil, soul torch...).

**Lists.** Start with `Books:` (or `Book:`, `Bks:`, `Bk:`; any case, the colon is needed) and
separate the entries with commas: `[Books: Mending, Aqua, Silk, Bane]`. A list is read before
groups, items and patterns.

- A list can carry on over the sign's lines. End each line after a comma
  (`[Books: Mending, Aqua,` / `Silk, Bane]`); the lines are joined with a space. No `/` goes
  on the sign.
- An entry is a full name, a short form, or the first word of a name: `Aqua` is Aqua
  Affinity, `Silk` is Silk Touch. `Fire` means both Fire Aspect and Fire Protection, and
  `Curse` both curses; write the full name for just one. First words work only in a list: on
  its own, `[Soul]` still means items with "soul" in their name, and `[Fire]` those with "fire".
- An entry can also take names by how they start, or a range of them. They follow the A to Z
  order of the names, with the curses under C:

  | In a list | Takes |
  |---|---|
  | `F*` | every name starting with F (Feather Falling to Frost Walker) |
  | `Fi*` | Fire Aspect and Fire Protection |
  | `C-H` or `C*-H*` | every name from C through H: Channeling to Frost Walker |
  | `So*-U` | Soul Speed, Sweeping Edge, Swift Sneak, Thorns, Unbreaking |
  | `Ri*-Sw*` | Riptide through Swift Sneak |

  The ends of a range can be any length, the stars are optional, and both ends are included,
  so a wall of `[Bk: A-E]`, `[Bk: F-L]`, `[Bk: M-R]`, `[Bk: S-Z]` makes an alphabetical
  library. They mix with names: `[Bk: A*, B*, C-H*, Mending]`. A dash inside a real name is
  still the name (`Silk-Touch`). A range backwards (`U-So`) or one that matches nothing
  (`G-H`, `X*`) is skipped like a typo. A `*` or a range means this only in a list: on its
  own, `[F*]` is an item pattern (furnace, fence...).
- An entry that is not an enchantment is skipped and the rest still count.
  `/cgc check` on the chest names the entries it skipped.

<details>
<summary>Every enchantment by first letter (43 in Minecraft 26.3)</summary>

The A to Z order golems use for book labels and when they tidy a chest. The curses are under C
and Sweeping Edge under S.

| Letter | # | Enchantments |
|---|---|---|
| A | 1 | Aqua Affinity |
| B | 3 | Bane of Arthropods, Blast Protection, Breach |
| C | 3 | Channeling, Curse of Binding, Curse of Vanishing |
| D | 2 | Density, Depth Strider |
| E | 1 | Efficiency |
| F | 6 | Feather Falling, Fire Aspect, Fire Protection, Flame, Fortune, Frost Walker |
| I | 2 | Impaling, Infinity |
| K | 1 | Knockback |
| L | 5 | Looting, Loyalty, Luck of the Sea, Lunge, Lure |
| M | 2 | Mending, Multishot |
| P | 5 | Piercing, Power, Projectile Protection, Protection, Punch |
| Q | 1 | Quick Charge |
| R | 2 | Respiration, Riptide |
| S | 6 | Sharpness, Silk Touch, Smite, Soul Speed, Sweeping Edge, Swift Sneak |
| T | 1 | Thorns |
| U | 1 | Unbreaking |
| W | 1 | Wind Burst |

No enchantment starts with G, H, J, N, O, V, X, Y or Z. Two first words are shared: Fire
(Fire Aspect, Fire Protection) and Curse (both curses); in a list each means both.

</details>

**Which chest a book goes to.**

- A book goes by its first enchantment A to Z, the order golems keep books in when they
  [tidy a chest](#golems-tidy-the-chests-they-use). A Protection and Unbreaking book goes to
  a chest covering Protection, never to `[Unbreaking]`. If none covers Protection, it falls to
  `[books]`, `[Enchanted Book]` or a framed enchanted book, then to an `[Overflow]` or empty
  chest as usual.
- An enchantment label beats every item label: `[books]`, `[Enchanted Book]` and a framed
  enchanted book (any enchanted book in a frame takes every enchanted book). Between
  enchantment labels, the one covering fewer enchantments wins, the way `[stews]` beats
  `[food]`: a Protection book goes to `[Bk: Protection]` before `[Bk: P*]` (5 enchantments),
  and `[Bk: P*]` before `[Bk: A-Z]`. Labels covering the same number: the nearest chest. So
  `[Bk: A-Z]` or `[Enchanted Book]` makes a safe catch-all that keeps books with no chest of
  their own out of `[Overflow]`.
- `[Only ...]` on a copper chest can't name an enchantment: `/cgc check` reports it as an
  unknown label.
- A book no chest takes is put back in its copper chest with a "no home" mark, as any other
  item is. The mark is per first enchantment, so a homeless Smite book doesn't keep golems
  from taking the other books in that chest.
- `/cgc find mending` finds books and gear with Mending, whichever enchantment comes first on
  the book ([details](#cgc-find)).

Labels only steer new deliveries. To sort books already in your chests, put the signs up,
then put the books in a copper chest a few stacks at a time. Golems carry each one to its
chest, and tidying puts it in order.

#### Labels too long for one line

A sign line holds about 15 letters, fewer with wide letters like `m` and `w`. The game
measures the width, not the number of letters.

A label that doesn't fit can carry on to the next line. Leave the `[` open at the end of one
line and close it with `]` on a later one. The lines are joined with a space, or with
nothing after a `-` or `_`:

| Sign lines | Read as |
|---|---|
| `[Only light` / `sources]` | `[Only light sources]` |
| `[Only ingots` / `and gems]` | `[Only ingots and gems]` |
| `[*_SMITHING_` / `TEMPLATE]` | `[*_SMITHING_TEMPLATE]` |
| `[ores] [Only` / `redstone]` | `[ores]` and `[Only redstone]` |

Each side of a sign is read on its own, so a label can't carry on to the back. A label that
is never closed is ignored, and `/cgc check` on the chest says so. `/cgc label` and
`/cgc overflow` mark a suggested label that is too wide for one line.

#### `*` patterns, `#` tags and `@` properties

A label that starts with `#` or `@`, or has a `*` in it, is never read as a group name or a
word search. It means exactly what it says.

**`*` matches any run of characters, or none, in the item's ID.** The ID is the name in `/give`,
like `red_sand`. Spaces count as underscores and case doesn't matter. The whole ID has to fit:

| Sign | Matches | Examples |
|---|---|---|
| `[*sand]` | IDs that **end** in `sand` | sand, red sand, soul sand, suspicious sand (not sandstone) |
| `[sand*]` | IDs that **start** with `sand` | sand, sandstone, sandstone slab, stairs and wall |
| `[*sand*]` | IDs that **contain** `sand` | all of the above plus red, cut and chiseled sandstone |
| `[*_ore]` | every ore block | coal ore, deepslate iron ore, nether gold ore... |
| `[raw_*]` | IDs that start with `raw_` | raw iron, gold and copper, and their blocks |
| `[*]` | **every item** | see below |

`[*]` on its own matches everything.

- On a furnace, it means "anything this furnace can cook".
- On a chest, it takes any item. Because it's a label, golems pick it before chests that
  only match by what's in them, and before `[Overflow]` and empty chests. A label that
  covers fewer items, like `[logs]`, still wins.
- For a catch-all that's used only when nothing else fits, use `[Overflow]` instead.

**`#` means a Minecraft item tag.** `[#minecraft:logs]` or just `[#logs]` (`minecraft:` is
assumed) takes every item in that tag, including tags added by datapacks (`[#mypack:gems]`).
The [Minecraft Wiki](https://minecraft.wiki/w/Item_tag_(Java_Edition)) lists the vanilla
tags. An unknown tag, or `[#]` with no name, matches nothing.

**`@` means a property.** `[@edible]` is anything you can eat, `[@fuel]` is anything that
burns in a furnace, and `[@record]` is music discs.

A pattern, tag or property counts as specific as the number of items it matches. `[*_ore]`
(18 items) beats `[@fuel]` (every log, plank and wooden item, and more). If a line matches
no item at all, golems ignore it, and `/cgc check` on the chest says it "matches no group or
item, so it's ignored". The same three forms work in the `groups:` lists in `groups.yml`
and after `[Only ...]`.

#### `[No Golems]` and `[Only ...]`

A `[No Golems]` sign (any case, `[no golem]` works too) keeps golems away from a chest
completely. They never put anything into it, and on a copper chest they never take anything
out. Other labels on the same chest are ignored. Use it for a copper chest you want as plain
storage.

An `[Only ...]` sign on a copper chest is a filter. Golems take only those items out of it
and leave the rest. After `Only` comes any label from the table above, so `[Only Logs]`,
`[Only Oak Log]`, `[Only *_ORE]` and `[Only #planks]` all work. Several `[Only ...]` lines
add up. It suits a shared input chest where you keep a few things you don't want sorted.
`/cgc check` on the copper chest shows the filter and how many items it's leaving behind. On
a chest that isn't a copper chest it does nothing.

#### Which chest wins

When several chests would take an item, golems use the most specific one. Labels (frames and
signs) come before contents. The order is:

1. For an enchanted book, a sign label naming its first enchantment, the one covering the
   fewest enchantments first ([details](#enchanted-books-by-enchantment)).
2. A framed item, or a sign label for just that item (`[oak log]`).
3. The sign label covering the fewest items.
4. A chest already holding that exact item.
5. A group match by contents.

So a stew goes to `[stews]` before `[food]`, a `[logs]` chest wins over an unlabelled chest
that happens to hold birch logs, and a Mending book goes to `[Mending]` before `[books]` or a
framed enchanted book. Frame and sign labels on one chest combine.

To see this at work, hold an item and run `/cgc check` on a chest, or run `/cgc label`. If the
chest matches but golems would take the item to a more specific chest nearby, the command
names that chest, says where it is and gives the label to add.

For example, `[*copper*]` covers 100 or more items and `[ingots and gems]` 19. Copper
ingots go to the `[ingots and gems]` chest. To keep them in the `[*copper*]` chest, add
`[copper ingot]` to its sign. "Nearby" means within `search-distance` sideways and 8 blocks
up or down. Locked, blocked, full and unlabelled hopper-fed chests don't count.

Where a golem puts an item, in order:

1. A matching chest with room (label, same item or group).
2. An `[Overflow]` chest.
3. An empty chest.

`overflow-before-empty: false` swaps the last two. Overflow chests never count as a match
for what's already in them.

#### Chests golems never use

Golems never use a chest that vanilla golems can't:

- one with a solid block or a sitting cat on top
- a locked one
- a waterlogged one (vanilla golems walk up to it and wait there for good)

They also skip chests that drain through hoppers into a copper chest, so items don't go
round in circles, and chests that feed a furnace through hoppers (see "Hand-built smelters"
in [Golems run your furnaces](#golems-run-your-furnaces)). `/cgc check` on a chest tells you
if any of these applies.

**Chests a hopper fills** (a hopper above facing down, or beside facing in; a dropper or crafter pushing into the chest counts too), such as a farm's
collection chest, are used only through a label (`hopper-fed-chests: labels-only`, the default).
What's in such a chest came from the hopper, not from you, so it doesn't make the chest a home for
that item or its group, and it isn't an empty-chest fallback. A `[Bone*]` chest a composter's
hopper fills still gets bones, and `[Overflow]` chests work as before. A hopper under the chest
doesn't count. Set `hopper-fed-chests: any` to treat these chests like any other.

### Items with no home

If a golem can't deliver its item, it works through four steps:

1. Steer to the most specific matching chest, overflow chest or empty chest.
2. Try any matching chest (the most specific one may be unreachable).
3. Try only overflow or empty chests.
4. Wander like a vanilla golem for 30 seconds.

Each of the first three lasts as long as walking to the farthest chest it tries takes. That
is 30 seconds or more, and longer with a bigger `search-distance`. A step with nothing new
to try is skipped. An item with no home in range goes straight to the vanilla step.

After that, with `return-unsortable-items` (on by default), the item is put back into the
copper chest it came from. Golems can't walk to copper chests while carrying, so the plugin
moves it directly. The item is marked "no home" there for `homeless-retry-minutes` (default 5).
Golems take other items first and skip a copper chest that has only "no home" items left.
For an enchanted book the mark is for its first enchantment, so one homeless book doesn't
park the other books.

To give the item a home, add a sign or item frame label. Golems within `search-distance` of
it try again right away. `/cgc reload` clears every mark.

Steps count only time the golem is likely active: walking, or a player within the server's
entity activation range. So golems that Paper pauses far from players don't run out of time. The same goes for
fetching from `[Overflow]` and furnace jobs: those go only to golems that are awake, so a paused
golem starts in its next waking spell, and a paused walk is dropped after about 5 extra minutes.
A golem waiting its turn next to a chest that takes its item isn't sent back, unless it is
still waiting a minute after the last step, which means it can't use that chest.

### Re-sorting the overflow chest

With `fetch-from-overflow` (on by default), a golem with nothing to do walks to an
`[Overflow]` chest. "Nothing to do" means an empty hand and nothing to take from any copper
chest in range that it can open and walk to (one that is walled off, locked, covered or
waterlogged doesn't count; golems remember the answer for up to a minute). It takes up to `carry-amount` (default 16) of an item that now has a home, then
sorts it. So when you add a chest for something that was piling up in overflow, golems move
it over on their own.

- Up to `fetchers-per-overflow-chest` golems (default 4, 0 = no limit) fetch from one
  overflow chest at a time, each a different item. See [How many fetchers](#how-many-fetchers).
- Items with no home are left in overflow.
- Empty buckets are fetched one at a time while a lava cauldron is full, to be refilled. See
  [Golems run your furnaces](#golems-run-your-furnaces).
- Items in an overflow chest golems can't open (locked, blocked or waterlogged) are left too.
- If an item loses its home while the golem is on its way (that chest fills up or is
  removed), the golem stops without taking it.
- Golems never walk to an empty copper chest.

**Lids and reaching in.** When a golem takes from or puts into a chest, barrel or shulker
box, its lid opens for a moment, as with vanilla golems. This also happens when it fetches from `[Overflow]`, uses a
`[Fuel]` or `[Furnace Supply]` container, puts an item back in its copper chest, or takes
more from it for `carry-amount`.

The golem also turns to the chest and reaches in, with vanilla's animation, including when
the plugin moves the items itself: chests above vanilla's reach or past its range,
`[Overflow]` fetches, returns and furnaces. It stands still for the 2 seconds the lid is
open, as vanilla golems stand at a chest. A chest with another chest on top can't visibly
open, for vanilla golems too, so in a tall stack the golem reaching in is what shows which
stack it used.

**Overflow chests that a hopper fills.** A hopper above the chest facing down, or beside it
facing in, fills it a few items at a time. The output chest of a smelter is an example. Golems
don't walk over for every ingot. They fetch an item from such a chest once 8 of it have built
up (`overflow-fetch-min`), or once it has waited 2 minutes (`overflow-fetch-wait-seconds`), so
the last few still get sorted. Overflow chests that no hopper feeds are emptied right away.
`/cgc overflow` mentions when a hopper fills the chest.

#### How many fetchers

`fetchers-per-overflow-chest` (default 4) limits how many golems fetch from one overflow
chest at the same time. 0 means no limit.

- **Each fetcher takes a different item.** A chest holding 2 kinds of items never draws more
  than 2 golems, whatever the setting.
- **More fetchers never take a golem off other work.** Fetching is the last thing an idle
  golem does, after furnace jobs and copper chests. A higher limit only puts golems to work
  that would otherwise stand around. For example, with a limit of 2, three golems and one
  overflow chest full of 4 kinds, one golem stays idle.
- **Too many crowd the chest.** Each golem walks to the open spot beside the chest nearest to
  it, so golems coming from the same side queue for the same spot. A chest set into a wall has
  1 open spot in front (2 for a double chest). More than about 2 golems per open spot mostly
  wait their turn and get in the way of players using the chest. A pickup only takes a
  moment, so a short queue is still faster than golems standing idle.

Upgrading keeps your value, so a server still on the old default of 2 stays at 2 until you
change it. A negative value is reported in the console and 4 is used.

4 suits a double chest open at the front. Use 2 for a single chest in a wall, and more for a
chest open on several sides. 0 can put a dozen golems at one chest on a big farm.

### Bigger loads

Vanilla golems carry 16 items per trip. `carry-amount` (1 to 64, default 16) changes that.
Right after a golem takes items out of a copper chest, it takes more of the same item from
the chest it opened, or puts the extra back if the setting is under 16. If it can't tell which chest it opened (more than
one copper chest within 2 blocks), it keeps the 16 vanilla gave it.

- An item that stacks to less (16 ender pearls, one tool) is carried that many at most.
- Items held back by `[Only ...]` or returned as homeless aren't added.
- At 64, a big sorting job needs a quarter of the trips.

### Golems run your furnaces

Put a label on a furnace, smoker or blast furnace, the same way as on a chest (a sign or an
item frame). The label says what to cook there, such as `[raw iron]`, `[sand]` or `[ores]`.
Golems then keep it going: they bring items to cook and fuel, and take out what's done.
Furnaces without a label are never touched.

**Where items to cook come from.** Only from containers with a `[Furnace Supply]` sign. Put
the raw iron, sand or logs you want cooked there. A copper chest with a `[Furnace Supply]`
sign works too. What golems carry out of any other copper chest is sorted as usual and never
goes into a furnace.

- Idle golems fetch from the supply and split each load between up to 2 labelled furnaces
  that take it, at least 8 items each (`furnace-split-min`). When more furnaces are running
  low, the emptiest get it first.
- A load never goes to more than 2 furnaces. The furnaces of a load in transit are left to
  that golem, because a big load spread over many furnaces kept other golems waiting.
- A furnace is topped up once it's running low (`furnace-refill-below`, 16 items). Golems
  take only as much as the furnaces have room for.
- A golem never brings a load to a furnace another golem is already bringing one to.
- A golem whose furnace filled up before it got there waits for room (`furnace-wait-seconds`,
  20). Then it puts anything left back in the supply chest. Nothing taken from a supply is
  ever sorted elsewhere.
- Label a supply chest `[Furnace Supply] [raw iron]` to have golems also sort raw iron into it.

**What goes in.** Only items the label covers *and* that kind of furnace can cook. `[raw
iron]` on a blast furnace takes raw iron. `[food]` on a smoker takes only the raw food a
smoker can cook. Group labels can cover more than you expect (`[ores]` also covers ore blocks
you mined with Silk Touch). `/cgc check` on the furnace lists exactly which items golems will
put in, and points out label entries that add nothing.

If the input slot holds something that kind of furnace can't cook (cooked chicken a hopper pushed in, say), it never cooks and blocks the furnace for good. `/cgc check` on the furnace says so in red, even for an unlabelled furnace or with `furnace-feeding` off, and with `debug: true` the console logs it once per furnace and item.

**What comes out.** An idle golem takes out what the furnace has made and sorts it like
anything else. The exception is a furnace with a hopper (or hopper minecart) under it that
collects the output.

- Golems wait until 8 items are ready (`furnace-take-out-at`) so a trip is worth it.
- They go sooner if the furnace has stopped. That means nothing left to cook, no fuel, a
  full output slot, or an output slot holding something else (an item a player left there).
  That last case keeps the furnace from lighting until the item is taken out.
- If no chest in range would take the items, and there's no copper chest to return them to,
  they stay in the furnace rather than in a golem's hands.
- Items taken out of a furnace are never put back into one. So `[stone]` can't turn into an
  endless cobblestone, stone, smooth stone loop.

**What golems do first.** An idle golem keeps furnaces going before it sorts. In order:

1. Furnace upkeep: empty a furnace that has stopped (full output slot), take out empty
   buckets and refill them at a lava cauldron, bring fuel, bring items to cook to furnaces
   running low, and take out finished items (`furnace-take-out-at`).
2. Sort copper chests.
3. Re-sort `[Overflow]` chests.
4. Say hello to iron and snow golems.
5. Sit on a cushion.

A big bank of furnaces can't keep copper chests waiting for ever. After 3 furnace jobs in a
row, a golem sorts once if a copper chest has items (`furnace-jobs-before-sorting`). Then it
goes back to furnace work. 0 puts sorting first, as before 3.1.0.

**Fuel.** Golems only take fuel from containers with a `[Fuel]` sign, so the coal in your
other chests is never burned.

- They use the first fuel in `furnace-fuel` that a `[Fuel]` container in range holds
  (`[charcoal, coal, lava_bucket]` by default).
- They fetch fuel only when the fuel in the furnace won't cook what's waiting. They then
  bring enough for that plus 16 more items (`furnace-fuel-ahead`), so the next load doesn't
  need its own fuel trip. For example, 8 raw iron waiting get 3 charcoal.
- Only one golem at a time brings fuel to a furnace. Fuel a golem couldn't put in goes back
  to a `[Fuel]` container.
- A furnace still burning a fuel lower on the list isn't topped up with it. It switches once
  that runs out.
- A fuel someone else put in (not in `furnace-fuel`) is left alone.
- A `[Fuel]` chest with no other label never receives sorted items. Label it
  `[Fuel] [charcoal]` to have golems fill it with the charcoal your furnaces make.

**Lava.** A lava bucket lasts 100 items, and a lit furnace burns its fuel out even with
nothing left to cook. So golems use lava only when both of these are true:

- The furnace has a backlog of 100 or more items (`furnace-lava-min-items`). The backlog is
  what's waiting in it, what other golems are bringing, and its share of the matching items
  in `[Furnace Supply]` containers in range.
- A `[Fuel]` container also has another fuel.

For a smaller backlog, golems bring just enough charcoal or coal instead. `/cgc check` on
the furnace shows its backlog.

Lava buckets leave an empty bucket in the furnace. Golems take it out and refill it at a
lava cauldron in range (never from lava in the world), then put it back in a `[Fuel]`
container.

A cauldron that dripping lava keeps refilling is worth waiting for. That means pointed
dripstone hanging over it, within 11 blocks, with a lava source on top of the block the
dripstone hangs from. Until it's full, golems put the empty buckets in a `[Fuel]` container.
An idle golem takes one to the cauldron as soon as it fills and brings the lava bucket back.
With no such cauldron in range and none full, the empty bucket is sorted like anything else.

Empty buckets that turn up elsewhere get the same treatment, as long as a lava cauldron is in
range and a `[Fuel]` container has room for the lava bucket:

- Idle golems fetch empty buckets out of `[Overflow]` one at a time while a cauldron is full,
  fill each one and put the lava bucket in `[Fuel]`. They do this even when no chest would take
  an empty bucket.
- Buckets a golem picks up from a copper chest go the same way: one bucket straight to a full
  cauldron, more than one into `[Fuel]` to wait.
- Empty buckets never go into a `[Fuel]` container that feeds a furnace through a hopper, since
  the hopper would push them into the furnace. If that's the only `[Fuel]` container, buckets in
  `[Overflow]` wait there until a cauldron is full, and buckets from a copper chest are sorted
  like anything else.
- Without a lava cauldron in range, or with no room in `[Fuel]`, buckets are sorted like anything
  else.

So a hopper-fed furnace works too. Put a `[Fuel]` sign on the chest that feeds its fuel hopper,
and the empty buckets its bottom hopper drops into `[Overflow]` come back full.

**Hand-built smelters.** A chest sitting on a hopper that leads into a furnace (directly, through more hoppers,
through droppers, or through up to 2 containers between hoppers) is never used for sorting. A longer line counts as storage, and hopper minecarts are not followed. Golems don't fill your smelter's input or
fuel chest with random items. Golems don't feed hoppers, so label the furnaces themselves if
you want golems to run them.

**Claims.** Golems only use furnaces and `[Fuel]` and `[Furnace Supply]` containers in the
claim their copper chest is in. They also use those in a claim where that claim's owner has
container trust. `furnace-trusted-claims: false` turns that off.

`[No Golems]` and locked furnaces and chests are left alone. Turn it all off with
`furnace-feeding: false`. Furnaces, `[Fuel]` and `[Furnace Supply]` signs and smelter chests
are then treated as if the feature didn't exist.

### Golems give way to each other

Golems in a crowded room or a narrow aisle can end up nose to nose, pushing against each
other. With `golems-give-way` (on by default), a golem that is stuck because another golem is
in its way steps one block aside and waits for the other to pass. Stuck means trying to walk
but barely moving for a second.

- A golem with empty hands gives way to one carrying an item.
- If both carry something, or both are empty, the same golem of the pair always gives way,
  so they never both dodge.
- A golem busy at a chest never steps aside. Golems that are just passing each other are
  left alone.
- A golem never steps aside into or onto fire, lava, water, a bubble column, a cobweb, powder
  snow, a berry bush, a wither rose, pointed dripstone, a cactus, a campfire, a magma block, a
  trapdoor or a cauldron holding lava, water or powder snow. It backs up to a safe spot instead.

### Golems keep off trapdoors

Vanilla golems treat an open trapdoor as floor. A trapdoor over a hole (a ladder shaft, a
drop into a farm) catches them: they walk onto it and fall in. With `avoid-trapdoors` (on by
default), golems plan their paths around trapdoors, open or closed, and never stand on one.
A golem whose only way to a chest is across a trapdoor won't reach it, and its item goes
elsewhere as usual.

### Golems stay out of portals

A golem that wanders into a Nether portal ends up in the Nether, far from its copper chest
and unable to get back. With `avoid-portals` (on by default), golems never go through a
Nether portal, End portal or End gateway. One that steps into a portal just stays in its own
world. A golem on a lead or riding a boat or minecart goes through as usual, so you can
still take golems to another dimension.

### Golems keep out of cauldrons

A golem that ends up in a lava cauldron burns to death. Vanilla golems plan their paths
around lava cauldrons, but nothing stops one that slips at the edge of its path or is
pushed. Water and powder snow cauldrons count as floor to vanilla, so a golem walks across
one set into the floor and drops in. With `avoid-cauldrons` (on by default), golems never
step into or onto a cauldron holding lava, water or powder snow. Golems don't walk onto a filled
cauldron's rim on their own. A step toward one is undone, and the golem is walked around the
cauldron to where it was going, if there's a way within 24 blocks. A golem turned back at a
cauldron again and again is set down beside it.
One falling into a cauldron from above is set down beside it. A golem that touches a lava
cauldron anyway (thrown in, say) isn't hurt or set alight. Golems filling buckets at a lava
cauldron stand beside it, as before. A golem whose only way to a chest is across a filled
cauldron won't reach it, and its item goes elsewhere as usual. A golem on a lead or riding
something is left alone.

An idle golem turned back from a cauldron keeps away from it for 30 seconds: vanilla's
wandering doesn't send it within about 2 blocks of that cauldron, nor to a spot it was just
found to have no way to. Without that, a cauldron in a nook (a dripstone lava farm with the
cauldrons sunk into the floor, say) drew an idle golem back again and again, and it hovered
at the mouth, turned back every few seconds. A golem carrying something, or sent somewhere
by the plugin (fetching from `[Overflow]`, a furnace job, greeting, walking home), goes
where it needs to as before, and so does a golem on its way to a container (its copper chest
beside the cauldron, say). To keep golems out of such a nook altogether, put a fence gate
across it: mobs can't open one, and you can.

### Bigger storage areas

Vanilla golems look for chests up to 32 blocks away in each direction sideways, and 8 up or
down. `search-distance` raises the sideways distance, up to 128 blocks. It can't go below
vanilla's 32. Golems then find chests, copper chests, `[Overflow]` chests, furnaces and lava
cauldrons further away.

Vanilla golems never see chests past 32 blocks. For those, the golem walks there and the
plugin moves the items, as it does for chests above vanilla's reach.

When the plugin walks a golem somewhere (a furnace, a supply, a far or high chest, an
overflow chest), it gives up once the golem has gone 10 seconds without getting a block
closer. A stuck golem moves on quickly, and a slow one (Slowness, soul sand, a crowd) gets
there. For a far or high chest, a given-up walk is tried again (3 walks in all, 5 seconds
apart), and the golem's time for matching chests is held meanwhile. With `debug` on, the
give-up line says where the golem stopped, whether another golem was on its spot, and which
try it was. No walk lasts longer than twice the time for the whole `search-distance`: 81 seconds
at 32, 132 at 64, 235 at 128. Time frozen in a chunk the server isn't ticking doesn't count.

A bigger area costs more. Each search covers about 2.5 times as many chunks at 64 as at 32,
and about 7.4 times at 128. Golems also spend longer walking than sorting. Chests in unloaded
chunks are never found, so a distance beyond your server's view distance (10 chunks, or 160
blocks, by default) gains nothing unless players keep that ground loaded.

**Impact on tick rate.** Larger searches take more server time on every tick. This was
measured on a test server with 20 golems working among 1,817 chests. The server alone used
1.30 ms per tick.

| `search-distance` | Server ms per tick | Added per working golem |
|---|---|---|
| 32 (vanilla) | 2.40 | about 0.055 ms |
| 64 | 3.15 | about 0.09 ms |
| 96 | 4.38 | about 0.15 ms |
| 128 | 6.45 | about 0.26 ms |

The server has 50 ms per tick (20 TPS) for everything, so the cost grows with the number of
golems working at once. 100 busy golems would use about 5.5 ms at 32, but about 26 ms (half
the tick) at 128. Raise the setting only as far as your storage needs. Watch `/mspt` (or
`/tps`) after changing it. If the server falls behind, lower it or reduce the number of
golems (see [Golem limits](#golem-limits)).

### Taller stacks of chests

Vanilla golems only open chests up to 2 rows above the floor they stand on: the chest at
their feet and the one on top of it. Two settings raise that, up to 6 rows:

- `deliver-reach` (default 2): how high golems put items into chests (labelled, matching,
  `[Overflow]` and empty chests).
- `take-reach` (default 2): how high golems take from copper chests, and from `[Overflow]`
  chests when fetching.

For a chest above row 2, the golem walks to the floor in front of the stack and the plugin
opens the chest and moves the items, as the golem would.

- The golem needs floor to stand on beside the stack. Standing on top of other chests doesn't
  count.
- Only floor a golem can walk to counts. The top of the ground behind a wall of chests built
  into a hillside doesn't make the top row count as low.
- A chest within vanilla's reach is still preferred over an equally good one higher up.
- The golem's time for matching chests (after which it uses `[Overflow]`) is held while it
  walks to a high chest, and between tries. A walk given up (no closer in 10 seconds) is tried
  again, 3 walks in all, 5 seconds apart. Then the chest is skipped for a minute and the time
  runs on as usual, so a chest no golem can reach still ends in `[Overflow]`.
- Another golem standing on the delivery spot doesn't count as a stall. The golem heads for
  another free spot at the chest, or waits up to 30 seconds.

`/cgc check` on a high chest says how many rows up it is and whether golems reach it. It also
says when a chest is level with a spot golems can't walk to (asking a golem nearby), and how
high it is from the floor they do use.

### Barrels and shulker boxes

Vanilla golems only put items into chests and trapped chests. List more containers in
`destination-containers` and golems use those as well:

```yaml
destination-containers: [chest, trapped_chest, barrel, shulker_box]
```

`shulker_box` covers every colour. Barrels and shulker boxes work like chests: sign and frame
labels, matching by contents, `[Overflow]` and `[No Golems]` all apply.

Vanilla golems can't open them, so the golem walks up to one and the plugin puts the item in
(as for chests above vanilla's reach). A shulker box needs open space in front of its lid,
and never takes a shulker box. Leave `chest` out of the list to keep golems away from plain
chests.

An empty barrel or shulker box counts as an empty chest. With `allow-empty-chests` on, items
with no other home can end up in one. Put a `[No Golems]` sign on barrels you use for
something else.

### Switching a golem back to vanilla

Right-click a copper golem with bamboo (`golem-toggle-item`) to switch that golem to plain
vanilla behavior. Right-click again to switch it back. The mode is saved on the golem.

A vanilla golem gets none of the plugin's features: no smart sorting or labels, no overflow,
returns, fetching, furnace work, trapdoor, portal and cauldron avoidance, taller reach,
giving way, greetings, sitting on cushions, lost-golem rescue or tidying.

While you hold bamboo, golems using this plugin show a small green light on their antenna.
Vanilla golems don't. Nobody else sees the lights.

While you hold bamboo, every copper golem within 48 blocks also shows you a small label
saying what it's doing, for example:
`carrying 12 birch log`, `fetching granite`, `no chest for 3 kelp`, `taking 5 kelp back`,
`giving way`, `saying hello`, `sitting on a cushion`, `lost, walking home`, `vanilla mode`,
`over the golem limit: vanilla` or `idle`. Once its copper starts to weather, a second line
says how far along it is (`oxidized: may turn into a statue` in red). Nobody else sees the
labels. Turn them off with `status-labels: false`.

Anyone with `coppergolemclerk.toggle` (everyone, by default) can switch golems. Where
GriefPrevention is installed, only players allowed to build where the golem stands can.
Set `golem-toggle-item: none` to turn switching off, and `mode-markers: false` to hide the
lights.

The plugin only ever changes copper golems. Iron and snow golems are never affected.

### Golems say hello

A copper golem with nothing to do walks over to an iron or snow golem within 16 blocks and
says hello. Nothing to do means empty hands, nothing to fetch and nothing to sort in range.
A golem at a chest finishes there first (until the lid closes), so it never leaves a lid open.
They face each other, it waves, and hearts float up. Then it goes back to work. It doesn't
greet again for `greet-cooldown-minutes` (default 5).

Greetings are a nicety: they never get in the way of the golem's work. It only visits a golem
within 16 blocks of its home (if that is within `search-distance`). Without one, it uses its
nearest copper chest or furnace, or where it stands if it has neither. It turns back if it
gets more than 20 blocks from there. It never follows.

The other golem must also be within 2 blocks up or down, and the copper golem must be able to
walk close enough to say hello (from outside a fence pen is fine). It doesn't set off for a
golem on another floor or behind a wall. It never goes anywhere it couldn't walk back to work
from: it won't take a path that drops down a ledge it can't climb back up, and it stops as
soon as it has no way back to its copper chest or furnace.

It gives up when:

- it can't get within reach in 20 seconds
- it gets no closer for 8 seconds
- the other golem can no longer be reached, or is more than 2 blocks up or down
- it would have no way back to its work
- the other golem dies or disappears

Work turning up ends the visit at once. That means items in a copper chest, a fetch or
furnace job, or an item in hand.

A visit that ends without a hello goes back to the copper chest or furnace for up to 15
seconds, and stops if work turns up. With `debug: true`, each such visit is logged with the
reason ("stopped going to say hello: ..."). Turn greetings off with
`greet-other-golems: false`.

### Golems sit on cushions

A copper golem that has had nothing to do for 20 seconds walks to a free cushion and sits on
it. Nothing to do means the same as for greetings, and greetings come first: a golem on its
way to a cushion goes to say hello instead, and a seated golem gets up to say hello.

It picks the nearest cushion within 8 blocks sideways and 2 up or down that nobody is sitting
on and no other golem is heading for. The cushion must be within 16 blocks of its work (its
home, or its nearest copper chest or furnace), and the golem must be able to walk onto it and
back: it won't drop down a ledge to get there. It gives up after 15 seconds, or 6 seconds
without getting closer, and doesn't look again for a minute.

A seated golem gets up for work: at once for a furnace job or a fetch, and within 2 seconds
of items turning up in a copper chest it would take (it looks again every 2 seconds, since
looking means reading every container in range). Vanilla's AI does nothing while a golem sits, so the plugin gets it
up. Golems have no sitting pose, so a seated golem stands on the cushion, a little higher.

Golems the plugin sat down get up when the plugin stops, when `sit-on-cushions` is turned off,
and when the golem is switched to vanilla. A golem a player put on a cushion (with `/ride`) is
left there then, but still gets up for work while the plugin manages it. `/cgc golems` and
the status labels show `sitting on a cushion`. With `debug: true`, sitting down, getting up
and giving up are logged with the reason. Turn it off with `sit-on-cushions: false`.

### Lost golems find their way home

A golem's home is the last place it got work from. That is the copper chest it took items
from, the `[Overflow]` chest it fetched from, the `[Furnace Supply]` or `[Fuel]` container
it took from, or the furnace it took finished items (or an empty lava bucket) out of. Chests
it only delivers into never become home. If the home stops being a work place (it's broken,
or its sign is removed), the golem forgets it.

A golem counts as lost when no work place is in its range and its home is more than 40
blocks away sideways, or more than 8 blocks up or down (after falling down a shaft, or
wandering up a staircase, say). Golems only see chests up to 8 blocks above or below them.
A golem that is more than 8 up or down counts as lost after 10 seconds. One that is carrying
something, and is no more than 12 up or down, gets 2 minutes, so that a delivery to a higher
chest isn't cut short. A lost golem walks back home, and keeps walking until it is within 4
blocks of its home's height, so it doesn't wander straight back up (unless it's carrying
something, or it gets no closer). Work places are:

- copper chests
- furnaces, smokers and blast furnaces
- `[Overflow]`, `[Fuel]` and `[Furnace Supply]` containers

Its owner gets an alert saying where it is if either of these happens:

- It gets no closer for 20 seconds.
- It's been stuck for 2 minutes where it can't walk to a copper chest (in a pit, walled in).

"Full-chest alerts" below explains who the owner is. An alert looks like this:

> [Golem Clerk] A copper golem is lost at -757, -55, 102, 118 blocks from its copper chest at -760, 63, 98, and can't find a way back.

The message names the home: "its copper chest", "its furnace", "its `[Overflow]` chest" and
so on. A golem with a name tag is called by its name. The golem tries again every 5 minutes.

A golem with no home takes the nearest work place in its range as its home. If none is in
range, it walks to the nearest one within 64 blocks (12 up or down). If there is none, it's
left alone and behaves like vanilla until there is.

A golem moved somewhere with its own copper chest (on a lead, say) adopts that chest as its
new home. Golems on a lead are left alone. `/cgc golems` shows which golems are lost. Turn
this off with `rescue-lost-golems: false`.

Teleporting stuck golems home is possible but off by default. It needs both of these:

- `lost-golem-teleport-home: true`
- The `coppergolemclerk.teleport` permission for the owner of the claim the golem's home is in.
  Nobody has it until you grant it, for example with LuckPerms.

Golems whose home isn't in a claim are never teleported.

### Full-chest alerts

The plugin sends an alert when a golem can't put an item in any chest that takes it, so
the item has to go to `[Overflow]`. While one chest for the item (by label, group or contents)
has room, there is no alert. One alert names all the full chests for the item. It also
alerts when an `[Overflow]` chest is nearly full (`overflow-alert-percent`, default 90% of
its slots).

> [Golem Clerk] The [logs] chests at 120, 64, -40, 124, 64, -40 and 128, 64, -40 are all full: golems can't put birch log in them.

With more than 3 full chests it reads "A, B, C and 2 more". Chests with different labels
are called "The labelled chests".

Who hears it:

- **In a GriefPrevention claim:** the claim's owner, and nobody else. An owner who's
  offline is told when they next join.
- **Outside every claim** (or on a server without GriefPrevention): there's no owner to
  tell, so it goes to the players online with `coppergolemclerk.alerts` (ops by default),
  typically the server's staff.

Every alert is also logged. The same chests aren't mentioned again for `alert-cooldown-minutes`
(default 30). Turn alerts off with `full-chest-alerts: false`.

A golem that takes an item out of a copper chest and puts it in a chest no label chose (one
that matched by contents or group, or an empty one) more than `far-delivery-alerts` blocks away
(default 24) gets the same kind of alert, so a stray chest of sugar cane that quietly collects
pumpkins is noticed. Distance is measured as `search-distance` is: the larger of the two
horizontal distances. It covers items golems pick up from the copper chest themselves and items
the plugin hands out from it, never items from a furnace or an `[Overflow]` chest.

> [Golem Clerk] Golems took pumpkin 56 blocks from the copper chest at -760, 65, 107 to an unlabelled chest at -704, 63, 116. Label a chest nearer for it (or put [No Golems] on that one).

The same people are told, and the same chest and item aren't reported again within
`alert-cooldown-minutes`. Labelled chests and `[No Golems]` chests are never reported. `far-delivery-alerts: 0` turns these off.

### Golems tidy the chests they use

With `tidy-chests` (on by default), a golem tidies a chest while it has the lid open to put
something in, and again as the item drops in. The new item then sits with its kind:

- Partial stacks of the same item are merged. Two stacks of 20 and 10 oak logs become one
  stack of 30. Items that differ, such as a renamed or enchanted copy, stay separate.
- Like items are moved next to each other: by group, in the order the groups are listed in
  `groups.yml`, then by item. Stacks fill the chest from the first slot.
- Enchanted books are put in order of their enchantment, A to Z by its English name, then by
  level, lowest first: Aqua Affinity, Bane of Arthropods, Curse of Binding, Mending,
  Protection I, Protection IV, Unbreaking III. The curses sort under C, and Sweeping Edge
  under S. A book with several enchantments goes by the first of them A to Z, then its
  level, then the next enchantment; a book whose enchantments are the start of another's
  comes first. Other enchanted items, such as tools, keep their order.

Copper chests are left alone. So is a chest a player has open, which is tidied after they
close it.

On Paper 26.4, a jukebox plays the music discs in a single chest on top of it, slot by slot.
Golems don't tidy that chest, so your playlist keeps its order. A double chest can't be a
playlist, so it's tidied as usual.

### Golem limits

Two settings cap how many copper golems in one GriefPrevention claim use this plugin. Both
are 0 (off) by default.

- `max-golems-per-claim`: how many golems every claim may have. Each claim has its own
  limit, even when one player owns several. Admin claims too. A subdivision counts with its
  claim.
- `claim-blocks-per-extra-golem`: bigger claims get more. A claim gets one more golem for
  every this many claim blocks of its area, on top of `max-golems-per-claim`.

For example, with `max-golems-per-claim: 5` and `claim-blocks-per-extra-golem: 2500`:

| Claim | Claim blocks | Golems that use the plugin |
|---|---|---|
| 9 × 9 | 81 | 5 |
| 50 × 50 | 2,500 | 6 |
| 100 × 100 | 10,000 | 9 |
| 300 × 300 | 90,000 | 41 |

With `max-golems-per-claim: 0`, a claim smaller than `claim-blocks-per-extra-golem` gets no
golems with the plugin at all.

How the limit is applied:

- Golems are recounted every few seconds.
- The oldest keep the plugin. The newest ones over the limit sort like vanilla, and the
  claim's owner is told. For an admin claim, players with `coppergolemclerk.alerts` are told.
- Golems a player switched to vanilla don't count.
- Only golems in loaded chunks are counted. In a claim bigger than players keep loaded,
  which golems use the plugin can change as parts of it load.
- Golems on unclaimed land aren't limited. Neither is any golem on a server without
  GriefPrevention.
- `max-golems-outside-claims`, which shared one limit among all the unclaimed land in a
  world, was removed in 3.1.0.

**Tick cost.** A working copper golem costs about 0.1 ms per tick, whether it uses this
plugin or sorts like vanilla. The cost is the golem's own AI and pathfinding. The plugin adds
nothing measurable on top. This was measured on Paper 26.3 with 0 to 200 golems all sorting
at once:

| Golems | With the plugin | Vanilla |
|---|---|---|
| 20 | 3.9 ms | 3.5 ms |
| 50 | 5.3 ms | 6.4 ms |
| 100 | 12.2 ms | 10.5 ms |
| 150 | 17.0 ms | 17.9 ms |
| 200 | 21.4 ms | 19.4 ms |

With no golems the server used 1.7 ms, and it starts to lag at 50 ms per tick. Your numbers
depend on your hardware.

Golems over the limit keep sorting like vanilla. At the default `search-distance`, the limits
therefore don't lower tick time. They cap how many golems get this plugin's sorting. With
`search-distance` raised, golems over the limit search only vanilla's 32 blocks, which saves
the extra cost of the longer searches (see [Bigger storage areas](#bigger-storage-areas)). To
limit the tick cost of the golems themselves, limit the number of golems.

Every setting is listed in [Settings reference](#settings-reference) below.

## Update notices

Once a week, and a minute after the server starts, the plugin asks GitHub for its list of
releases. If there's a newer version built for your server's Minecraft version, it's written
to the server log. Players with `coppergolemclerk.admin` are told when they join (once per
release), with a link to the release page. A release that needs a newer Minecraft version is
mentioned in the log only. When a version is released for two Minecraft versions (a backport), you
are offered the build for the newest Minecraft version your server runs.

Nothing is downloaded or installed, and the update check sends nothing besides the request
for the release list. `/cgc version` checks right away. Turn it off with `update-check: false`.
(The plugin also sends anonymous usage statistics, which are separate: see
[Usage statistics (bStats)](#usage-statistics-bstats).)

## Usage statistics (bStats)

From 3.3.0 the plugin sends anonymous usage statistics to
[bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857). The numbers are public on
that page.

**What is sent:**

- bStats' standard data: server software and Minecraft version, Java version, the plugin
  version, the number of players online, the core count and OS, and a rough location (the
  country, which bStats works out from the IP address; it doesn't store IPs).
- A `golems` chart: how many different copper golems the plugin saw in the last 24 hours, only
  as a range (0, 1-5, 6-10, 11-25, 26-50, 51-100, 101-200 or over 200). Golems switched to
  vanilla and golems in `disabled-worlds` aren't counted.
- A `features` chart: which of these are on: `furnace-feeding`, reach above vanilla
  (`deliver-reach` or `take-reach` above 2), `greet-other-golems`, `sit-on-cushions` and
  `avoid-cauldrons`.

**What is not sent:** player names, UUIDs, coordinates, chest contents or any config text.

The data is collected every 30 minutes. Every 5 minutes the plugin looks at the loaded golems
it looks after, which takes a moment on the main thread. bStats sends the data from its own
background thread, so there's no measurable tick cost.

The sightings are kept in `plugins/CopperGolemClerk/golem-sightings.yml`: each golem's ID and
when it was last seen, for 24 hours. A restart doesn't reset the count. The file never leaves the
server. With bStats turned off (`enabled: false` in `plugins/bStats/config.yml`), no sightings are
kept and the file isn't written.

**To opt out,** set `enabled: false` in `plugins/bStats/config.yml` and restart. That one file
covers every plugin on the server that uses bStats. There's no setting for it in this plugin's
`config.yml`.

## Commands

`/cgc` is short for `/coppergolemclerk`.

Players can use `help`, `find`, `check`, `route`, `label`, `overflow`, `storage`, `stats` and `getmanual`. They can
use `golems` too if `golems-command-for-players` is on. See [Permissions](#permissions).

- With GriefPrevention, players only ever see their own claims or containers they could open.
  Without it, `/cgc stats` shows everyone the server's numbers.
- A locked container counts as one they could open when it is in a claim they own, or once they
  have opened it with its key since the server started (opening it as a spectator doesn't count).

Everything else, and the forms with a position or `all`, is for admins
(`coppergolemclerk.admin`, op by default).

- `/cgc help`: list the commands. `/cgc help <command>` explains one.
- `/cgc reload`: reload `config.yml` and `groups.yml`. A mistake in either file changes nothing.
- `/cgc version`: the installed version, and whether a newer release is out (checks now).
- `/cgc settings`: the settings that differ from this version's defaults. See [`/cgc settings`](#cgc-settings).
- `/cgc config <setting> <value>`: change one setting in `config.yml` and apply it. See [`/cgc config`](#cgc-config).
- `/cgc groups`: your item groups compared with the built-in ones. See [`/cgc groups`](#cgc-groups).

### `/cgc check`

Looking at a chest, it shows:

- What each label on it means (`[Horse]` = items with "horse" in their name, 9 items: ...).
- Labels that match nothing.
- What the chest takes, and whether it takes the item in your hand.
- If golems would take that item to a more specific chest in range, it names that chest and
  says how far away it is. It also says what to add to this chest's sign to keep the item
  here. If the other chest is labelled for exactly that item, it says to take the item off
  that label.
- Anything stopping golems from using it: a block on top, a lock, a hopper feeding a copper
  chest, or a full chest.
- Sign-label advice, as `/cgc label` gives (below), including items golems would take to
  more specific chests.

The label advice depends on the chest:

- Unlabelled chest: labels for what's in it, most specific first, and which items wouldn't fit.
- Labelled chest: anything inside that its label doesn't cover, and a label that would.
- Empty chest: labels for the item in your hand.
- `[Fuel]` and `[Furnace Supply]` chests and copper chests get no label advice.
- An `[Overflow]` chest points to `/cgc overflow`.

Players can only check containers they could open.

Not looking at a chest, it shows which groups the item in your hand belongs to. A second line
names the chest golems sorting where you stand would take it to, and why (a label, say), with
a hint to look at a copper chest and run `/cgc route` for the full picture. If no chest in
range takes it, it says golems would take it back to where they found it (or keep holding it,
with `return-unsortable-items` off). Chests in claims you can't see into show as hidden.

### `/cgc route`

Look at a chest (within 6 blocks) and run `/cgc route` with an item in your hand, or name one:
`/cgc route pumpkin` (tab completion lists items). It shows where golems standing at that
container would take the item, and why. It runs the choice a golem makes, so it answers "why did
golems carry this to a chest so far away?". It shows:

- The chest or chests they take it to, how far away each is (sideways) and why: a label, the
  same item, a group, an empty chest or an `[Overflow]` chest. A matching chest comes first,
  then `[Overflow]` or empty chests in the order `overflow-before-empty` sets
  (`allow-empty-chests` and `prefer-matching-chests` apply).
- With several chests tied, the nearest 5, nearest first. Vanilla picks the nearest one it
  hasn't tried.
- Up to 3 matching chests that lose to a more specific one, up to 3 chests above vanilla's
  reach that are used only when nothing nearer qualifies, and up to 3 chests in range skipped
  for having no room. Up to 3 unlabelled hopper-fed chests that would otherwise take the item
  are listed as skipped too (`hopper-fed-chests`).
- With no chest at all: that the item has no home within `search-distance`, and to label a
  chest for it (`return-unsortable-items` says what golems do meanwhile).
- A hint to label a chest nearer when the chosen chest has no label and is over 16 blocks away.

Players can only route from containers they could open. From the console, give a position and
an item: `/cgc route <x> <y> <z> [world] <item>`.

### `/cgc label`

Looking at a chest, it says what to write on its sign, from what's in it:

- One kind of item: its own label, then its groups.
- Several kinds: the most specific group they all share.
- No shared group: the group most of them fit, and which items don't.

On a labelled chest it says whether everything in it matches. It only suggests. You place the
sign. Players only get suggestions for containers they could open.

It also lists items in the chest that golems would take to a more specific chest nearby
("Golems will take these to more specific chests instead:"). Each line gives the chest, where
it is and the label that keeps the item here. It shows 5 lines, then "... and N more".
For an unlabelled chest it checks against the label it suggests.

### `/cgc overflow`

Shows what's in the `[Overflow]` chests within golem range of you (`search-distance` blocks
sideways, 8 up or down), split into:

- items with no chest (with a sign label to use for each group)
- items whose chest golems can't use (with what to fix)
- items whose chest is full
- items golems will move on their own

Players see only the `[Overflow]` chests they could open.

### `/cgc storage`

Shows how full the storage around you is. Containers within golem range (`search-distance`
blocks sideways, 8 up or down) are grouped by label, or by what they hold if unlabelled,
fullest first. Full and nearly full (90%) ones are flagged. After that come the `[Overflow]`
chests, how many empty chests are left for new kinds of items, and how many items are waiting
in copper chests. Players only see containers they could open.

### `/cgc golems`

Lists the 10 copper golems nearest you. For each it shows its position (admins can click it
to teleport there), distance and direction, what it carries, its copper and its mode.

- **Players** (only with `golems-command-for-players: true`) see just their own golems: in
  claims they own, or whose copper chest is in one. Without GriefPrevention, that means the
  golems within 48 blocks of them.
- `/cgc golems <radius>` lists only the golems within that many blocks of you, counted along
  each axis as `/cgc find` does. The header says "within N blocks". `find-max-radius`
  doesn't apply.
- `/cgc golems all` lists the golems in every world, the first 100 if there are more.
- Golems in unloaded chunks are listed where they were last seen. The plugin keeps every
  golem's last spot in `golems.yml` and forgets golems not seen for 30 days.

### `/cgc stats`

Shows how many items golems have put into chests in your claims today, in the last 7 days and
all time. Numbers are kept in `stats.yml`.

- Ops, players with `coppergolemclerk.allclaims` and the console see the whole server's numbers
  instead: today, the last 7 days and all time, the 5 most-sorted items, and the 5 claim owners
  with the most sorted in the last 7 days. Players among them who own claims see their own
  numbers as well.
- Without GriefPrevention there are no claims, so everyone sees the server's numbers and the
  most-sorted items.
- With `join-summary` (on by default), players are told when they join what golems sorted
  in their claims while they were away and how many of their chests filled up. Players
  with `coppergolemclerk.alerts` who have nothing sorted in claims of their own get the server's
  numbers instead, if golems have sorted anything outside every claim (without GriefPrevention,
  that's everything).

### `/cgc getmanual`

Puts a written book, the Copper Golem Manual, in your inventory. It explains how to set up sorting:
getting started, how far golems go, which chest they pick, sign labels, item frames, furnaces,
chests they skip and the commands. Its contents page is clickable. It is like GriefPrevention's
`/claimbook`.

- The book is written from the server's current settings and the commands you may use, so it
  doesn't explain features the server has turned off. A book you already have doesn't change when
  settings change: run the command again.
- If you carry the manual already, the command brings that copy up to date instead of giving you a
  second one. With a full inventory you are told to make room, and you get nothing.
- Admins and the console can give it to an online player with `/cgc getmanual <player>`.

### `/cgc settings`

For admins and the console. Compares `config.yml` with this version's defaults and lists only
what differs, so you can spot settings worth a second look:

- **Still at an old default.** Upgrading keeps your values, so when a default changes, your
  server keeps the old one. For example, `fetchers-per-overflow-chest: 2 (the default until
  3.3.0; now 4)`. Change it to use the new default.
- **Not a setting.** A misspelt name does nothing. It's listed with the nearest real setting
  (`carry-amont: 32 (did you mean carry-amount?)`).
- **No longer used**, and **missing from the file** (the default is used).
- **Problems the console reported** when `config.yml` was last loaded, such as a value out of
  range.
- **The settings you changed**, each with its default.

`/cgc settings all` lists every setting. `/cgc settings <setting>` shows one, with its
explanation from `config.yml`. Item groups and `group-aliases` aren't included: see
[`/cgc groups`](#cgc-groups).

### `/cgc config`

For admins and the console. `/cgc config <setting> <value>` changes one setting in `config.yml`
and applies it at once, like `/cgc reload`. Only that setting's line changes: other lines and
comments stay, a comment at the end of the line stays, and a setting missing from the file is
added at the end with its explanation. Each change is logged in the console with who made it,
the new value and the old one.

- **Values.** `true` or `false` (`on`/`off` and `yes`/`no` work too) for on/off settings, whole
  numbers for numbers, and lists as `coal, charcoal` or `[coal, charcoal]` (`none` for an empty
  list). `default` puts the shipped default back. Only letters, digits and `_ : # * . - /` can
  be set this way; anything else needs editing `config.yml`.
- **Refused values.** If the reload warns about the setting (for example `carry-amount 99`,
  which must be 1 to 64), the change is put back and you're told why and what the setting still
  is, so `config.yml` never keeps a value the plugin isn't using. The exception is
  `disabled-worlds`, which keeps a world that doesn't exist yet and shows the warning.
- **A mistake in the file.** A `config.yml` with a YAML mistake is left alone. Fix it, then run
  `/cgc reload`.
- **Groups.** Item groups and `group-aliases` can't be changed this way. They're in
  `groups.yml`: see [`/cgc groups`](#cgc-groups).

`/cgc config <setting>` with no value shows the setting like `/cgc settings <setting>`. Tab
completion offers the setting names, then `true`/`false`, the current value and `default`.

### `/cgc groups`

For admins and the console. Upgrading never changes the `groups:` in `groups.yml`, so a server
keeps the groups it started with, even when the built-in ones change (they did in 3.1.0 and
3.2.0; see [GROUPS.md](GROUPS.md)). `/cgc groups` compares yours with this version's and
lists, problems first:

- **Problems the console reported** when the groups were loaded: entries that match no item
  (`Group 'ores': unknown item DIAMND`, or a pattern like `*ZZZ*`), `group-aliases` that point
  to no group, and group names signs can't use.
- **Items in more than one of your groups**, other than the built-in overlaps, and which group
  golems prefer for them: the one with the fewest items. `ores + ingots-and-gems: 1 item
  (diamond); ingots-and-gems is preferred`.
- **Built-in groups you don't have**, with an older name you have instead
  (`templates (19 items; your groups.yml has smithing-templates instead)`) and how many of
  their items are in none of your groups.
- **Built-in groups with other items** (`ores: 1 added, 1 left out`), and **your own groups**.

`/cgc groups <group>` shows one group: its entries in `groups.yml`, its sign label and
aliases, its items, how they differ from the built-in group, and the items it shares with
other groups. `/cgc groups item <item>` shows which groups an item is in, which one golems
prefer, and its built-in groups when they differ.

### `/cgc find`

`/cgc find <item>` shows which containers near you hold an item, nearest first, with how many
in each. It lists the nearest 10, then says how many more there are. Items inside shulker boxes
count too. The nearest `find-highlight-count` (5) glow
for you for `find-highlight-seconds` (10). Players can search once every 2 seconds.

**What you can search for.** Anything a sign label takes: an item (`birch log`), a group
(`logs`), a pattern (`*_log`), a tag (`#minecraft:logs`) or an enchantment (`looting`).

- A word that names one item finds just that item. `torch` is the torch, not copper or soul
  torches. Under the results, an "Also nearby" line lists other items near you with the word
  in their name, and suggests `*torch*` to find them all.
- An enchantment finds the enchanted books and the gear (swords, tools, armour) that have it,
  shulker boxes included. `/cgc find looting` also finds a book whose first enchantment is
  something else, though signs go by the first one. Each line names what was found with its
  level, books first, up to 4 kinds: `2 in chest at 10, 64, 5 (...): book (Looting III),
  diamond sword (Looting I)`. A group or item with the same name comes first.
- For one level, add it to the name: `/cgc find looting_3` or `/cgc find looting iii`. A separate
  number is still the distance, so `/cgc find looting 3` looks within 3 blocks, and the reply
  says how to ask for the level.
- `/cgc find mending books` leaves out gear. Names work as on signs: short forms such as
  `bane`, and lists such as `books: mending, aqua`. Tab completion offers enchantment names,
  and levels after `looting_`.
- A number that ends an item's name is part of it (`music disc 13`, `disc fragment 5`).
  `/cgc find music disc 13` is the disc, and `/cgc find music disc 13 50` is that disc within
  50 blocks.

**How far it looks.** `find-radius` blocks (32) around you, sideways and up or down.
`/cgc find <item> <radius>` (`/cgc find birch log 50`) looks that far instead, up to
`find-max-radius` (64) for players. Ops and the console aren't limited.

It only searches loaded chunks, and says how many in range weren't loaded. So a "No birch
log" far from any player isn't certain.

**Where it looks.**

- **By default it only looks in GriefPrevention claims you own**, locked containers there
  included. Elsewhere a locked container is only shown once you've opened it with its key
  (since the server started). Nothing hints at anything else.
- `find-outside-own-claims: true` also lets players find things in unclaimed containers and
  in claims where they have container trust. Other players' claims stay hidden either way.
- Without GriefPrevention there are no claims, so players find nothing unless that setting
  is on.
- Ops see everything (`coppergolemclerk.allclaims`).
- Turn the command off with `find-enabled: false`.

### From the console

Give a position:

- `/cgc check <x> <y> <z> [world]`
- `/cgc route <x> <y> <z> [world] <item>`
- `/cgc overflow <x> <y> <z> [world]`
- `/cgc golems <x> <y> <z> [world] [radius]` lists the 10 golems nearest that spot, within
  the radius if one is given. Without a position, the console lists the golems in every world
  (the first 100).
- `/cgc find <item> <x> <y> <z> [world] [radius]`

Give the manual to an online player:

- `/cgc getmanual <player>`

## Settings reference

All settings live in `plugins/CopperGolemClerk/config.yml` (the item groups are in
`groups.yml`, next to it: see [How it works](#how-it-works)). After editing it, run
`/cgc reload`. No restart is needed. A setting missing from the file uses its default, so an
older `config.yml` keeps working after an update. A mistake in the file is reported with its
line number, and the old settings are kept.

### Sorting

| Setting | Default | What it does |
|---|---|---|
| `match-mode` | `all` | When a chest counts as a group match by its contents. `all`: every item in the chest must share a group with the carried item, so one stray item stops group matching and chests stay tidy. `any`: one item from the group is enough. |
| `prefer-matching-chests` | `true` | A golem first looks over every chest in range (`search-distance` blocks sideways, 8 up or down) and walks straight to the best one that has room. Without it, it tries the nearest chests one by one and drops its item in the first empty one. |
| `return-unsortable-items` | `true` | After the last step, put the item back into the copper chest it came from (or the nearest one with room), instead of carrying it around for ever. |
| `homeless-retry-minutes` | `5` | Items put back are marked "no home" in that copper chest for this long (1 minute or more). Golems take other items first and skip a chest with only those left (a book is marked by its first enchantment). A new or changed sign or item frame label nearby clears the marks within `search-distance`. `/cgc reload` clears them all. |
| `allow-empty-chests` | `true` | Golems may use an empty chest as a last resort. `false`: only labelled chests, chests already holding the item or its group, and `[Overflow]` chests. |
| `hopper-fed-chests` | `labels-only` | A chest a hopper fills (a hopper above it facing down, or beside it facing in), such as a farm's collection chest. `labels-only`: golems use it only through its labels, because what's inside came from the hopper, not from you. A dropper or crafter pushing into the chest counts too. A `[Bone*]` chest a composter fills with bone meal still gets bones. Add a label to let golems fill it too. `any`: treated like any other chest. |
| `overflow-before-empty` | `true` | When no matching chest has room, try `[Overflow]` chests before empty ones. `false` fills empty chests first. |
| `item-frame-labels` | `true` | An item in a frame on a chest means "only this item goes here". |
| `sign-labels` | `true` | Sign labels (`[logs]`, `[Overflow]`, `[No Golems]`, `[Only ...]`, and enchantment labels such as `[Mending]` and `[Books: Silk, Aqua]`). |
| `tidy-chests` | `true` | Merge partial stacks and keep like items together in the chests golems use, with enchanted books A to Z by enchantment, then by level. Copper chests, chests a player has open and, from Paper 26.4, a chest on a jukebox are left alone. |
| `destination-containers` | `[chest, trapped_chest]` | What golems put items into. Add `barrel` and/or `shulker_box` (every colour). Leave `chest` out to keep golems away from plain chests. Golems always take from copper chests. |
| `groups` | 58 groups | In `groups.yml`, not `config.yml` (since 3.3.0). The item groups (see [How it works](#how-it-works)). Order matters for tidying: like items are ordered by the first group they're in. |
| `group-aliases` | none (`{}`) | In `groups.yml`. Other names for groups on signs: `alias: group`, or `alias: [group, group]` for several. A group's own name wins. See [Other names for groups](#other-names-for-groups). |

### Busier golems

| Setting | Default | What it does |
|---|---|---|
| `fetch-from-overflow` | `true` | A golem with nothing to do takes items that now have a home out of an `[Overflow]` chest and sorts them. |
| `fetchers-per-overflow-chest` | `4` | How many golems may fetch from one overflow chest at a time (each a different item). 0 = no limit. More than about 2 per open spot beside the chest crowds it. See [How many fetchers](#how-many-fetchers). |
| `overflow-fetch-min` | `8` | From an `[Overflow]` chest a hopper fills, golems fetch an item only once this many are there (1 to 64). 1 = a trip for every item. `carry-amount` = only full trips. Chests no hopper feeds are emptied right away. |
| `overflow-fetch-wait-seconds` | `120` | From an `[Overflow]` chest a hopper fills, golems also fetch an item once it has waited this long (0 to 3600), even with fewer than `overflow-fetch-min`, so the last few still get sorted. 0 = no waiting. |
| `carry-amount` | `16` | Items a golem carries per trip, 1 to 64 (vanilla: 16). Items that stack to less (ender pearls 16, tools 1) are carried that many at most. |
| `furnace-feeding` | `true` | Golems feed, empty and fuel furnaces, smokers and blast furnaces that have a label, with items from `[Furnace Supply]` containers. Unlabelled furnaces are never touched. `false` turns off everything furnace-related: furnaces are left alone, `[Fuel]` and `[Furnace Supply]` signs mean nothing, and chests on a smelter's hopper are ordinary chests again. |
| `furnace-fuel` | `[charcoal, coal, lava_bucket]` | Fuels golems may put in, most preferred first. Taken only from containers with a `[Fuel]` sign. Unknown names and items that don't burn are reported and skipped. |
| `furnace-lava-min-items` | `100` | Lava buckets go in only when the furnace's backlog (waiting + on the way + its share of the matching `[Furnace Supply]` items) is at least this many items (0 to 1000), and a `[Fuel]` container also has another fuel. A bucket lasts 100 items and burns out even with nothing to cook. 0 = lava whenever it's its turn in `furnace-fuel`. |
| `furnace-fuel-ahead` | `16` | Fuel golems bring covers what's waiting plus this many more items (0 to 64), so the next load doesn't need a fuel trip of its own. 0 = just enough for what's waiting (a fuel trip after nearly every load). Higher = fewer trips, more fuel sitting in fuel slots. |
| `furnace-refill-below` | `16` | A furnace gets more to cook only once this many items or fewer are left in it (0 to 64). Lower (0 = only when empty) can leave furnaces idle while golems are busy. 64 = top up after every item (many wasted trips). |
| `furnace-split-min` | `8` | A load is split between 2 furnaces (never more) only if each gets at least this many items (1 to 64). The emptiest furnaces go first. Above half of `carry-amount` = whole loads to one furnace. |
| `furnace-take-out-at` | `8` | Golems take finished items out once this many are ready (1 to 64), or sooner when the furnace has stopped. 1 = a trip for every item. Higher = fewer trips, items wait longer. Furnaces with a hopper or hopper minecart under them are never emptied by golems. |
| `furnace-jobs-before-sorting` | `3` | Furnace upkeep (including taking out finished items) comes before sorting. After this many furnace jobs in a row while a copper chest has items (0 to 64), a golem sorts once. 0 = sorting always first (the order before 3.1.0). Higher = busier furnaces, copper chests wait longer. |
| `furnace-wait-seconds` | `20` | How long a golem waits at a furnace that filled up before it arrived (0 to 300), before taking the rest back to the `[Furnace Supply]`. 0 = straight back (can loop). Long waits keep that golem idle. |
| `furnace-trusted-claims` | `true` | Golems also use furnaces and containers in claims where the owner of their copper chest's claim has container trust. |
| `deliver-reach` | `2` | How many chest rows up golems put items in, 2 to 6. Above row 2 the golem walks to the foot of the stack and the plugin moves the items. |
| `take-reach` | `2` | How many rows up golems take from copper chests and fetch from `[Overflow]` chests, 2 to 6. |
| `search-distance` | `32` | How far golems look for chests, copper chests, `[Overflow]` chests, furnaces and lava cauldrons, in blocks each way sideways (a square; up and down stays 8). 32 (vanilla) to 128. Above 32 the plugin walks golems to chests vanilla can't see. Larger values cost tick time: about 0.055 ms per working golem at 32, 0.26 ms at 128 (see Bigger storage areas). |

### Looking after golems

| Setting | Default | What it does |
|---|---|---|
| `golems-give-way` | `true` | A golem stuck nose to nose with another steps aside (backing up in a one-wide corridor). Empty hands give way to full ones. |
| `avoid-trapdoors` | `true` | Golems never walk onto or through trapdoors (vanilla golems fall through open ones). |
| `avoid-portals` | `true` | Golems never go through Nether portals, End portals or End gateways, unless on a lead or riding something. |
| `avoid-cauldrons` | `true` | Golems never step into or onto a cauldron holding lava, water or powder snow (vanilla golems can slip into a lava cauldron and burn) and are walked around one; an idle golem turned back doesn't wander back to it for 30 seconds; touching a lava cauldron doesn't hurt them. Not for golems on a lead or riding something. |
| `rescue-lost-golems` | `true` | A golem walks home when it has no work place in range and its home (the last place it got work from) is more than 40 blocks away sideways, or more than 8 up or down (for 10 seconds, or 2 minutes while carrying something). If it can't get there, or is stuck where it can't reach a copper chest, its owner gets an alert. A golem with no home goes to the nearest work place within 64 blocks. |
| `lost-golem-teleport-home` | `false` | Off by default. When on, a stuck golem is teleported back to its home, but only if the owner of the claim that home is in has `coppergolemclerk.teleport` (nobody does unless you grant it; checked through LuckPerms when the owner is offline). Golems whose home isn't in a claim are never teleported. |
| `greet-other-golems` | `true` | An idle copper golem says hello to an iron or snow golem within 16 blocks of its home and 2 blocks up or down, if it can walk up to it (see [Golems say hello](#golems-say-hello)). |
| `greet-cooldown-minutes` | `5` | How long before a golem greets again, in minutes (0.1 or more). |
| `sit-on-cushions` | `true` | A golem with nothing to do for 20 seconds sits on a free cushion within 8 blocks, and gets up for work or to say hello (see [Golems sit on cushions](#golems-sit-on-cushions)). |
| `max-golems-per-claim` | `0` | How many copper golems in one GriefPrevention claim use this plugin, 0 to 100,000 (0: no limit, unless `claim-blocks-per-extra-golem` is set). Golems on unclaimed land aren't limited. Each claim (admin claims too) has its own limit. The oldest keep it, the newest over the limit sort like vanilla, and the claim owner is told. Vanilla golems cost the same tick time (see [Golem limits](#golem-limits)). |
| `claim-blocks-per-extra-golem` | `0` | Each claim gets one more golem than `max-golems-per-claim` for every this many claim blocks of its area, 0 to 10,000,000 (0: off). |
| `log-golem-deaths` | `true` | Log every copper golem death (cause, place, what it held) and every other removal (statue, `/kill`). |

### Players, alerts and tools

| Setting | Default | What it does |
|---|---|---|
| `golem-toggle-item` | `bamboo` | Right-clicking a golem with this item switches it between this plugin and plain vanilla. `none` turns switching off. |
| `mode-markers` | `true` | While a player holds the toggle item, golems using the plugin show them a small green light. |
| `status-labels` | `true` | While a player holds the toggle item, golems within 48 blocks show them what they're doing and how weathered they are. |
| `full-chest-alerts` | `true` | Tell the claim owner (or players with `coppergolemclerk.alerts`) when every chest for an item is full (it has to go to `[Overflow]`) or an `[Overflow]` chest fills up. Offline owners are told when they join. |
| `overflow-alert-percent` | `90` | Warn when an `[Overflow]` chest has this share of its slots in use, 0 to 100 percent. `0`: only when completely full. |
| `alert-cooldown-minutes` | `30` | Don't repeat an alert about the same chest more often than this, in minutes (0.1 or more). |
| `far-delivery-alerts` | `24` | Tell the owner when golems take an item out of a copper chest into a chest no label chose (matched by contents, group or empty) more than this many blocks away (0 or more). Not for items from a furnace or `[Overflow]` chest. `0` turns it off. |
| `join-summary` | `true` | On join, tell players what golems sorted in their claims while they were away and how many of their chests filled up. |
| `find-enabled` | `true` | `/cgc find`. `false` turns the command off for everyone. |
| `find-outside-own-claims` | `false` | `false`: players' `/cgc find` only looks in claims they own. `true`: also unclaimed containers and claims where they have container trust (never other players' claims; a locked container only once the player has opened it with its key). |
| `find-radius` | `32` | How far `/cgc find` looks, 1 to 64 blocks sideways and up or down. |
| `find-max-radius` | `64` | The most a player can ask for with `/cgc find <item> <radius>`, 1 to 128 blocks (`/cgc golems <radius>` isn't limited). Bigger requests are cut down to it. It never counts as less than `find-radius`. Ops (`coppergolemclerk.allclaims`) and the console aren't limited. |
| `find-highlight-count` | `5` | How many of the containers `/cgc find` lists glow for the player, nearest first, 0 to 30 (0: no glow). |
| `find-highlight-seconds` | `10` | How long the containers `/cgc find` lists glow for the player, 0 to 120 (0: no glow). |
| `golems-command-for-players` | `false` | Let players use `/cgc golems` to list their own golems (in claims they own, or whose copper chest is in one). Off: admins only. |

### Server

| Setting | Default | What it does |
|---|---|---|
| `disabled-worlds` | `[]` | Worlds (by folder name) where the plugin does nothing and golems behave as in vanilla, e.g. `[world_nether, world_the_end]`. |
| `update-check` | `true` | Check GitHub weekly for a newer release; log it and tell admins on join. Nothing is downloaded. |
| `debug` | `false` | Write every decision the plugin makes to the console, with the reason: chest choices and accept/refuse, furnace jobs, `[Overflow]` fetches, returns, giving way, greetings, cushions, carry top-ups, reach, portals, mode toggles, tidying, update checks, and chest lids a golem opened that stay open over 20 seconds (or that it was sent away from by a plugin job, with the code that sent it). Changes nothing golems do. Players never see it. It writes several lines per golem per delivery, so turn it off after setting up or investigating. |
| `trace-golems` | `false` | Once a second, log each golem's state, position, held item and whether it's walking (with its exact height and where its path ends), when any of those changed (up to a line a second per walking golem), plus a reminder line every 5 seconds while it carries something. Also logs each walk and teleport the plugin sends a golem on, with the code that sent it. Even chattier than `debug`. Use it to follow exactly what golems do. |

## Permissions

| Permission | Default | Allows |
|---|---|---|
| `coppergolemclerk.find` | everyone | `/cgc find`: containers in your own claims (wider with `find-outside-own-claims`). |
| `coppergolemclerk.check` | everyone | `/cgc check` on containers you could open, or the item in your hand. |
| `coppergolemclerk.route` | everyone | `/cgc route`: where golems at a container you could open would take an item, and why. |
| `coppergolemclerk.label` | everyone | `/cgc label`: a sign label suggestion for a container you could open. |
| `coppergolemclerk.overflow` | everyone | `/cgc overflow`: the `[Overflow]` chests near you that you could open. |
| `coppergolemclerk.storage` | everyone | `/cgc storage`: how full the containers near you that you could open are. |
| `coppergolemclerk.stats` | everyone | `/cgc stats`: what golems sorted in your claims (the server's numbers without GriefPrevention). |
| `coppergolemclerk.golems` | everyone | `/cgc golems`: your own golems. Only works if `golems-command-for-players` is `true` (it's `false` by default). |
| `coppergolemclerk.getmanual` | everyone | `/cgc getmanual`: the Copper Golem Manual, a book that explains how to set up sorting. Giving it to another player needs `coppergolemclerk.admin`. |
| `coppergolemclerk.toggle` | everyone | Switching golems between the plugin and vanilla with the toggle item (with GriefPrevention, only where you may build). |
| `coppergolemclerk.allclaims` | op | `find`, `check`, `route`, `label`, `overflow`, `storage`, `stats` and `golems` see into every claim and locked containers. |
| `coppergolemclerk.alerts` | op | Alerts (full chests, far deliveries, lost golems) usually go to the owner of the claim where they happen. Outside every claim there's no owner, so they go to online players with this permission instead. Without GriefPrevention, every alert does. |
| `coppergolemclerk.teleport` | nobody | Stuck golems whose home is in this player's claim may be teleported home, if `lost-golem-teleport-home` is `true`. |
| `coppergolemclerk.admin` | op | Every `/cgc` command (also `reload`, `config`, `version`, positions and `golems all`), and being told about new releases. |

## Building from source

You need Java 25. The Gradle wrapper downloads Gradle itself.

```bash
git clone https://github.com/mhardin18/copperGolemClerk.git
cd copperGolemClerk
./gradlew build
```

The jar is written to `build/libs/CopperGolemClerk-<version>.jar`. Install it as described in
[Install](#install).

The build also compiles the plugin against the oldest supported Paper build (`minPaperApi` in
`build.gradle.kts`) and fails if the code uses anything newer. Anything that only newer Paper
versions have must be looked up while the server runs, and skipped if it isn't there. See
[Which Paper versions are supported](#which-paper-versions-are-supported).

### Adding a setting

A new setting needs all of these, or `./gradlew build` fails (`ConfigDocsTest`) and says
what's missing:

1. A line in `src/main/resources/config.yml`, with its own comment right above it. The
   comment says what the setting does, its range and default, and what raising or lowering it
   does. Servers that upgrade get the setting added to their `config.yml` from there, comment
   included. A changed comment replaces the old one above that setting in their file.
2. A row in the [settings reference](#settings-reference) in this README, and a mention in
   the section that describes the feature.
3. A line in `CHANGELOG.md` under the version that adds it, naming it in backticks. Also a line in
   `CHANGELOG.public.md`, in plain words, unless only developers or `debug` users would notice it.

Also update `docs/FullDescription.md` (the Hangar and Modrinth page) when the setting changes what
players or server owners see. A setting kept out of `config.yml` on purpose (a test hook) is
listed in `SettingsReport.HIDDEN` with the reason.

`docs/FullDescription.md` always has three things: the link to the full changelog
(`CHANGELOG.md`) near the top, a section for each version with ✨ New, 🔄 Changed and 🐛 Fixed
parts and a link to that version in the full changelog, and the "Using debug" section. Update
it for every release, and check all three before you tag.

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for every change in every version. [CHANGELOG.public.md](CHANGELOG.public.md) has the text to post publicly for one version at a time, such as on Hangar and Modrinth: New, Changed and Fixed for each version from 3.0.0, without debug or developer entries.

Every release also adds its own section to `docs/FullDescription.md`, with New, Changed and
Fixed parts ("Nothing in this release." where empty) taken from `CHANGELOG.public.md`, and a
link to its section in `CHANGELOG.md`.

## Questions, ideas and bugs

- **Questions and ideas:** ask or share in [GitHub Discussions](https://github.com/mhardin18/copperGolemClerk/discussions). You need a free GitHub account to post.
- **Bugs:** open a [GitHub issue](https://github.com/mhardin18/copperGolemClerk/issues).

## License

GPL-3.0. See [LICENSE](LICENSE).

The jar bundles [bStats](https://github.com/Bastian/bStats-Metrics) (MIT licence).
