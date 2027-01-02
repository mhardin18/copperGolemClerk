# Changelog

All versions are for Paper 26.3 (Java 25). Nothing older than build 190 can work.

To upgrade, replace the old plugin jar in `plugins/` with the new one and restart. Your `config.yml` is kept. Settings new in a version are added to it at startup, with their explanations, and the explanations of the settings you have are updated.

Every change in more detail, and versions before 3.0.0, are in [CHANGELOG.md](https://github.com/mhardin18/copperGolemClerk/blob/main/CHANGELOG.md).

## 3.5.0 (not released yet)

### New
- `/cgc getmanual` gives you a book, the Copper Golem Manual, that explains how to set up sorting with copper golems. It only covers what your server has turned on and what you may use. Run it again to bring your copy up to date. Admins can give it to a player with `/cgc getmanual <player>`. Everyone may use it by default (`coppergolemclerk.getmanual`).
- `/cgc find` now searches by enchantment. `/cgc find looting` lists the chests with books and gear that have Looting, shulker boxes included, and says which and at what level. Use `/cgc find looting_3` for one level and `/cgc find mending books` to leave out gear. Before, it always said there was none.

### Changed
- On Paper 26.4, golems no longer tidy a chest that sits on a jukebox, so the playlist keeps its order. Nothing changes on Paper 26.3.
- Each release now supports the newest three Paper versions. Within each, only the newest build is supported. For this release that is Paper 26.3 build 279. If you are on an older build, update Paper first. Nothing older than 26.3 build 190 can work.
- The plugin does less work in the background. Golems behave the same.
- The help text, permission descriptions and explanations in `config.yml` are clearer, with the allowed range of more settings.

### Fixed
- Golems that wandered a few floors up or down from their copper chest in a tall building are now walked back home. Before, a golem 9 to 12 blocks above or below its chest was never rescued, and idle golems collected on such a floor. `rescue-lost-golems` now starts at 8 blocks up or down.
- Servers with cauldrons in many chunks no longer get one long tick every few seconds from golems looking for cauldrons.
- Other players' claims stay protected if GriefPrevention can't be read (for example after a GriefPrevention update). Golems leave furnaces alone, and `/cgc find` and `/cgc check` hide containers in claims that aren't yours, until claims can be read again.

## 3.4.2 (2026-12-24)

This release is bug fixes and small improvements, with no new settings or commands. Upgrading is recommended for every server, and it is for Paper 26.3 (build 190 or newer).

### New
- `/cgc check` on a furnace, smoker or blast furnace now starts with a red line when its input slot holds something that kind of furnace can't cook, such as cooked chicken a hopper pushed in. That item blocks the furnace for good, because hoppers and golems never take items out of the input slot.
- `/cgc check` with an item in your hand, not looking at a chest, now says where golems would take it. A second line names the chest, its distance and why, for example `label matches [Ladders]`. If no chest in range takes it, it says what the golem would do with it, and a hint points to `/cgc route`.

### Changed
- Full-chest alerts (`full-chest-alerts`) are now sent only when an item has nowhere to go but `[Overflow]`. If any chest that takes the item still has room, there is no alert.
- When an item has no room left, one alert names all the full chests for it, for example "The [dirt] chests at A, B and C are all full". The same set of chests is not repeated within `alert-cooldown-minutes`.
- Locked chests in `/cgc route`, `/cgc overflow`, `/cgc check` and `/cgc find` are now named to a player who has opened them with their key since the server started, or who owns the GriefPrevention claim they are in. Before, every locked chest showed as "a chest you can't open", even to the player who locked it. Everyone else still sees that line.
- A dropper or a crafter pushing into a chest now counts as filling it, so that chest is a hopper-fed chest (`hopper-fed-chests`), like one a hopper fills. A smelter line (chest, hopper, furnace) is also followed through droppers and through up to 2 containers between hoppers, so those chests are no longer sorted into.
- When the same version is released for two Minecraft versions, the update check now offers the build for the newest Minecraft version your server runs.
- Paper 26.4 is not supported yet, but the built-in groups now cover its new items. Upgrading never changes your groups, so on an existing server add the new entries to `groups.yml` yourself (see [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/v3.4.2-paper26.3/GROUPS.md)), then run `/cgc reload`. `/cgc groups` shows the differences. Nothing changes on Paper 26.3.
- The `/cgc help` text and the permission descriptions now say that `/cgc find` and `/cgc check` include locked containers in your own claim or ones you've opened with the key, that `/cgc golems all` stops at 100 golems, and that `coppergolemclerk.allclaims` also covers `label` and `storage`.

### Fixed
- Stats: `/cgc stats` and the join summary no longer count items twice when a chest only had room for part of a stack, or when Paper reported a delivery late. A quick second delivery to the same chest is no longer missed.
- After a server crash, a player's join summary no longer counts everything golems sorted during the session the crash cut short. It now counts from the last stats save.
- With `deliver-reach` above 2, a golem whose walk to a high chest stalled could send its item to `[Overflow]` while the right chest had room. The golem now tries again before the chest is skipped, and a golem standing on the delivery spot is no longer treated as a stall.
- A golem on its way to a high chest, or one past vanilla's range, that a player takes on a lead or puts in a boat or minecart is now let go at once. Before, it pulled against the lead for about 10 seconds.
- Golems no longer get stuck on empty cauldrons in a row of lava cauldrons, or pinned at the edge of a filled cauldron set into the floor. A golem that can't get free is set down on a nearby open spot.
- A single empty bucket fetched from `[Overflow]` for a full lava cauldron no longer goes back to `[Overflow]` when no path to the cauldron is found just then. If lava drips into that cauldron, the bucket waits in `[Fuel]`.
- A golem that couldn't get to a `[Fuel]` container in time now tries up to 3 times, using another `[Fuel]` container if there is one, before the item is sorted like anything else. Before, lava buckets usually ended up in `[Overflow]`.
- Golems now skip a `[Fuel]` container they just failed to reach and use the next nearest one. Before, a walled-off nearest container meant furnaces got no fuel.
- Empty buckets and furnace supplies are no longer sent to `[Overflow]` just because the golem was stepping up or down a block when it picked where to take them.
- With `carry-amount` above or below 16, the load is now adjusted using the copper chest the golem actually opened, not the nearest one.
- Chest lids a golem or the plugin left open are now closed. A lid the plugin opened closes when the plugin stops or reloads, and one a golem left up closes within about 5 seconds.
- `config.yml` and `groups.yml` are no longer left cut short by a failed write, such as a full disk. A file that is a symbolic link stays a link.
- `/cgc config` no longer changes words YAML reads as numbers or dates. `/cgc config disabled-worlds 007` stored the world as 7, and `2026-12-20` was dropped without a warning. These words are now stored as typed.
- Golems that Paper pauses far from players (no player within about 32 blocks) now do their jobs. Jobs such as fetching from `[Overflow]` or furnace work are given only to awake golems and start in the next waking spell, instead of being given up on repeatedly. A carried item is no longer put back too early, and a paused golem no longer triggers a false "can't find a way back" alert.
- Golems no longer skip fetching from `[Overflow]` because of a copper chest they can't walk to or open, such as one that is walled off, locked or covered by a block. After you open a way, it can take up to 2 minutes for golems to notice.

## 3.4.1 (2026-12-13)

Bug fixes only: no new settings or commands. Upgrading is recommended for every server, especially for the fix for a sign that could stall the server, and the fix that stops `/cgc route`, `/cgc overflow` and `/cgc check` from showing chests in other players' claims.

### New
- Nothing in this release.

### Changed
- Nothing in this release.

### Fixed
- A sign that could hold the server up for 20 seconds or more, which any player who can place a sign could cause, no longer does. Upgrading is recommended.
- `/cgc route`, `/cgc overflow` and the "more specific chest" line in `/cgc check` no longer show chests in other players' claims, or locked ones, or their labels. They say "a chest you can't open (someone else's claim, or locked)". The console and `coppergolemclerk.allclaims` still see everything. Upgrading is recommended.
- `/cgc golems all` (admins) no longer errors when a remembered golem's world isn't loaded.
- `/cgc route` refuses air as an item. Distances read "1 block", "here" or "N blocks up/down". Before, they read "1 blocks" and "(1 blocks here)".
- Coordinates without a world, from a command block or an entity, mean the sender's own world. Before, they always meant the first world.
- A radius too big to be a whole number now means the largest radius. Before, it was refused. A player's `/cgc golems <big number>` no longer says only admins can give a position.
- A player's `/cgc find` with a mistyped item no longer starts the 2-second cooldown. A golem killed just before the server stops is no longer listed by `/cgc golems` as "last seen" for 30 days.
- Golems wait to tidy a double chest while a player has either half open, as they already did for single chests.
- A label made only of dashes or underscores (`[-]`, `[_]`, `[---]`) matches nothing and is listed as ignored. Before, it made the chest a home for every item.
- `/cgc label` and `/cgc check` no longer suggest "`[stone]` = just stone" when `[stone]` means the stone group. They suggest `[minecraft:stone]` for just that item, and never list the same label twice. The same applies to books, buckets, maps, rails, candles, shulker boxes and bundles.
- A datapack enchantment whose key has double, leading or trailing underscores no longer causes an error near `[Books: ...]` chests.
- A golem that can't reach a lava cauldron no longer fetches empty buckets for it over and over. Furnaces get fuel, items to cook and take-outs in the meantime.
- A golem doesn't take fuel for a furnace it can't reach. Fuel it fails to deliver goes back to `[Fuel]` instead of slowly filling `[Overflow]`.
- Golems fetching from high or far copper chests take the sortable enchanted book, not a homeless one in front of it.
- Golems never carry more than one stack of an item whose stack size was changed. Golems no longer deliver to or take from a high chest through a floor, ceiling or wall corner.
- A golem delivering to a high or far chest stops walking if it goes over `max-golems-per-claim`, or if its world is turned off. A golem with no home no longer adopts, or walks to, a work place in another player's claim.
- A golem is only reported stuck if it can reach neither its home nor the nearest copper chest. The alert names its home. A home that's broken or unlabelled mid-walk stops the walk quietly, with no false alert and no teleport.
- A home in a deleted world is forgotten without the "different world" alert every 5 minutes. A home in a world that's only unloaded is kept. With `lost-golem-teleport-home`, a golem that was leashed or put in a vehicle meanwhile isn't teleported. "Teleported" is only said when it worked, and a golem is never put into a block.
- A golem that unloads or teleports during a chest gesture no longer freezes for good. Golems left paused by a crash start moving again. A golem falling into a filled cauldron with nowhere to land drops in after a second (unharmed in lava), instead of hanging in the air.
- A golem walking back after a greeting stops if it's switched to vanilla, goes over the claim limit, or `greet-other-golems` is turned off.
- A golem the plugin sat on a cushion stands up when its chunk unloads and sits again later, so removing the plugin can't leave golems seated for good.
- A failed update check (GitHub down or rate-limited) no longer forgets a newer release already found, so admins joining are still told. `/cgc version` says the last check failed and shows the one before.
- "Couldn't check for updates" always gives the real reason; it could say "null" when two checks overlapped. Alerts queued for an offline claim owner aren't lost if they log off within 2 seconds of joining. They come on their next join.
- A list setting written as one value (`disabled-worlds: world_nether`, `furnace-fuel: coal`, `destination-containers: barrel`, or a group with one entry) counts as a list of one. Before, it was ignored. With a `config.yml` not saved as UTF-8, a deleted `groups.yml` is recreated again. `/cgc config`, the settings upgrade and the groups move leave the file alone and say how to fix it.
- A `config.yml` saved with a byte-order mark no longer gets its first setting added a second time on upgrade, which overrode your value. `/cgc config greet-cooldown-minutes 0.5` (and `alert-cooldown-minutes`) accepts decimals. A huge `greet-cooldown-minutes` now means never greet again; it used to wrap around to no cooldown.
- New warnings, shown in `/cgc settings` and refused by `/cgc config`: `homeless-retry-minutes` below 1, `overflow-alert-percent` outside 0-100, cooldowns below 0.1, and numbers too big for a whole number.
- `/cgc config` refuses `null`, and quotes values YAML would misread. `#any` was written as a comment and reported as "Set to null".
- `stats.yml`, `golems.yml` and `golem-sightings.yml` are written to a temporary file and then moved into place, so a crash or full disk can't leave them cut short. A file that can't be read is kept as `<file>.broken-<date-time>`, with one warning. Before, lifetime stats were silently overwritten.

## 3.4.0 (2026-12-12)

### New
- `hopper-fed-chests` (default `labels-only`, or `any`). A chest that a hopper fills is now a golem destination only through its labels. Before, a farm's collection chest looked like a home for every item in its group, and golems carried pumpkins 50+ blocks to a sugar cane farm's chest. Labelled chests work as before, and `[Overflow]` chests still work. Add a label to let golems fill a hopper-fed chest too, or set `any` for the old behaviour. `/cgc check` says when a hopper-fed chest is skipped. Upgrading adds the setting.
- `far-delivery-alerts` (default 24) tells the claim owner when golems take an item out of a copper chest and put it in a chest no label chose (one that matched by contents or group, or an empty one) more than that many blocks away. Chests with a label, `[No Golems]` chests, and items that came from a furnace or an `[Overflow]` chest are never reported. It works like the full-chest alerts, and the same chest and item aren't reported again within `alert-cooldown-minutes`. `0` turns it off. Upgrading adds the setting.
- `/cgc route [item]` says where golems at the chest you're looking at would take an item, and why, for the item in your hand or one you name (`/cgc route pumpkin`). It lists the chests they'd take it to with the distance and reason for each, the chests that lose to a more specific one, and chests skipped for having no room or for being unlabelled and filled by a hopper. It looks at a container within 6 blocks. Players need `coppergolemclerk.route` (everyone by default) and can only route from containers they could open. The console form is `/cgc route <x> <y> <z> [world] <item>`.
- `/cgc config <setting> <value>` (admins and the console) changes one setting in `config.yml` and applies it at once, like `/cgc reload`. Other lines and comments stay, and a setting missing from the file is added at the end with its explanation. `/cgc config <setting>` with no value shows the setting, and tab completion offers the setting names and values.
  - **Values:** `true` or `false` (`on`/`off` and `yes`/`no` work too) for on/off settings, whole numbers for numbers, and lists as `coal, charcoal` or `[coal, charcoal]` (`none` for an empty list). `default` puts the shipped default back.
  - **Refused values:** if the reload warns about the setting (for example `carry-amount 99`, which must be 1 to 64), the change is put back and you're told why.
  - **Mistakes in the file:** a `config.yml` with a YAML mistake is left alone. Fix it, then run `/cgc reload`.
  - **Groups:** item groups and `group-aliases` can't be changed this way. They're in `groups.yml`.

### Changed
- Golems cost the server less while they search: each chunk's containers are listed once and shared by every golem, and chest labels (signs and item frames) are read once and kept for up to a second per chest. Placing or breaking a block or sign, or writing a sign or frame, updates them at once. A chest or label added by a command or a world editor is seen within a second.
- `avoid-cauldrons` no longer makes the server build a move event for every mob, every tick. It watches for moves only while a golem is within 5 blocks of a filled cauldron.
- The bStats `golems` chart now counts golems seen in the last 24 hours, not the loaded golems at the moment bStats asked. Servers with nobody online reported 0. Each golem's ID and last sighting are kept in a new file, `plugins/CopperGolemClerk/golem-sightings.yml`, so a restart doesn't reset the count. The file never leaves the server. With `enabled: false` in `plugins/bStats/config.yml`, no sightings are kept and the file isn't written.

### Fixed
- A golem could get stuck under a chest for good, trying the same path over and over. When the plugin teleported a golem (the set-down beside a cauldron after a fall into one, or `lost-golem-teleport-home`), it put the golem inside a carpet or bottom slab. Teleported golems are now set on top of carpets and slabs.

## 3.3.0 (2026-12-02)

### New
- Item groups have their own file, `groups.yml`, next to `config.yml`. It holds `groups:` and `group-aliases:`, and `config.yml` keeps every other setting. The first start of 3.3.0 moves an older `config.yml`'s groups and aliases there line for line and saves the old file as `config-before-3.3.0.yml`. `/cgc reload` reads both files, and a mistake in either changes nothing. Upgrades bring the explanations in `groups.yml` up to date (keeping `groups-before-<version>.yml`) and never change the groups. Groups put back into `config.yml` are ignored with a warning, and a deleted `groups.yml` comes back with the built-in groups. See [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md#groups-have-their-own-file-330).
  - **Going back to 3.2.0 or older:** those versions don't read `groups.yml`. They put the built-in groups back into `config.yml`, so golems sort by those, not yours. To keep yours, copy them from `groups.yml` into `config.yml` first. When 3.3.0 starts again it uses `groups.yml` and warns about the copy in `config.yml`, which you can delete.
- `/cgc settings` (admins and the console) lists the settings in `config.yml` that differ from this version's defaults, names that aren't settings (with the nearest real one), settings no longer used or missing from the file, and problems reported when `config.yml` was last loaded. `/cgc settings all` lists every setting, and `/cgc settings <setting>` shows one with its explanation.
- `/cgc groups` (admins and the console) compares the item groups in `groups.yml` with this version's built-in ones. Upgrading never changes your groups, so a server keeps the ones it started with. It lists problems, items you put in more than one group, built-in groups you don't have, built-in groups with other items, and your own groups. `/cgc groups <group>` shows one group, and `/cgc groups item <item>` shows which groups an item is in.
- [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md) lists every built-in group with its sign label and items, what changed in the built-in groups in each release, and exactly what an upgrade does to your groups.
- The console now also reports a group entry that matches no item, such as a `*` pattern with a typo.
- Golems keep out of cauldrons (`avoid-cauldrons`, on by default). A copper golem never steps into or onto a cauldron holding lava, water or powder snow. Before, a golem that slipped or was pushed fell into a lava cauldron and burnt to death, and golems walked across water and powder snow cauldrons set into the floor and dropped in. A golem turned back from one is walked around it, one falling into one is set down beside it, and one that touches a lava cauldron anyway isn't hurt or set alight. Golems on a lead or riding something are left alone. Upgrading adds the setting.
- Empty buckets golems pick up for sorting, from an `[Overflow]` chest or a copper chest, are refilled at a lava cauldron and put in a `[Fuel]` container, as the empty buckets golems take out of furnaces always were. It needs a lava cauldron in range and a `[Fuel]` container with room; without them, buckets are sorted as before.
- Golems put enchanted books in order when they tidy a chest (`tidy-chests`): A to Z by enchantment, then by level, lowest first. Before, books stayed in the order they arrived. Other enchanted items keep their order.
- Sign labels can name an enchantment, so each enchantment gets its own chest: `[Mending]`, `[Efficiency]`, `[Fire Protection]`. A golem takes an enchanted book to the chest for its first enchantment A to Z. Such a label beats `[books]`, `[Enchanted Book]` and a framed enchanted book.
  - **Names:** `books`, `book`, `bks` or `bk` may follow the name (`[Efficiency bks]`). The four names too wide for a sign line have short forms (`[Bane]`, `[Binding]`, `[Vanishing]`, `[Projectile]`), and `[Curse]` takes both curses.
  - **Lists:** `[Books: Mending, Aqua, Silk, Bane]` names several (`Book:`, `Bks:` and `Bk:` work too), carried on over the sign's lines if need be, each line ending after a comma. A list also takes names by their start and A-to-Z ranges: `[Bk: A*, Fi*, C-H, So*-U]`. An entry that is not an enchantment is skipped, and `/cgc check` names it.
  - **Which wins:** the label covering fewer enchantments, so `[Bk: Protection]` beats `[Bk: P*]`, and that beats `[Bk: A-Z]`, a safe catch-all that keeps books out of `[Overflow]`. Equal labels: the nearest chest.
  - **Limits:** `[Only ...]` filters on copper chests can't name an enchantment, and `/cgc find` doesn't search by enchantment.
- Golems sit on cushions (`sit-on-cushions`, on by default). A copper golem that has had nothing to do for 20 seconds walks to a free cushion within 8 blocks and sits on it. It gets up as soon as there's work. Greetings come first. Golems have no sitting pose, so a seated golem stands on the cushion. The status label and `/cgc golems` say `sitting on a cushion`. Upgrading adds the setting.
- Anonymous usage statistics go to [bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857), the standard server data bStats collects plus two charts of this plugin's own: `golems` (how many copper golems the plugin looks after, as a range) and `features` (which of furnace feeding, reach above vanilla, greetings, cushions and avoiding cauldrons are on). No player names, UUIDs, coordinates, chest contents or config text are sent. To opt out, set `enabled: false` in `plugins/bStats/config.yml` and restart. There's no setting for it in this plugin's `config.yml`.

### Changed
- New built-in `resin` group with all 8 resin items, so a `[resin]` chest gets them all. The resin brick item moved there from `materials`. On an existing server add the group to `groups.yml` yourself and take `RESIN_BRICK` out of `materials` (see [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)), then run `/cgc reload`.
- New built-in `fish` group (raw and cooked cod and salmon, tropical fish, pufferfish), so fish can have their own `[fish]` chest. They stay in `food` too: `[fish]` beats `[food]`, and without a `[fish]` chest fish still go to `[food]`. Fish buckets stay in `buckets`. On an existing server add the group to `groups.yml` yourself (see [GROUPS.md](https://github.com/mhardin18/copperGolemClerk/blob/main/GROUPS.md)), then run `/cgc reload`.
- The nether brick item is in the built-in `nether` group now, with the nether brick blocks (it was in `materials`). Golems took it to a `[materials]` chest, never to a `[nether]` one. On an existing server move `NETHER_BRICK` from `materials` to `nether` in `groups.yml` yourself and run `/cgc reload`; `/cgc groups` shows the difference.
- Greetings stay out of the way of work. A copper golem only goes to say hello to an iron or snow golem within 2 blocks up or down (was 4) that it can walk close enough to reach. It never goes anywhere it couldn't walk back to work from, and a visit ends as soon as there's no way back to its copper chest or furnace.
- `fetchers-per-overflow-chest` now defaults to 4 (was 2), and 0 means no limit. With a limit of 2, three golems and one overflow chest full of different items left one golem idle. Upgrading updates the setting's explanation but keeps your value: change 2 to 4 yourself to use the new default.
- Less server time per golem: checks that cost little now come before ones that read every container in range. Nothing golems do is meant to change, apart from these notes.
  - Idle golems look for something to do a few at a time, spread over 5 seconds, so a golem may wait up to 5 seconds longer for its first check.
  - With no labelled furnace in range, an idle golem no longer searches for fuel or items to cook.
  - A seated golem may take up to 2 seconds to get up for sorting.
  - A golem holding an item for a furnace, or for a chest too high for vanilla, may set off for it even if the only chest near is a `[No Golems]` one. It still never uses that chest.
  - When no chest qualifies for an item, a chest too high for vanilla that is blocked or otherwise ruled out is now refused. Before, the golem could be let through to it.

### Fixed
- Tab completion for `/cgc find <item>` and `/cgc groups item <item>` failed with an error instead of suggesting names.
- An idle golem turned back from a cauldron (`avoid-cauldrons`) could hover at it forever, for example at a dripstone lava farm with the cauldrons sunk into the floor. It now keeps its wandering away from that cauldron for 30 seconds.
- A golem on its way to say hello could give up as it stepped down a block, and a visit could end with "couldn't get back to its work" even with the way back right there. Both are fixed.
- Empty buckets were put into any `[Fuel]` container to wait for a lava cauldron, including one that feeds a furnace through a hopper, so they never waited for the cauldron. Empty buckets now skip those containers.
- Golems didn't look as if they used a chest when the plugin moved the items for them (chests above vanilla's reach or past its range, fetching from `[Overflow]`, putting an item back in a copper chest, and furnaces and `[Fuel]` or `[Furnace Supply]` containers). The golem now turns to the chest and reaches in, with vanilla's animation.
- A chest lid could stay open while a golem that had just used the chest left to greet an iron or snow golem. Golems now wait until the lid closes before going to say hello.

## 3.2.0 (2026-11-10)

### New
- Groups can have other names. Add them under `group-aliases` in `config.yml`, as `alias: group` (for example `mechanisms: redstone`) or `alias: [group, group]`. A sign, `[Only ...]` filter or `/cgc find` with an alias means that group. A group's own name always wins, and the console warns about aliases it can't use. Empty by default. Upgrading adds `group-aliases: {}`.
- `/cgc find <item> [radius]` and `/cgc golems [radius]` take an optional search radius. From the console, use `/cgc find <item> <x> <y> <z> [world] [radius]` and `/cgc golems <x> <y> <z> [world] [radius]`.
  - `/cgc find birch log 50` looks 50 blocks around you. It searches loaded chunks only, and says how many chunks in range weren't loaded.
  - `/cgc golems 50` lists the golems within 50 blocks, nearest first.
  - A number that ends an item's name is part of it. `/cgc find music disc 13` is the disc. `/cgc find music disc 13 50` is the disc within 50 blocks.
  - Without a radius, both work as before.
- `find-max-radius` (default 64, 1 to 128) is the most a player can ask `/cgc find` for. A larger number is cut down to it, with a note. It never counts as less than `find-radius`. Ops (`coppergolemclerk.allclaims`) and the console aren't limited. `/cgc golems` isn't limited either.
- `/cgc check` and `/cgc label` now say when golems would take an item to a more specific chest. The rule is unchanged: the sign label covering the fewest items wins, so `[ingots and gems]` beats `[*copper*]` for a copper ingot. Now the commands tell you.
  - `/cgc check` with an item in hand says which chest wins, where it is, and to add `[copper ingot]` to this chest's sign to keep the item here.
  - `/cgc label`, and the label advice at the end of `/cgc check`, list the items in the chest that go to a more specific chest, 5 lines at most, then "... and N more".

### Changed
- Golems take finished items out of furnaces before they go back to sorting. Before, a golem sorted every copper chest first, so cooked items sat in the furnace while there was sorting to do. This counts toward `furnace-jobs-before-sorting`, so a busy copper chest still gets sorted. `furnace-take-out-at` still decides when a furnace is worth a trip.
- A golem's home is now the last place it got work from, not only the last copper chest it took from. Lost-golem rescue uses it.
  - A golem is lost when no work place (copper chest, furnace, smoker, blast furnace, `[Overflow]`, `[Fuel]` or `[Furnace Supply]` container) is in its range and its home is more than 40 blocks away (12 up or down). Alerts name the home ("its furnace", "its [Overflow] chest").
  - If the home stops being a work place (broken, sign removed), the golem forgets it.
  - A golem with no home takes the nearest work place in its range as home. With none in range it walks to the nearest one within 64 blocks. With none within 64 blocks it's left alone, like vanilla, until there is one.
- Greeting visits stay near the golem's work. An idle copper golem only visits an iron or snow golem within 16 blocks of its home, else of its nearest copper chest or furnace, else of where it stands. It turns back if it gets more than 20 blocks from there, and gives up if it can't get within reach in 20 seconds. A visit that ends without a hello walks the golem back to its copper chest or furnace, and work turning up ends a visit at once.
- Golems now open a chest, barrel or shulker box lid briefly whenever the plugin moves items for them: fetching from an `[Overflow]` chest, taking from or putting into a `[Fuel]` or `[Furnace Supply]` container, putting an item with no home back in its copper chest, and taking more from a copper chest for `carry-amount`. Before, the items just moved with a pickup sound and the lid stayed shut.
- Default groups cleaned up:
  - `decorations` is split into `signs`, `banners` (and banner patterns), `pottery` (sherds and the decorated pot) and `beds`.
  - `decorations` keeps shelves, cushions, copper golem statues, item frames, the painting, armor stand, bookshelves and the flower pot.
  - Mob heads and skulls moved to `rare-items`.
  - `utility-blocks` is merged into `workstations`.
  - Cherry leaves, flowering azalea leaves and the mangrove propagule moved from `flowers` to `foliage`.
  - The chorus flower moved from `flowers` to `end`.
  - The name tag moved from `tools` to `animal-gear`.
  - `stone` (81 items) is split into `stone`, `deepslate` and `tuff`, so each fits in a double chest.
  - A `[deepslate]` sign now means the deepslate group without the deepslate ores. Before, it took every item with deepslate in its name.
  - Creative-only items are in no group now: budding amethyst, infested cobblestone and mossy stone bricks, the command block minecart, the knowledge book, and the copper, iron and snow golem spawn eggs.
  - Existing servers keep their groups. Upgrading doesn't rewrite `groups:`, so copy the new ones from the default `config.yml` if you want them.
  - `[utility blocks]` still works on a fresh config (it finds `workstations`). `[workstations]` works on an older config.

### Fixed
- Golems leave a furnace's output alone when a hopper minecart is under it, as they already did for a hopper.

## 3.1.0 (2026-11-05)

### New
- Golems tend furnaces before they sort. Before, they tended furnaces only when there was nothing to sort. An idle golem now picks its next job in this order:
  - **1.** Furnace upkeep: empty furnaces that stopped because their output is full, take out empty lava buckets, bring fuel, and bring items to cook from a `[Furnace Supply]`.
  - **2.** Sort the copper chests.
  - **3.** Take finished items out of furnaces.
  - **4.** Re-sort the `[Overflow]` chests.

  While a copper chest has items, `furnace-jobs-before-sorting` (default 3) sets how many furnace jobs in a row a golem does before it sorts once. Set it to 0 to go back to the old order.
- A sign label too wide for one line can carry on to the next. Leave the `[` open and close it with `]` on a later line: `[Only light` / `sources]` is `[Only light sources]`. Before, a label had to fit on one line, so some group names and most `[Only <group>]` filters couldn't be written. `/cgc check` points out a label that's never closed.
- `/cgc check` on a chest now ends with sign-label advice, the same as `/cgc label`. `/cgc label` on a labelled chest now also suggests a label for what its label doesn't cover.
- `search-distance` (default 32, vanilla's range, up to 128) sets how far golems look for chests, copper chests, `[Overflow]` chests and furnaces, in blocks each way sideways. Above 32, the plugin walks golems to chests vanilla golems can't see and moves the items for them.
- `claim-blocks-per-extra-golem` (default 0, off) gives bigger claims more golems. A claim gets one more golem than `max-golems-per-claim` for every this many claim blocks. For example, with `max-golems-per-claim` at 5 and this setting at 2500, a 9x9 claim gets 5 golems and a 100x100 claim gets 9.

### Changed
- `/cgc check` on an `[Overflow]` chest now points to `/cgc overflow`. The range in the messages and help of `/cgc overflow` and `/cgc storage` now follows `search-distance` instead of always saying 32 blocks.
- Four default groups have shorter names, so their sign labels fit on one line: `smithing-templates` is now `templates`, `crafting-materials` is now `materials`, `saplings-and-leaves` is now `foliage`, and `concrete-and-terracotta` is split into `concrete` and `terracotta`.
  - Old and new names both work on signs, whichever your `config.yml` has. Upgrading doesn't change your `groups:`, so `[foliage]` finds an older config's `saplings-and-leaves`, and `[concrete and terracotta]` finds both new groups.
  - Concrete and terracotta no longer count as one group when golems match a chest by its contents.
  - A `[Terracotta]` sign now takes glazed terracotta too. Before, it took plain and dyed only.
  - `/cgc label` and `/cgc overflow` suggest the short name on an older config when there is one.
- Walks the plugin sends golems on (to furnaces, supplies, far or high chests, overflow chests) no longer stop at a fixed 30 seconds or so. A golem gives up when it has gone 10 seconds without getting a block closer, so stuck golems move on sooner and slow ones still get there. A time limit that grows with `search-distance` ends any walk that never arrives.
- How long a golem keeps trying to deliver an item now comes from the walk, not a setting. A bigger `search-distance` gets longer steps automatically, and an item with no home in range is put back after about 30 seconds, not after two minutes. `matching-chest-timeout-seconds` is gone. It's removed from `config.yml` on upgrade, and the console says why.
- Adding or changing a sign or item frame label clears the "no home" marks on chests within `search-distance`. Golems try those items again straight away, not after `homeless-retry-minutes`.
- `max-golems-outside-claims` is gone, and golems on unclaimed land are no longer limited. One player's golems could leave another player's golems sorting like vanilla, with no explanation. The setting is removed from `config.yml` on upgrade, and the console says why. `max-golems-per-claim` is unchanged.

### Fixed
- Golems look for lava cauldrons as far out as for furnaces and chests: `search-distance` sideways and 8 blocks up or down. Before, it was always 16 sideways and 4 up or down. A cauldron you place is used within 5 seconds.
- A golem on a furnace job no longer has its item put back in a copper chest partway through a long walk, such as an empty bucket heading for a far cauldron.
- Golems on furnace jobs no longer use a furnace, `[Fuel]`, `[Furnace Supply]` or cauldron through a wall or floor. Now they have to stand beside the block with open space to it, as for chests.
- With `deliver-reach` above 3, golems now feed furnaces (and use `[Fuel]` and `[Furnace Supply]` containers) in rows 4 to 6. Before, they walked to the foot of the stack and gave up.
- With `furnace-jobs-before-sorting` low (especially 1) and a copper chest that keeps getting items, golems stopped tending furnaces almost entirely. This is fixed.
- A golem that goes over `max-golems-per-claim` now loses the plugin's path settings straight away (the longer paths for `search-distance`, and `avoid-trapdoors`). It gets them back when it's under the limit again. Before, this waited for the next reload or for the golem's chunk to load again.
- A golem walking to an `[Overflow]` chest now checks on the way that the item still has a home. If that chest filled up, was removed or was relabelled, the golem stops without taking anything, instead of carrying the items straight back.
- With `deliver-reach` or `take-reach` raised, the top row of a wall of chests built against a hillside or another wall never got its items. They went to `[Overflow]`. Now only a spot a golem can walk to counts, and the golem is sent there. `/cgc check` on such a chest now says golems can't walk to the spot level with it, and how many rows up it is from the floor they use.

## 3.0.0 (2026-11-02)

"The Furnaces Are Alive." Golems now run your furnaces: feeding, fueling and emptying them. Your `config.yml` is also kept up to date with every new setting and its explanation when you upgrade.

### New
- Upgrading brings your `config.yml` up to date. At startup, any setting the new version has that your file doesn't is added, with its default and its comment, in the same place as in a fresh config. The comment above every setting you already have is replaced with the new explanation.
  - Your values are never changed, and a note at the end of a setting's line stays.
  - The old file is kept as `config-before-<version>.yml`. The console lists what was added and which explanations changed.
  - A `config.yml` with a YAML error is left alone. One that can't be written gets a clear console warning, and new settings use their defaults.
- Golems run your furnaces (`furnace-feeding`, on by default). Label a furnace, smoker or blast furnace like a chest (`[raw iron]`) and golems keep it going.
  - Items to cook come only from `[Furnace Supply]` containers. Each load is split between labelled furnaces that take it.
  - Golems take only as much as the furnaces have room for. They top a furnace up once it's running low (`furnace-refill-below`, default 16).
  - A load goes to at most 2 furnaces, in shares of at least 8 (`furnace-split-min`), emptiest furnaces first.
  - If a furnace filled up in the meantime, the golem waits for room (`furnace-wait-seconds`, default 20). Anything left over goes back in the supply instead of being sorted away.
  - Fuel comes only from `[Fuel]` (or `[Fuels]`) containers (`furnace-fuel`). The default order is charcoal, coal, then lava buckets.
  - Lava buckets are used only for a furnace with a backlog of 100 or more items (`furnace-lava-min-items`), and only if another fuel is there.
  - Empty buckets are refilled at a lava cauldron. If dripping lava refills the cauldron, empty buckets wait in a `[Fuel]` container until it's full. An idle golem then fills one and puts it back.
  - Golems bring enough fuel for what's waiting plus 16 more items (`furnace-fuel-ahead`). Fuel a golem couldn't put in goes back to a `[Fuel]` container.
  - Golems take out finished items once 8 are ready (`furnace-take-out-at`) or the furnace has stopped. They sort what they take out, unless a hopper under the furnace collects it or nothing in range would take it.
  - A chest on a hopper that leads into a furnace (a hand-built smelter) is never used for sorting.
  - With GriefPrevention, golems use only furnaces and containers in their copper chest's claim, or where its owner has container trust (`furnace-trusted-claims`).
  - `/cgc check` on a furnace explains what golems will do and why.
  - Sign spellings, in any case: `[Fuel]`, `[Fuels]`, `[Furnace Supply]`, `[Furnace Supplies]`, `[Furnaces Supply]`. The words may be joined by a dash or underscore, such as `[Furnace-Supply]`.
- Overflow chests that a hopper fills (a smelter's output chest) are emptied less often. Golems fetch an item only once 8 of it have built up (`overflow-fetch-min`) or it has waited 2 minutes (`overflow-fetch-wait-seconds`). Before, they walked over for every ingot. Overflow chests no hopper feeds are still emptied right away. `/cgc overflow` says when a hopper fills the chest.
- Every setting in `config.yml` now has its own explanation right above it. A setting added on upgrade always comes with its comment.
- `/cgc label` suggests a sign label for the chest you're looking at, from what's in it. On a labelled chest it says whether everything matches. It only suggests, and you place the sign. Players get suggestions for containers they could open (`coppergolemclerk.label`, everyone by default).
- `/cgc storage` shows how full the storage around you is, by label (or by contents for unlabelled chests), fullest first. Full and nearly full chests are flagged. It also lists `[Overflow]` chests, empty chests left, and items waiting in copper chests. Players see only containers they could open (`coppergolemclerk.storage`, everyone by default).

### Changed
- Golems fetching from an `[Overflow]` chest take up to `carry-amount` of an item across several stacks. They used to take only the first stack: 3 ingots from a chest holding 3 + 5.
- `[*]` on a chest is picked before `[Overflow]`.

### Fixed
- `max-golems-per-claim` is now counted for each claim on its own, as documented. It used to add up all the claims of one owner. Admin claims now have their own limit too.
- `/cgc golems` no longer lists a golem as "not loaded" when it was killed just before its chunk unloaded. It used to stay in the list for 30 days.
