# ![](https://raw.githubusercontent.com/mhardin18/copperGolemClerk/main/docs/copper-golem.png) Copper Golem Clerk

**Now hiring: storage clerks.** Must be small, shiny and good with chests. Pay is one copper
block and a pumpkin. Your new clerks sort the way you would: birch logs in with the oak logs,
pickaxes with the tools, whatever your signs say where they say it. Every chest they touch is
left tidy. 58 ready-made item groups mean they start work the moment you drop the plugin in.

For server owners, the clerks come with good manners. Commands respect GriefPrevention claims,
claim owners get full-chest alerts, golem limits per claim are optional, and nearly every
feature can be tuned in the config. They never ask for a raise and never complain about the
cobblestone.

**Every change in every version is in the [full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md).**

## 3.5.0 (not released yet)

### ✨ New

- **A manual in a book.** `/cgc getmanual` gives you a book that explains how to set up sorting. It only
  covers what your server has turned on and what you may use. Run it again to bring your copy up to
  date. Admins can give it to a player with `/cgc getmanual <player>`.
- **Find by enchantment.** `/cgc find looting` lists the chests holding books and gear (swords, tools,
  armour) with Looting, shulker boxes included. Add a level to ask for one: `/cgc find looting_3`.
  Before, it said there was none, even with the book in the chest next to you.

### 🔄 Changed

- **Jukebox playlists keep their order.** On Paper 26.4 a jukebox plays the discs in a chest
  on top of it, slot by slot, so golems don't tidy that chest. Nothing changes on Paper 26.3.
- **Three Paper versions.** Each release now supports the newest three Paper versions, each at its
  newest build (Paper 26.3 build 279 for this release). See "Which Paper versions are supported" under For admins.
- **Less background work.** The plugin does less work in the background. Golems behave the same.

### 🐛 Fixed

- **Golems that wandered up the stairs are walked back.** A golem 9 to 12 blocks above or below its
  copper chest was never rescued, so in tall buildings idle golems collected on one floor. `rescue-lost-golems`
  now starts at 8 blocks up or down.
- **No more long tick near many cauldrons.** Golems now look for cauldrons only at the heights they can reach.
- **Claims stay protected if GriefPrevention can't be read.** After a GriefPrevention update, for example,
  golems leave furnaces alone, and `/cgc find` and `/cgc check` hide containers in other players' claims,
  until claims can be read again.

