# ![](https://raw.githubusercontent.com/mhardin18/copperGolemClerk/main/docs/copper-golem.png) Copper Golem Clerk

**Now hiring: storage clerks.** Must be small, shiny and good with chests. Pay is one copper
block and a pumpkin. Your new clerks sort the way you would: birch logs in with the oak logs,
pickaxes with the tools, whatever your signs say where they say it. Every chest they touch is
left tidy. 58 ready-made item groups mean they start work the moment you drop the plugin in.

For server owners, the clerks come with good manners. Commands respect GriefPrevention claims,
claim owners get full-chest alerts, golem limits per claim are optional, and nearly every
feature can be tuned in the config. They never ask for a raise and never complain about the
cobblestone.

## Fixed in 3.4.2

- **Golems no longer get stuck at a cauldron.** A golem beside a filled cauldron set into the
  floor could be pinned at the edge and set down on the same block again and again, and one
  in a row of lava cauldrons under a low ledge could be stuck for good. Both now get free.
- **`/cgc stats` counts each delivery once.** A delivery could be counted twice, and a quick second
  load not at all. Each load is counted once now.
- **Golems that Paper pauses far from players still do their jobs.** An idle golem that was paused
  is no longer sent to fetch from `[Overflow]` or to a furnace, and given up on, over and over.
- **Fuel gets through.** A golem that can't get to the nearest `[Fuel]` container now tries again,
  then uses another one, instead of sending a lava bucket to `[Overflow]`.
- **Copper chests golems can't reach or open** no longer stop golems from fetching from `[Overflow]`.
- **High chests.** With `deliver-reach` above 2, a golem whose walk to a high chest stalled could
  send its item to `[Overflow]` while the right chest had room. It now tries again first.
- **Chest lids** a golem left up, or that the plugin opened when it stopped or reloaded, now close.
- **Full-chest alerts** are sent only when an item has nowhere to go but `[Overflow]`, and one alert
  names all the full chests for it.
- **Droppers and crafters** that push into a chest count as filling it, like a hopper, so
  `hopper-fed-chests` covers them too.
- **Preparing for Paper 26.4**, which isn't officially supported yet. The built-in groups cover its
  new items (see [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)).
  3.4.2 is still for Paper 26.3 only.

More is in the [changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.public.md).

## Fixed in 3.4.1

- **A sign with many stars could stall the server.** A sign like `[*******q]` (several stars in
  a row) held the server for 20+ seconds, and any player who can place a sign could do it.
  Fixed.
- **Other players' chests stay private.** `/cgc route`, `/cgc overflow` and `/cgc check` could
  show where chests in other players' claims, or locked chests, were, and their labels. They no
  longer do. The console and `coppergolemclerk.allclaims` still see everything.
- **Safer data and config.** Data files are saved safely, and a damaged one is kept as
  `.broken-<date-time>`. A list setting written as one value (`furnace-fuel: coal`) now works,
  cooldowns accept decimals, and `config.yml` files with a byte-order mark or not saved as UTF-8
  are handled.
- **Golems no longer get stuck.** A golem is no longer frozen after a chest gesture, and one
  that falls into a filled cauldron no longer hangs in the air.
- **Furnaces and fuel.** Golems stop fetching empty buckets for a lava cauldron they can't
  reach, and fuel for a furnace they can't reach goes back to `[Fuel]`.
- **Reach.** No more delivering to or taking from a high chest through a floor, ceiling or
  wall corner.

More is in the [changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.public.md).

## New in 3.4.0

- **Hopper-fed chests need a label.** A chest that a hopper fills, like a sugar cane farm's
  collection chest, holds only what the farm makes, so it used to look like a home for every
  item in that group. With `hopper-fed-chests: labels-only` (the default) golems use such a
  chest only if it has a label. A `[Bone*]` chest a composter fills still gets bones. Add a
  label to let golems fill one too, or set `any` for the old behaviour.
- **Far delivery alerts.** If golems take an item out of a copper chest and put it in a chest
  no sign chose more than 24 blocks away (`far-delivery-alerts`), the claim owner is told, with
  both places. No more sugar-cane chests quietly collecting pumpkins. Labelled chests and items
  from furnaces or `[Overflow]` chests are never reported; `0` turns it off.
- **`/cgc route [item]` answers "why did golems carry this so far?"** Look at a chest and run
  it with an item in your hand, or name one (`/cgc route pumpkin`). It shows the chests golems
  standing there would take the item to, how far away each is and why, which matching chests
  lost to a more specific one, and which were skipped for having no room or being filled by a
  hopper.
- **`/cgc config <setting> <value>`** changes one setting in `config.yml` from in game and
  applies it at once, without touching the rest of the file.

## New in 3.3.0

- **Golems keep out of cauldrons.** With `avoid-cauldrons` (on by default), a golem never
  steps into or onto a cauldron of lava, water or powder snow. It walks around one instead,
  and one that touches lava anyway isn't hurt. Vanilla golems could slip into a lava cauldron and
  burn.
- **Empty buckets come back full.** Empty buckets golems pick up for sorting, from an
  `[Overflow]` chest or a copper chest, are refilled at a lava cauldron and put in a `[Fuel]`
  chest, like the empty buckets from furnaces. Empty buckets never go into a `[Fuel]` chest that
  feeds a furnace through a hopper, since the hopper would push them into the furnace.
- **Golems look like they use the chest.** When the plugin moves an item for a golem (chests
  past vanilla's reach, fetching from `[Overflow]`, furnace jobs), the golem now turns to the
  chest and reaches in.
- **No more open lids.** A golem waits until the chest lid closes before it goes to say hello.
- **Golems take a seat.** A golem with nothing to do for a while walks to a free cushion nearby
  and sits on it, and gets up the moment there's work, or an iron or snow golem to greet.
  Turn it off with `sit-on-cushions: false`.
- **A chest per enchantment.** Name an enchantment on a sign, like `[Mending]` or
  `[Efficiency bks]`, or several with `[Books: Mending, Aqua, Silk]`, a start like `[Bk: Fi*]`
  or a range like `[Bk: A-E]`, and golems take those enchanted books there. A book goes by its
  first enchantment A to Z. The label covering fewer enchantments wins, and all of them beat
  `[books]` and a framed enchanted book, so `[Bk: A-Z]` is a catch-all. A homeless book no
  longer holds up the other books in a copper chest.
- **Enchanted books in order.** When golems tidy a chest (`tidy-chests`), enchanted books go
  A to Z by enchantment, then by level, lowest first: Protection I, II, III, IV, then
  Unbreaking.
- **More fetchers.** `fetchers-per-overflow-chest` now defaults to 4 (was 2), and 0 means no
  limit. Upgrading keeps your value.
- **`/cgc settings`** lists the settings that differ from this version's defaults, and
  **`/cgc groups`** compares your item groups with the built-in ones (admins and the console).
- **New and moved groups.** A new `resin` group holds all the resin items, a new `fish` group
  gives fish their own `[fish]` chest (they stay in `food` too), and the nether brick item is
  in `nether` now, not `materials`. Your own `groups.yml` is never changed: add them yourself
  (see [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)) and
  `/cgc groups` shows what differs.
- **Greetings stay out of the way.** A golem only says hello to an iron or snow golem it can
  walk up to within 2 blocks up or down, and never goes where it couldn't walk back to work.
- **Groups have their own file.** Item groups and their aliases are in `groups.yml` now, and
  `config.yml` has only the settings. Upgrading moves yours there unchanged.
- **Anonymous usage statistics.** The plugin now sends anonymous statistics to
  [bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857), including a golem count
  as a range. Easy to turn off (see "Usage statistics" under For admins).
- **Lighter on the server.** Cheap checks now come before the ones that read every chest in
  range, and idle golems look for something to fetch one after another instead of all in the
  same tick, so the long tick every 5 seconds is gone.

## New in 3.2.0

- **Other names for groups.** Add `group-aliases` to `config.yml` (`groups.yml` from 3.3.0), for example
  `mechanisms: redstone`, and `[mechanisms]` on a sign means that group. Aliases work in
  `[Only ...]` filters and `/cgc find` too. It's empty by default.
- **Finished items come out first.** Golems take what a furnace made out before they go back
  to sorting, so cooked items don't wait behind a busy copper chest.
  `furnace-jobs-before-sorting` still keeps sorting moving.
- **`/cgc check` and `/cgc label` name the rival.** When golems would take an item to a more
  specific chest, they say which chest and how to keep the item in this one.
- **Search a radius.** `/cgc find diamond 50` and `/cgc golems 50` look within 50 blocks.
  `find-max-radius` (default 64) is the most a player can ask `/cgc find` for.
- **Greetings stay near work.** Idle golems only visit an iron or snow golem close to their
  home, and walk back to their chest or furnace afterwards.
- **Home is the last place a golem got work from.** That can be a furnace, an `[Overflow]`
  chest or a `[Fuel]` or `[Furnace Supply]` chest, not only a copper chest. Lost golems walk
  back to it.
- **Tidier default groups.** `decorations` is split into `signs`, `banners`, `pottery` and
  `beds`, `stone` into `stone`, `deepslate` and `tuff`, and `utility-blocks` is now part of
  `workstations`. Your own `groups:` are left alone. Copy the new ones from the default
  `groups.yml` if you want them.
- **Chest lids open.** A chest, barrel or shulker box opens briefly when a golem takes from
  it or fills it for you.
- **Hopper minecarts respected.** Golems leave a furnace's output alone when a hopper minecart
  under it collects it, as they already did for a hopper.

## New in 3.1.0

- **Bigger claims, more golems.** Set `claim-blocks-per-extra-golem` and each claim gets one more
  golem for every that many claim blocks. It's off (0) by default.
- **Unclaimed land isn't limited any more.** `max-golems-outside-claims` is retired. Upgrading
  removes it from your `config.yml` and the console tells you. You don't need to do anything.
- **Furnaces come first.** An idle golem tends furnaces before it sorts. Set
  `furnace-jobs-before-sorting` to 0 if you want sorting first, as before.
- **Longer sign labels.** Leave the `[` open and close the `]` on a later line.
- **Search farther.** `search-distance` (default 32, up to 128) sets how far golems look for chests
  and furnaces.
- **Shorter group names.** `templates`, `materials`, `foliage`, `concrete` and `terracotta` replace
  some long ones. Old and new names both work on signs, and your `groups:` are left alone.
- **Smarter `/cgc check`.** It now suggests sign labels for the chest you're looking at.
- **Quicker walks.** Golems give up on a stuck walk sooner. An item with no home goes back in
  its copper chest after about 30 seconds. `matching-chest-timeout-seconds` is retired and
  removed from your `config.yml` on upgrade.

## 🔥 New in 3.0.0: The Furnaces Are Alive

Your clerks have been promoted to the kitchen. Put a sign like `[raw iron]` on a furnace, smoker
or blast furnace, and golems keep it cooking. They bring items to cook from your
`[Furnace Supply]` chest and fuel from your `[Fuel]` chest. Then they carry the ingots, glass
and steak off to wherever they belong. No hopper towers, no waiting around for the
last stack of sand, and nobody burns the coal you were saving. (They don't eat the steak.
We checked.)

- **Fed on time:** a furnace is topped up when it runs low, so it doesn't sit idle while you're
  off mining.
- **Fuel with common sense:** charcoal first, then coal. Lava buckets are used only when there's
  a big pile to cook, so a bucket that lasts 100 items isn't burnt on eight ingots.
- **Lava on tap:** put a cauldron under pointed dripstone with lava above it, and golems refill
  your empty buckets as it fills.
- **Emptied for you:** finished items go into your storage. A hopper under the furnace works too.
- **Only what you label:** unlabelled furnaces are left alone, and nothing from the rest of your
  storage wanders into a fire.

Details are under "Run your furnaces" below.

I'm always open to new ideas for this plugin. Open an enhancement request on GitHub:
https://github.com/mhardin18/copperGolemClerk/issues

Bug reports go there too, though you won't need one: there are no bugs. None. You can trust me
on that. (If a golem does something odd anyway, it's a feature I haven't documented yet. I'd
love to hear about it.)

---

## 🎓 What your golems learn

### 🧩 Sort by kind, not just by exact item
A golem carrying spruce planks uses your chest of oak planks. Stews go with the food,
swords with the weapons, every colour of wool together. Groups are plain lists in
`groups.yml`, so you can change them or make your own. Give a group other names with
`group-aliases` (say `mechanisms: redstone`), and `[mechanisms]` on a sign means that group.

### 🏷️ Read signs and item frames
Write `[logs]`, `[ores]`, `[oak log]`, `[*_ORE]` or `[#planks]` on a sign on a chest, or
hang an item in a frame, and that's what goes there. When several chests would take an
item, the most specific one wins. `[stews]` beats `[food]` for a bowl of stew.

| Sign | Means |
|---|---|
| `[logs]` | anything in the logs group |
| `[oak log]` | just oak logs |
| `[*_ORE]` | every ore block (`*` = any letters) |
| `[*sand]` | items whose name ends in sand: sand, red sand, soul sand |
| `[#planks]` | everything in a Minecraft item tag (`#` = a tag) |
| `[*]` | any item at all (picked before `[Overflow]`, so use `[Overflow]` for a catch-all) |
| `[Overflow]` | a catch-all for things with no home |
| `[No Golems]` | golems keep out |
| `[Only Logs]` | on a copper chest: golems take only the logs out |

**`*` and `#` on a sign.** A `*` stands for any letters, or none, in the item's name. The whole
name has to fit.
- `[*sand]` ends in sand: sand, red sand, soul sand, but not sandstone.
- `[sand*]` starts with sand: sand, sandstone, and its slabs and stairs.
- `[*sand*]` contains sand.
- `[*]` alone is every item.

A `#` names a Minecraft item tag, such as `[#logs]` or `[#minecraft:logs]`. Datapack tags work
too. So do `[@edible]`, `[@fuel]` and `[@record]`.

### ♻️ An overflow chest that empties itself
Items with no home land in your `[Overflow]` chest. Add a chest for them later and idle
golems carry them over by themselves. If a hopper fills the overflow chest (a smelter's
output, say), golems wait until 8 of an item have built up, or 2 minutes. They don't walk
over for every ingot.

### 🗄️ Bigger storage rooms
- Golems **tidy** as they go: partial stacks are merged, like items kept together and enchanted books put in order.
- They **step aside** for each other in one-wide aisles instead of getting stuck.

Each of these is an optional setting:
- Reach chests stacked up to **6 high** (vanilla: 2). Golems reach in with vanilla's animation, so you can see them use the high ones.
- Look up to **128 blocks** away for chests (vanilla: 32).
- Carry up to **64 items** a trip (vanilla: 16).
- Use **barrels and shulker boxes** as well as chests.

### 🔥 Run your furnaces
Label a furnace `[raw iron]` and golems keep it cooking. Items to cook come from your
`[Furnace Supply]` chest. Fuel comes from your `[Fuel]` chest, enough for what's waiting plus
the next load. What's done gets sorted away. Nothing else from your storage goes in a furnace.

**What to write on a furnace.** Any label a chest takes also works on a furnace, a smoker or a
blast furnace, as a sign or an item frame. Golems only put in what that kind of furnace
can cook, so a broad label is safe. A smoker labelled `[food]` gets raw meat and fish, never
bread.

| Label on the furnace | What golems put in | Example |
| --- | --- | --- |
| `[*]` | anything that furnace can cook | a furnace: ores, sand, logs, raw food. A smoker: raw food only |
| A group | the group's items that it can cook | `[ores]` ore blocks (Silk Touch) and ancient debris · `[ingots and gems]` raw iron, gold and copper · `[food]` raw meat, fish, potatoes · `[logs]` logs and wood (charcoal) · `[stone]` cobblestone and stone bricks · `[dirt and sand]` sand, red sand, clay |
| One item | just that item | `[raw iron]` · `[sand]` · `[cobblestone]` · `[clay ball]` · `[wet sponge]` · `[cactus]` |
| A pattern | items whose names match | `[raw_*]` raw metal · `[*_ore]` ore blocks · `[*log]` logs |
| A tag | items in a Minecraft tag | `[#minecraft:logs]` · `[#minecraft:sand]` |
| An item frame | the framed item | a frame holding raw gold |

Don't put these on a furnace. `[Furnace]` is the furnace item, which nothing cooks. `[Fuel]` and
`[Furnace Supply]` go on chests. `/cgc check` on a furnace lists exactly what its label lets in.

**Signs for the chests that feed it.**

| Sign on a chest or barrel | What it does | Spellings that work (any case) |
| --- | --- | --- |
| `[Furnace Supply]` | golems take items to cook from it | `[Furnace Supply]`, `[Furnace Supplies]`, `[Furnaces Supply]`, `[Furnace-Supply]`, `[Furnace_Supply]` |
| `[Fuel]` | golems take fuel from it: charcoal, then coal, then lava buckets | `[Fuel]`, `[Fuels]` |

Lava buckets go in only when a furnace has 100 or more items to cook. Empty buckets go back to
a `[Fuel]` chest and wait for a lava cauldron that dripstone refills. A `[Fuel]` chest that
feeds a furnace through a hopper doesn't take empty buckets (the hopper would push them into
the furnace); buckets in `[Overflow]` wait there instead. Empty buckets golems pick up for
sorting, from `[Overflow]` or a copper chest, are refilled the same way when a lava cauldron is
in range and a `[Fuel]` chest has room.