[More details on 3.5.0 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#350-not-released-yet)

## 3.4.2 (2026-12-24)

### ✨ New

- **`/cgc check` spots a blocked furnace.** On a furnace, smoker or blast furnace it now starts with a red
  line when the input slot holds something that kind of furnace can't cook, such as cooked chicken a
  hopper pushed in. That item blocks the furnace for good.
- **`/cgc check` with an item in your hand** (not looking at a chest) says where golems would take it, how
  far away that chest is and why. If no chest in range takes it, it says what the golem would do instead.

### 🔄 Changed

- **Fewer, clearer full-chest alerts.** An alert is sent only when an item has nowhere to go but `[Overflow]`,
  and one alert names all the full chests for it.
- **Droppers and crafters** that push into a chest count as filling it, like a hopper, so `hopper-fed-chests`
  covers them too.
- **Locked chests** in `/cgc route`, `/cgc overflow`, `/cgc check` and `/cgc find` are named to a player who
  opened them with their key since the server started, or who owns the claim. Everyone else still sees
  "a chest you can't open".
- **Preparing for Paper 26.4**, which isn't officially supported yet. The built-in groups cover its new
  items. Upgrading never changes your groups, so add the new entries to `groups.yml` yourself (see
  [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)). 3.4.2 is still for Paper 26.3 only.
- When one version is released for two Minecraft versions, the update check offers the build for the
  newest Minecraft version your server runs.

### 🐛 Fixed

- **Golems no longer get stuck at a cauldron.** A golem beside a filled cauldron set into the floor could
  be pinned at the edge and set down on the same block again and again, and one in a row of lava
  cauldrons under a low ledge could be stuck for good. Both now get free.
- **`/cgc stats` counts each delivery once.** A delivery could be counted twice, and a quick second load
  not at all. After a server crash, the join summary also no longer counts the whole session the crash cut short.
- **Golems that Paper pauses far from players still do their jobs.** An idle golem that was paused is no
  longer sent to fetch from `[Overflow]` or to a furnace, and given up on, over and over.
- **Fuel gets through.** A golem that can't get to the nearest `[Fuel]` container now tries again, then
  uses another one, instead of sending a lava bucket to `[Overflow]`.
- **Copper chests golems can't reach or open** no longer stop golems from fetching from `[Overflow]`.
- **High chests.** With `deliver-reach` above 2, a golem whose walk to a high chest stalled could send its
  item to `[Overflow]` while the right chest had room. It now tries again first.
- **Chest lids** a golem left up, or that the plugin opened when it stopped or reloaded, now close.
- **Leads, boats and minecarts.** A golem on its way to a high chest that you take on a lead or put in a
  boat or minecart is let go at once, instead of pulling against the lead for about 10 seconds.
- **Safer files.** `config.yml` and `groups.yml` are no longer left cut short by a failed write, and
  `/cgc config` no longer changes values like `007` or `2026-12-20` that YAML reads as numbers or dates.

[More details on 3.4.2 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#342-2026-12-24)

## 3.4.1 (2026-12-13)

### ✨ New

- Nothing in this release.

### 🔄 Changed

- Nothing in this release.

### 🐛 Fixed

- **A sign with many stars could stall the server.** A sign like `[*******q]` held the server for 20+
  seconds, and any player who can place a sign could do it.
- **Other players' chests stay private.** `/cgc route`, `/cgc overflow` and `/cgc check` could show where
  chests in other players' claims, or locked chests, were, and their labels. They no longer do. The
  console and `coppergolemclerk.allclaims` still see everything.
- **Safer data and config.** Data files are saved safely, and a damaged one is kept as
  `.broken-<date-time>`. A list setting written as one value (`furnace-fuel: coal`) now works, cooldowns
  accept decimals, and `config.yml` files with a byte-order mark or not saved as UTF-8 are handled.
- **Golems no longer get stuck.** A golem is no longer frozen after a chest gesture, and one that falls
  into a filled cauldron no longer hangs in the air.
- **Furnaces and fuel.** Golems stop fetching empty buckets for a lava cauldron they can't reach, and
  fuel for a furnace they can't reach goes back to `[Fuel]`.
- **Reach.** No more delivering to or taking from a high chest through a floor, ceiling or wall corner.
- **Labels and commands.** A label made only of dashes or underscores (`[-]`) no longer makes a chest a
  home for every item, `/cgc route` refuses air, and `/cgc label` and `/cgc check` stop suggesting
  `[stone]` for "just stone" when it means the stone group.

[More details on 3.4.1 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#341-2026-12-13)

## 3.4.0 (2026-12-12)

### ✨ New

- **Hopper-fed chests need a label.** A chest that a hopper fills, like a sugar cane farm's collection
  chest, holds only what the farm makes, so it used to look like a home for every item in that group.
  With `hopper-fed-chests: labels-only` (the default) golems use such a chest only if it has a label. A
  `[Bone*]` chest a composter fills still gets bones. Add a label to let golems fill one too, or set
  `any` for the old behaviour.
- **Far delivery alerts.** If golems take an item out of a copper chest and put it in a chest no sign
  chose more than 24 blocks away (`far-delivery-alerts`), the claim owner is told, with both places. No
  more sugar-cane chests quietly collecting pumpkins. Labelled chests and items from furnaces or
  `[Overflow]` chests are never reported; `0` turns it off.
- **`/cgc route [item]` answers "why did golems carry this so far?"** Look at a chest and run it with an
  item in your hand, or name one (`/cgc route pumpkin`). It shows the chests golems standing there would
  take the item to, how far away each is and why, which matching chests lost to a more specific one, and
  which were skipped for having no room or being filled by a hopper.
- **`/cgc config <setting> <value>`** changes one setting in `config.yml` from in game and applies it at
  once, without touching the rest of the file.

### 🔄 Changed

- Golems cost the server less while they search, and `avoid-cauldrons` no longer builds a move event for
  every mob.
- The anonymous golem count sent to bStats now counts golems seen in the last 24 hours, so a server with
  nobody online no longer reports 0. The sightings are kept in `plugins/CopperGolemClerk/golem-sightings.yml`,
  which never leaves your server.

### 🐛 Fixed

- **A golem stuck under a chest for good**, trying the same path over and over. When the plugin teleported
  a golem it could put it inside a carpet or bottom slab. Golems are now set on top of them.

[More details on 3.4.0 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#340-2026-12-12)

## 3.3.0 (2026-12-02)

### ✨ New

- **Golems keep out of cauldrons.** With `avoid-cauldrons` (on by default), a golem never steps into or
  onto a cauldron of lava, water or powder snow. It walks around one instead, and one that touches lava
  anyway isn't hurt. Vanilla golems could slip into a lava cauldron and burn.
- **Empty buckets come back full.** Empty buckets golems pick up for sorting, from an `[Overflow]` chest
  or a copper chest, are refilled at a lava cauldron and put in a `[Fuel]` chest.
- **Golems take a seat.** A golem with nothing to do for a while walks to a free cushion nearby and sits
  on it, and gets up the moment there's work. Turn it off with `sit-on-cushions: false`.
- **A chest per enchantment.** Name an enchantment on a sign, like `[Mending]` or `[Efficiency bks]`, or
  several with `[Books: Mending, Aqua, Silk]`, a start like `[Bk: Fi*]` or a range like `[Bk: A-E]`, and
  golems take those enchanted books there. The label covering fewer enchantments wins, and all of them
  beat `[books]`, so `[Bk: A-Z]` is a catch-all.
- **Enchanted books in order.** When golems tidy a chest (`tidy-chests`), enchanted books go A to Z by
  enchantment, then by level, lowest first.
- **`/cgc settings`** lists the settings that differ from this version's defaults, and **`/cgc groups`**
  compares your item groups with the built-in ones (admins and the console).
- **Groups have their own file.** Item groups and their aliases are in `groups.yml` now, and `config.yml`
  has only the settings. Upgrading moves yours there unchanged. [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md) lists every built-in group.
- **Anonymous usage statistics** are sent to [bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857),
  including a golem count as a range. Easy to turn off (see "Usage statistics" under For admins).

### 🔄 Changed

- **More fetchers.** `fetchers-per-overflow-chest` now defaults to 4 (was 2), and 0 means no limit.
  Upgrading keeps your value.
- **New and moved groups.** A new `resin` group holds all the resin items, a new `fish` group gives fish
  their own `[fish]` chest (they stay in `food` too), and the nether brick item is in `nether` now, not
  `materials`. Your own `groups.yml` is never changed: add them yourself and `/cgc groups` shows what differs.
- **Greetings stay out of the way.** A golem only says hello to an iron or snow golem it can walk up to
  within 2 blocks up or down, and never goes where it couldn't walk back to work.
- **Lighter on the server.** Cheap checks come before the ones that read every chest in range, and idle
  golems look for work a few at a time, spread over 5 seconds, so the long tick every 5 seconds is gone.

### 🐛 Fixed

- **Golems pausing at a cauldron.** An idle golem turned back from a cauldron could hover at it forever,
  for example at a dripstone lava farm. It now wanders away from it.
- **Greetings** no longer give up when a golem steps down a block, or end with "couldn't get back to its
  work" with the way back right there.
- **Empty buckets** are no longer put into a `[Fuel]` chest that feeds a furnace through a hopper, where
  they never waited for the cauldron.
- Tab completion for `/cgc find <item>` and `/cgc groups item <item>` works again.

[More details on 3.3.0 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#330-2026-12-02)

## 3.2.0 (2026-11-10)

### ✨ New

- **Other names for groups.** Add `group-aliases` (in `groups.yml` from 3.3.0), for example
  `mechanisms: redstone`, and `[mechanisms]` on a sign means that group. It's empty by default.
- **Search a radius.** `/cgc find diamond 50` and `/cgc golems 50` look within 50 blocks.
  `find-max-radius` (default 64) is the most a player can ask `/cgc find` for.
- **`/cgc check` and `/cgc label` name the rival.** When golems would take an item to a more specific
  chest, they say which chest and how to keep the item in this one.

### 🔄 Changed

- **Finished items come out first.** Golems take what a furnace made out before they go back to sorting.
  `furnace-jobs-before-sorting` still keeps sorting moving.
- **Home is the last place a golem got work from.** That can be a furnace, an `[Overflow]` chest or a
  `[Fuel]` or `[Furnace Supply]` chest, not only a copper chest. Lost golems walk back to it.
- **Greetings stay near work.** Idle golems only visit an iron or snow golem close to their home, and
  walk back to their chest or furnace afterwards.
- **Chest lids open.** A chest, barrel or shulker box opens briefly when a golem takes from it or fills
  it for you.
- **Tidier default groups.** `decorations` is split into `signs`, `banners`, `pottery` and `beds`,
  `stone` into `stone`, `deepslate` and `tuff`, and `utility-blocks` is now part of `workstations`. Your
  own groups are left alone.

### 🐛 Fixed

- Golems leave a furnace's output alone when a hopper minecart under it collects it, as they already did
  for a hopper.

[More details on 3.2.0 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#320-2026-11-10)

## 3.1.0 (2026-11-05)

### ✨ New

- **Furnaces come first.** An idle golem tends furnaces before it sorts. Set
  `furnace-jobs-before-sorting` to 0 if you want sorting first, as before.
- **Bigger claims, more golems.** Set `claim-blocks-per-extra-golem` and each claim gets one more golem
  for every that many claim blocks. It's off (0) by default.
- **Longer sign labels.** Leave the `[` open and close the `]` on a later line.
- **Search farther.** `search-distance` (default 32, up to 128) sets how far golems look for chests and
  furnaces.
- **Smarter `/cgc check`.** It now ends with suggested sign labels for the chest you're looking at.

### 🔄 Changed

- **Shorter group names.** `templates`, `materials`, `foliage`, `concrete` and `terracotta` replace some
  long ones. Old and new names both work on signs, and your own groups are left alone.
- **Quicker walks.** Golems give up on a stuck walk sooner, and an item with no home goes back in its
  copper chest after about 30 seconds. `matching-chest-timeout-seconds` is retired and removed from
  your `config.yml` on upgrade.
- **Unclaimed land isn't limited any more.** `max-golems-outside-claims` is retired and removed on
  upgrade. You don't need to do anything.
- Adding or changing a sign clears the "no home" marks nearby, so golems try those items again straight away.

### 🐛 Fixed

- **Lava cauldrons** are found as far out as furnaces and chests, not just 16 blocks.
- **Furnace jobs** no longer use a furnace, `[Fuel]` or `[Furnace Supply]` chest through a wall or
  floor, work in rows 4 to 6 with `deliver-reach` above 3, and aren't dropped halfway through a long walk.
- **Sorting no longer starves furnaces**, which could happen with `furnace-jobs-before-sorting` at 1.
- **High chests in a wall.** With `deliver-reach` or `take-reach` raised, the top row of a wall of chests
  built against a hillside never got its items. They went to `[Overflow]`.
- A golem walking to an `[Overflow]` chest stops if the item no longer has a home there, instead of
  carrying it straight back.

[More details on 3.1.0 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#310-2026-11-05)

## 3.0.0 (2026-11-02)

🔥 **The Furnaces Are Alive.** Your clerks have been promoted to the kitchen.

### ✨ New

- **Golems run your furnaces** (`furnace-feeding`, on by default). Put a sign like `[raw iron]` on a
  furnace, smoker or blast furnace, and golems keep it cooking. They bring items to cook from your
  `[Furnace Supply]` chest and fuel from your `[Fuel]` chest, then carry the ingots, glass and steak off
  to wherever they belong. No hopper towers, no waiting around for the last stack of sand, and nobody
  burns the coal you were saving. (They don't eat the steak. We checked.) Details are under "Run your furnaces" below.
  - **Fed on time:** a furnace is topped up when it runs low, so it doesn't sit idle while you're off mining.
  - **Fuel with common sense:** charcoal first, then coal. Lava buckets are used only when there's a big
    pile to cook, so a bucket that lasts 100 items isn't burnt on eight ingots.
  - **Lava on tap:** put a cauldron under pointed dripstone with lava above it, and golems refill your
    empty buckets as it fills.
  - **Emptied for you:** finished items go into your storage. A hopper under the furnace works too.
  - **Only what you label:** unlabelled furnaces are left alone, and nothing from the rest of your
    storage wanders into a fire.
- **Your `config.yml` stays up to date.** When you upgrade, settings new in that version are added with
  their explanations, and the explanations of the ones you have are updated. Your values are never
  changed, and the old file is kept as `config-before-<version>.yml`.
- **Quieter overflow chests.** If a hopper fills the overflow chest (a smelter's output, say), golems
  wait until 8 of an item have built up, or 2 minutes, instead of walking over for every ingot.
- **`/cgc label`** suggests what to write on a chest's sign, from what's in it, and **`/cgc storage`**
  shows how full the storage around you is, by label, fullest first.

### 🔄 Changed

- Golems fetching from an `[Overflow]` chest take up to `carry-amount` of an item across several stacks,
  not just the first.
- `[*]` on a chest is picked before `[Overflow]`.

### 🐛 Fixed

- **`max-golems-per-claim`** is counted for each claim on its own, as documented. It used to add up all
  the claims of one owner.
- `/cgc golems` no longer lists a golem as "not loaded" for 30 days when it was killed just before its
  chunk unloaded.

[More details on 3.0.0 in the full changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md#300-2026-11-02)

---

Got a question, an idea or a storage room to show off? Come and talk about it in
[GitHub Discussions](https://github.com/mhardin18/copperGolemClerk/discussions). I'm always open to new ideas for this plugin.

Bug reports go to [GitHub issues](https://github.com/mhardin18/copperGolemClerk/issues), though you
won't need one: there are no bugs. None. You can trust me on that. (If a golem does something odd
anyway, it's a feature I haven't documented yet. I'd love to hear about it.)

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
  - Search an enchantment, like `/cgc find looting`, for books and gear that have it. Each line says which and at what level: `book (Looting III)`.
    For one level use `/cgc find looting_3`; add `books` to leave out gear: `/cgc find mending books`.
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
- **`/cgc getmanual`** gives you a book that explains how to set up sorting. Run it again to update
  your copy after the server's settings change.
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
- `/cgc getmanual <player>` gives the manual book to a player who is online. It is written from your
  settings, so it doesn't explain features you have turned off.
- `/cgc settings` lists the settings that differ from the defaults, including old defaults
  an upgrade kept and misspelt settings.
- `/cgc config <setting> <value>` changes one setting in `config.yml` and applies it at once,
  without touching the rest of the file. A value the plugin refuses is put back.
- `/cgc groups` compares your item groups with the built-in ones, lists entries that match
  no item, and shows which groups an item is in.
- Players only see what they could open themselves. Admins can see into every claim.
- Optional golem limits cap how many golems in one claim use the plugin. Bigger claims can get
  more. Off by default.
- Easy on the server: a working golem costs about 0.1 ms per tick, the same as in vanilla.
- Nearly every feature can be switched off or tuned in `config.yml`. `/cgc reload`
  applies changes without a restart.
- Only copper golems are affected. Iron and snow golems, villagers and other mobs are left
  alone.

### 🧭 Which Paper versions are supported

Each release supports the newest Paper version it's made for and the two before it. A release for
Paper 27.1, for example, also runs on 26.4 and 26.3, so you don't have to update Paper right away.
Small updates such as 26.4.1 count as part of 26.4.

- **Supported builds:** within each supported version, only the newest build is supported and
  tested in game. For Copper Golem Clerk 3.5.0, that is Paper 26.3 build 279. This is updated with
  every plugin release.
- **Older builds and versions** may still work, but they aren't tested or supported. If you have a
  problem on one, update Paper to the newest build first. Nothing older than Paper 26.3 build 190
  can run the plugin.
- **New Paper features:** anything that needs a newer Paper version does nothing on older ones.
- **When support ends** for a version, the [changelog](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md) says so.

### 📊 Usage statistics

From 3.3.0 the plugin sends anonymous statistics to
[bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857): server and plugin
versions, players online, and a golem count as a range. No player names, UUIDs, coordinates or
chest contents. To opt out, set `enabled: false` in `plugins/bStats/config.yml` and restart.

---

## 🐞 Using debug

Two settings in `config.yml` make the plugin explain itself in the server console. Both are off by
default, change nothing golems do, and players never see them.

- **`debug`** logs every decision the plugin makes, with the reason: which chests a golem may go to and
  why a delivery is accepted or refused, furnace jobs, `[Overflow]` fetches, items returned to their
  copper chest, giving way, greetings, cushions, reach, portals, tidying, update checks, and chest lids a
  golem left open.
- **`trace-golems`** is even chattier. Once a second it logs each golem's state, position, held item and
  whether it's walking (with where its path ends) whenever any of those changed, with a reminder
  every 5 seconds while it carries something, plus every walk and teleport the plugin sends a golem on. Use it only to follow exactly what a golem does, for example
  during long pauses.

**When to use it.** While you set up groups and labels, or when golems do something unexpected. For a
simple question, try `/cgc check` (what a chest takes and why) and `/cgc route` (where golems would take
an item) first. They're quicker and don't fill the log.

**Turn it on**
1. In game as an admin, or in the console: `/cgc config debug true`. Or edit `plugins/CopperGolemClerk/config.yml`,
   set `debug: true`, and run `/cgc reload`. No restart needed.
2. Let the golems work, or make the thing happen again.
3. Read the server console, or `logs/latest.log` in your server folder. Each line is tagged with the plugin name.

**Turn it off.** `/cgc config debug false` (or `debug: false` in the file, then `/cgc reload`). It writes
several lines per golem per delivery, so with many golems it fills the log fast. Switch `trace-golems`
on and off the same way.

**Reading it.** A delivery decision looks like this:

```
COPPER_GOLEM carrying OAK_LOG -> CHEST at 120,64,-35: ALLOW (label matches [logs])
COPPER_GOLEM carrying DIRT -> CHEST at 10,64,10: DENY ([No Golems] sign)
```

That is the golem, the item it carries, the chest it reached and where it is (x,y,z), what the plugin
decided, and why in brackets. `DEFAULT` means the plugin left the choice to vanilla, which accepts only
the same item or an empty chest.

While a golem is walking past chests you also see which it may go to:

```
COPPER_GOLEM carrying OAK_LOG may target CHEST at 120,64,-35: true (matching chest)
```

With `trace-golems` on, a line looks like this (the first part of the golem's ID, then its state, held
item and amount, block position, exact height, and where its path ends):

```
trace golem 3f9a1c2e state=IDLE held=OAK_LOGx16 pos=120,64,-35 y=64.00 path=to 130,64,-30 ticksLived=1234
```

A golem that carries something but hasn't changed gets a reminder line every 5 seconds, marked `(same)`.

**Reporting a problem.** Open an issue on [GitHub](https://github.com/mhardin18/copperGolemClerk/issues)
and include: your plugin version (`/cgc version`) and Paper version, what you expected and what the
golem did, the sign labels on the chests involved (or the `/cgc check` output for them), the setting
changes from `/cgc settings`, and the part of the log around the moment it happened, with `debug` on.
Trim it to the relevant minute. For a stuck or wandering golem, add a short stretch with `trace-golems` on. Issues are public, so remove anything private first, such as IP addresses, player names or coordinates you don't want to share.

---

## ▶️ Getting started

1. Drop the jar into `plugins/` and restart.
2. Place a copper chest and fill it with mixed items.
3. Place some chests within 32 blocks sideways and 8 up or down. Put one item in each to say
   what it's for, or add a sign such as `[logs]`.
4. Build a copper golem (a carved pumpkin on a copper block) next to the copper chest.
5. Stay nearby, since golems only work in loaded chunks, and watch them file everything.

## ✅ Requirements

- **Paper 26.3**, newest build (build 279 when 3.5.0 was released). Spigot and Bukkit aren't supported, because the plugin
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
| `coppergolemclerk.getmanual` | everyone | `/cgc getmanual`, the manual book (giving it to someone else needs admin) |
| `coppergolemclerk.toggle` | everyone | switching a golem to vanilla and back |
| `coppergolemclerk.allclaims` | op | the commands above see into every claim |
| `coppergolemclerk.alerts` | op | alerts about things outside any claim, where there's no owner to tell |
| `coppergolemclerk.teleport` | nobody | lost golems in the player's claims may be teleported home, if the server sets `lost-golem-teleport-home` |
| `coppergolemclerk.admin` | op | all `/cgc` commands |

## 🌐 Links

- Download: [Hangar](https://hangar.papermc.io/mhardin18/CopperGolemClerk) and [Modrinth](https://modrinth.com/plugin/copper-golem-clerk)
- Full documentation and every setting: [README on GitHub](https://github.com/mhardin18/copperGolemClerk#readme)
- Every built-in item group, its items, and what upgrading does to your groups: [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)
- Changelog: [CHANGELOG.md](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md)
- Questions, ideas and showing off your storage: [GitHub Discussions](https://github.com/mhardin18/copperGolemClerk/discussions)
- Bugs and debug logs: [GitHub issues](https://github.com/mhardin18/copperGolemClerk/issues)
- Licence: GPL-3.0, source on [GitHub](https://github.com/mhardin18/copperGolemClerk)