Neither chest receives sorted items unless it also has an item label. Put both on one sign:
`[Fuel] [charcoal]` or `[Furnace Supply] [raw iron]`.

### 🦺 Look after themselves
- A golem that falls down a shaft or wanders off **walks back home**, the last place it got
  work from. One that's stuck gets reported, with where it is.
- Golems **keep off trapdoors**, **stay out of portals** and **keep out of cauldrons** of
  lava, water or powder snow, walking around them (vanilla golems can slip into a lava
  cauldron and burn).
- A golem **finishes at a chest** before it goes to say hello or steps aside for another
  golem, so lids close behind it.
- Every copper golem death is written to the server log with its cause, so you can see what
  happened to a golem that went missing.

---

## 🎮 For players

- **`/cgc find diamond`** lists the chests near you that hold diamonds, nearest first, including
  diamonds inside shulker boxes. The nearest few glow for a few seconds.
  - It looks 32 blocks around you. Add a number to change that: `/cgc find diamond 60`, up to 64 by default (`find-max-radius`).
  - By default it only looks in your own GriefPrevention claims, so nobody can use it to snoop.
  - Search `torch` and it also tells you about the copper and soul torches nearby.
- **`/cgc check`** explains a chest you can open: what its labels mean and what it takes.
  Looking at nothing, it says which groups the item in your hand belongs to, and which chest
  golems sorting where you stand would take it to. It also tells you when golems would take an
  item to a more specific chest nearby.
- **`/cgc route [item]`** says where golems at the chest you're looking at would take an item,
  and why: which chests, how far, and which label or group chose them.
- **`/cgc overflow`** shows what's piling up in the overflow chests near you, and what label
  would give each item a home.
- **`/cgc label`** suggests what to write on a chest's sign, from what's in it.
- **`/cgc storage`** shows how full the storage around you is, by label, fullest first.
- **`/cgc stats`** shows what golems have sorted in your claims today, in the last 7 days and
  all time (without GriefPrevention, the server's numbers).
- **`/cgc golems`** lists your own golems and where they are, if the server allows it.
  `/cgc golems 50` lists only those within 50 blocks on each axis, the same way find counts.
- **`/cgc help`** lists the commands. `/cgc help <command>` explains one.
- **Hold bamboo** to see a label over each golem saying what it's doing ("carrying 16 birch
  log", "fetching granite", "lost, walking home") and how weathered it is.
- **Right-click a golem with bamboo** to switch that one golem back to plain vanilla sorting.
- In a GriefPrevention claim you **get told** when every chest for an item is full, even
  if you were offline at the time. You also get a summary of what your golems sorted while you
  were away.

## 🛠️ For admins

- `/cgc check` explains any chest: what its labels mean, what it takes, and anything
  stopping golems from using it.
- `/cgc route <x> <y> <z> [world] <item>` is the console form of `/cgc route`.
- `/cgc overflow` lists what's in overflow chests and what label would give each item a home.
- `/cgc golems` shows where the golems are, what they're carrying and whether any are lost.
  Add a radius to list only those nearby.
- `/cgc stats` shows how much the golems have sorted, server-wide.
- `/cgc settings` lists the settings that differ from the defaults, including old defaults
  an upgrade kept and misspelt settings.
- `/cgc config <setting> <value>` changes one setting in `config.yml` and applies it at once,
  without touching the rest of the file. A value the plugin refuses is put back.
- `/cgc groups` compares your item groups with the built-in ones, lists entries that match
  no item, and shows which groups an item is in.
- Players only see what they could open themselves. Admins can see into every claim.
- Optional golem limits cap how many golems in one claim use the plugin. Bigger claims can get
  more. Off by default.
- Load tested with up to 200 golems. A working golem costs about 0.1 ms per tick, the same as
  in vanilla.
- Nearly every feature can be switched off or tuned in `config.yml`. `/cgc reload`
  applies changes without a restart.
- Only copper golems are affected. Iron and snow golems, villagers and other mobs are left
  alone.

### 📊 Usage statistics

From 3.3.0 the plugin sends anonymous statistics to
[bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857): server and plugin
versions, players online, and a golem count as a range. No player names, UUIDs, coordinates or
chest contents. To opt out, set `enabled: false` in `plugins/bStats/config.yml` and restart.

---

## ▶️ Getting started

1. Drop the jar into `plugins/` and restart.
2. Place a copper chest and fill it with mixed items.
3. Place some chests within 32 blocks sideways and 8 up or down. Put one item in each to say
   what it's for, or add a sign such as `[logs]`.
4. Build a copper golem (a carved pumpkin on a copper block) next to the copper chest.
5. Stay nearby, since golems only work in loaded chunks, and watch them file everything.

## ✅ Requirements

- **Paper 26.3**, build 190 or newer. Spigot and Bukkit aren't supported, because the plugin
  uses Paper's golem events.
- **Java 25**
- Recommended: **GriefPrevention**.
  - With it, alerts go to the claim's owner, players' commands stay within their own claims,
    and only players who may build somewhere can switch golems there.
  - Without it, alerts go to ops, and players' `/cgc find` finds nothing until an admin allows it.

## 🔑 Permissions

All permissions are standard nodes, so they work with LuckPerms or any other permissions plugin.

| Permission | Default | Allows |
|---|---|---|
| `coppergolemclerk.find`, `.check`, `.route`, `.label`, `.overflow`, `.storage`, `.stats` | everyone | the player commands, limited to their own claims or what they could open |
| `coppergolemclerk.golems` | everyone | `/cgc golems` for their own golems, if the server turns it on |
| `coppergolemclerk.toggle` | everyone | switching a golem to vanilla and back |
| `coppergolemclerk.allclaims` | op | the commands above see into every claim |
| `coppergolemclerk.alerts` | op | alerts about things outside any claim, where there's no owner to tell |
| `coppergolemclerk.teleport` | nobody | lost golems in the player's claims may be teleported home, if the server sets `lost-golem-teleport-home` |
| `coppergolemclerk.admin` | op | all `/cgc` commands |

## 🌐 Links

- Download: [Hangar](https://hangar.papermc.io/mhardin18/CopperGolemClerk) and [Modrinth](https://modrinth.com/plugin/copper-golem-clerk)
- Full documentation and every setting: [README on GitHub](https://github.com/mhardin18/copperGolemClerk#readme)
- Every built-in item group, its items, and what upgrading does to your groups: [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)
- Changelog: [CHANGELOG.public.md](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.public.md)
- Bugs and ideas: [GitHub issues](https://github.com/mhardin18/copperGolemClerk/issues)
- Licence: GPL-3.0, source on [GitHub](https://github.com/mhardin18/copperGolemClerk)
