# Changelog

All versions are for **Paper 26.3** (Java 25). Version 2.6.0 and later need Paper 26.3 build 190 or newer. Versions before 2.0 were called SmartCopperGolems.

To upgrade, replace the old `SmartCopperGolems-*.jar` in `plugins/` with the new one and restart. Your `config.yml` is kept. From 3.0.0 on, settings new in a version are added to it at startup, with their explanations, and the explanations of the settings you have are updated. Before 3.0.0, new settings used their defaults until you added them.

Changes to the developer tools in `tools/` (tests and scripts that aren't part of the plugin) are in [tools/CHANGELOG.md](tools/CHANGELOG.md).

## 3.5.0 (not released yet)

### New
- `/cgc getmanual` gives the player a written book, the "Copper Golem Manual", that explains how to set up sorting: getting started, how far golems go, which chest they pick, sign labels, item frames, furnaces, chests they skip and the commands. Its contents page is clickable. It is written from the server's settings and the commands that player may use, so it doesn't explain features the server has turned off. Running it again brings the copy the player carries up to date instead of giving a second one, and with a full inventory the player is told to make room. Admins and the console can give it to an online player with `/cgc getmanual <player>`. Permission `coppergolemclerk.getmanual`, everyone by default. A book already handed out doesn't change when settings change: run the command again.
- `/cgc find` searches by enchantment. `/cgc find looting` lists the containers that hold enchanted books and gear (swords, tools, armour) with Looting, including inside shulker boxes. Any enchantment on a book counts, not only its first one (sign labels go by the first). Before, it looked for an item named looting and always said there was none, even with the book in a chest next to you.
  - Each line names what was found with its level, books first, up to 4 kinds: `2 in chest at 10, 64, 5 (...): book (Looting III), diamond sword (Looting I)`.
  - One level: `/cgc find looting_3` or `/cgc find looting iii`. A separate number is still the distance: `/cgc find looting 3` looks within 3 blocks, and the reply then says how to ask for the level.
  - `/cgc find mending books` leaves out gear. Names are the same as on signs: short forms such as `bane`, and lists such as `books: mending, aqua`.
  - A group or item comes first if a word is both.
  - Tab completion offers enchantment names, and levels after `looting_`.

### Changed
- Golems don't tidy a chest that sits on a jukebox (`tidy-chests`). From Paper 26.4 the jukebox plays that chest's discs slot by slot, and tidying would reorder the playlist. It applies to the blocks in the game's `jukebox_containers` tag and not to double chests, which can't be a playlist. Nothing changes on Paper 26.3.
- The plugin is built against the Paper 26.4.1 API (build 91, beta), and the unit tests run on Paper 26.3 build 279. It still compiles against Paper 26.3 build 190, the oldest build that can work.
- Built with Gradle 9.9.4 (was 9.8.2). The Gradle wrapper now checks the download's checksum, and the build no longer reads the project while processing resources, which Gradle 10 won't allow.
- The README and the Hangar and Modrinth page now say which Paper versions each release supports: the newest three, and within each only its newest build is supported and tested in game (26.3 build 279 for 3.5.0). The policy states which build was newest at each release. Older builds and versions are only compiled against (down to 26.3 build 190), until one no longer compiles.
- The plugin does less work per tick; golems behave the same.
  - Copper golems are kept in one shared list that follows them in and out of worlds (re-read from the worlds every 30 seconds). Before, about ten timers asked Paper for them, about 14 times a second per world, and each time Paper went through every entity in the world, even with no golems.
  - A golem that picks up an item looks at the chests in range once, not twice in a row.
  - A search only looks at chunks within `search-distance`: 25 instead of 49 at the default 32, 289 instead of 361 at 128.
  - All `furnace-fuel` items are looked for in one pass over the containers in range, and what the [Furnace Supply] containers hold is counted once per check instead of once per furnace.
  - Searches that only ask whether there is a container no longer sort them by distance, and sorting itself is cheaper.
- Documentation corrected and completed. The README and `config.yml` give the allowed range of more settings, the descriptions of `coppergolemclerk.stats` and `coppergolemclerk.admin` are more complete, `/cgc help stats` says "the last 7 days" instead of "this week", and the `config.yml` explanation of which chest wins matches what golems do.
- 26 new unit tests cover claims around furnaces and `/cgc golems`, returning items to chests that are full, locked or closed to golems, settings files that can't be read or written, and explosions; two checks that could never fail were repaired.

### Fixed
- Golems that wandered up or down a few floors from their copper chest were never rescued (`rescue-lost-golems`). Golems see chests only up to 8 blocks above or below them, but the rescue started only when a golem was more than 12 blocks up or down from its home. A golem 9 to 12 blocks above or below its chest neither saw it nor was rescued, so in tall buildings idle golems that wandered up the stairs collected on such a floor and stayed.
  - A golem more than 8 blocks up or down from its home, with no work place in range, now counts as lost after 10 seconds. Sideways is unchanged: more than 40 blocks.
  - A golem carrying something, and no more than 12 up or down, gets 2 minutes, so that a delivery to a higher chest isn't cut short.
  - A golem being walked back is no longer let go as soon as its chest is in range. It is walked until it is within 4 blocks of its home's height (unless it's carrying something, or it gets no closer), so it doesn't wander straight back up.
  - Unchanged: a golem with no home looks for work up to 64 blocks sideways and 12 up or down. A golem with no walkable way back (say, at the bottom of a shaft) still can't get back, and its owner gets an alert.
- One tick was about 55 ms long every 5 seconds or so on servers with cauldrons in many chunks. With golems that feed furnaces or `avoid-cauldrons`, the plugin looks for cauldrons around golems and reads that list again every 5 seconds. It read every chunk that has (or once had) a cauldron from the bottom of the world to the top, all in one tick. Now only the 16-block layers golems can look at (8 blocks up or down) are read, and a layer is read when a golem near it first asks. Golems behave the same. 3 new unit tests cover it.
- Claims of other players are now respected when GriefPrevention is installed but the plugin can't read its claims (for example after a GriefPrevention update changes how it works). Nothing changes while GriefPrevention works normally.
  - Furnace-feeding golems treated all land as one claim, so they could use furnaces and [Fuel] or [Furnace Supply] containers in other people's claims. They now leave furnaces alone until claims can be read again, and the console warning says so.
  - A single failed claim lookup counted as unclaimed land. With `find-outside-own-claims: true`, a player's `/cgc find`, and commands such as `/cgc check`, could show a container in someone else's claim. It is now hidden.

## 3.4.2 (2026-12-24)

Bug fixes and small improvements: no new settings or commands. Upgrading is recommended for every server, especially for the fixes for golems stuck at a cauldron, items counted twice (or not at all) in `/cgc stats`, and golems that Paper pauses far from players not doing their jobs.

### New
- `/cgc check` on a furnace, smoker or blast furnace starts with a red line when its input slot holds something that kind of furnace can't cook, such as cooked chicken a hopper pushed in. It does this for unlabelled furnaces too, and with furnace feeding off. That item never cooks, so it blocks the furnace for good: hoppers and golems never take items out of the input slot.
- `/cgc check` with an item in your hand, not looking at a chest, now says where golems would take it. Before, it showed only the item's groups, such as `building`, and a group alone doesn't say where an item goes: a label or a more specific chest wins. A second line names the chest golems sorting where you stand would take it to, with its distance and why, for example `label matches [Ladders]`. When several chests tie, it says "or one of N more that tie". If no chest in range takes it, it says golems would take it back to where they found it, or keep holding it with `return-unsortable-items` off. Chests in claims you can't see into are shown as hidden, as in `/cgc route`. A hint points to `/cgc route` for the full picture.

### Changed
- With `debug: true`, an idle golem's furnace scan logs once per furnace and item when the input slot holds an item that kind of furnace can't cook. It covers labelled furnaces and furnaces a hopper, dropper or crafter feeds. It logs again only if the item changes, or if it's cleared and comes back.
- With `debug: true`, the line "COPPER_GOLEM carrying X may target CHEST at x,y,z: false (...)" is logged at most once a minute per golem, item, chest and reason, with " (N more like it since it was last logged)" added when some were held back. Lines with `true` are logged every time. Before, these lines were about 95% of the debug output on a busy server (11,000 to 13,000 lines a day).
- With `debug: true`, the log says when a chest lid a golem opened stays open over 20 seconds, with what the golem was doing when it opened it and what it's doing now, and how long the lid stayed open once it closes. It also says when a plugin job sends a golem off while a chest it opened is still open, with the code that sent it. These lines start with "Lid watch:".
- With `debug: true`, the lid watch also reports a lid that vanilla raises again for a golem that comes back in range, and names the golems near a stuck lid with their distance and what they're doing.
- Full-chest alerts (`full-chest-alerts`) are sent only when the item has nowhere to go but `[Overflow]` (or back to its copper chest). While any chest that takes the item, by label, group or contents, has room, there is no alert, and a full `[Overflow]` chest is not reported for an item that has a home. Before, every full labelled chest sent its own alert on every delivery past `alert-cooldown-minutes`, even when another chest for the item had room.
  - When the item has no room left, one alert names all the full chests for it, for example "The [dirt] chests at A, B and C are all full: golems can't put dirt in them." More than 3 are shown as "A, B, C and 2 more".
  - The same set of chests is not repeated within `alert-cooldown-minutes`.
  - The "[Overflow] is N% full" alert (`overflow-alert-percent`) is unchanged. Each full chest still counts in the join summary.
- Locked chests in `/cgc route`, `/cgc overflow`, `/cgc check` and `/cgc find` are named to a player who has opened them with their key since the server started (opening one as a spectator doesn't count, because spectators can look into any locked chest), or when they're in a GriefPrevention claim the player owns. Before, every locked chest showed as "a chest you can't open (someone else's claim, or locked)", even to the player who locked it. Everyone else still sees that line. Container trust alone doesn't count for a locked chest.
- A dropper or a crafter pushing into a chest now counts as filling it, so it is a hopper-fed chest (`hopper-fed-chests`), like one a hopper fills. A smelter line (chest, hopper, furnace) is followed through droppers and through up to 2 containers between hoppers (chest, hopper, chest, hopper, furnace), so those chests are no longer sorted into. A longer line is treated as a storage line. Hopper minecarts are not followed, since they never push into a block.
- When the same version is released for two Minecraft versions (a backport, such as `v3.6.0-paper26.1` and `v3.6.0-paper26.3`), the update check offers the build for the newest Minecraft version the server runs. "Needs a newer server" names the build that needs the least newer server.
- Preparation for Paper 26.4, which isn't officially supported yet. The plugin is built against the Paper 26.4 API (build 71-alpha) and `avoid-trapdoors` recognises both names of the pathfinding types 26.4 renamed. Nothing changes on Paper 26.3 build 190 and later, which is still the only version this release is for.
- Preparation for Paper 26.4, which isn't officially supported yet: the built-in groups cover its new items, such as icicles, packed ice bricks, snow bricks, polished calcite and chiseled soulshale. Nothing changes on a Paper 26.3 server, where these items are skipped without warnings. Upgrading never changes your groups, so on an existing server add the new entries to `groups.yml` yourself (see [GROUPS.md](GROUPS.md)), then run `/cgc reload`; `/cgc groups` shows the differences.
- The `/cgc help` text and the permission descriptions now say that `/cgc find` and `/cgc check` include locked containers in your own claim or ones you've opened with the key, that `/cgc golems all` stops at 100 golems (its "...and N more" line now says "lists up to 100"), and that `coppergolemclerk.allclaims` also covers `label` and `storage`.

### Fixed
- **Chests above vanilla's reach**
  - With `deliver-reach` above 2, a golem whose walk to a high chest stalled could send its item to `[Overflow]` while the right chest had room. Its time for matching chests kept running during the walk. Now that time is held during the walk and between tries. A walk that is given up is tried again, 3 walks in all, 5 seconds apart, before the chest is skipped for a minute. After that the time runs on as before, so a chest no golem can reach still ends in `[Overflow]`, and nothing is held for good.
  - Another golem standing on the delivery spot is no longer counted as a stall. The golem heads for another free spot at the chest, or waits up to 30 seconds.
  - With `debug` on, the give-up line says where the golem stopped, whether another golem was on its spot, and which try it was ("try 2 of 3").
  - A golem on its way to a high chest, or one past vanilla's range, that a player takes on a lead or puts in a boat or minecart is let go at once. Before, the plugin kept steering it back toward the chest, so it pulled against the lead for about 10 seconds until the walk was given up, and the chest was then skipped as unreachable. Now the walk stops, the chest is not marked, and the golem sets off again once it is free. This was also so in 3.4.1.
- **Golems and cauldrons**
  - A golem is no longer stuck for good on an empty cauldron in a row of lava cauldrons under a low ledge. Vanilla kept pushing it toward the next lava cauldron and `avoid-cauldrons` kept turning it back. Now a golem's own path that ends on a filled cauldron's rim or in it is refused, and a golem turned back at a cauldron about 60 times in a row (around 3 seconds) without getting a block away is set down on the nearest open spot beside it. The plugin's own trips and paths to a container are not affected.
  - A golem set down off a cauldron (pinned on a rim, or falling into one) is only set down where it could walk to, never past a wall. With nowhere reachable, a falling golem is let fall in, as before.
  - A single empty bucket fetched from `[Overflow]` for a full lava cauldron no longer goes back to `[Overflow]` when no path to the cauldron is found just then, which kept it from being fetched again for `homeless-retry-minutes` (5 minutes). If lava drips into that cauldron (pointed dripstone), the bucket now waits in `[Fuel]`, as a second bucket would, and is fetched from there when the cauldron is full. With no dripstone it is sorted as before.
  - A golem beside a filled cauldron set into the floor is no longer pinned at the edge. Before, when another golem or a mob nudged it toward the cauldron, or its own path cut the corner, every step toward the cauldron was cancelled whole. The golem could stay stuck and be set down on the block it was already on, again and again (52 times over up to 2 minutes on a real server). Now the part of the step that runs along the edge is kept, so the golem slides past. A golem pinned again within 30 seconds where it was set down is set down on a different block.
- **Carrying**
  - With `carry-amount` above or below 16, the top-up or trim uses the copper chest the golem actually opened, not the nearest one. If that can't be told (no open seen and more than one copper chest within 2 blocks, a double chest counting once), the load is left as vanilla gave it (16), and `debug` says so.
- **Chest lids**
  - A chest lid the plugin opened is closed when the plugin stops or reloads within its 2 seconds. Before, it stayed open for good.
  - A chest lid a golem left up after its use of the chest was cut short now closes within about 5 seconds. Before, it stayed up while the golem stood nearby and opened again whenever the golem came back.
- **Config files**
  - `config.yml` and `groups.yml` are never left cut short by a failed write, such as a full disk. If the server's account owns the file, it is replaced whole. If another account owns it, it is written in place, keeping the owner. If that write fails, the full copy replaces it and a warning says the file now belongs to the server's account.
  - A `config.yml` or `groups.yml` that is a symbolic link (one file shared by several servers, say) stays a link: the file it points to is written. A `config.yml` that can't be replaced, such as one mounted on its own into a container, is written in place, as in 3.4.1.
- **`/cgc config` and words that look like numbers or dates**
  - A word YAML reads as a number or a date was written bare and came back changed: `/cgc config disabled-worlds 007` stored the world as 7, `0x1f` as 31, `1_000` as 1000, `1:30` as 90, and `2026-12-20` became a date that `disabled-worlds` dropped without a warning. Such a word is now written in quotes, so it stays the text that was typed. Other words are still written bare. This was so in 3.4.x as well.
- **Stats**
  - When a golem sorted items into a chest that only had room for some of them, `/cgc stats` (and the summary players get on joining) counted the whole stack the golem was holding. Vanilla only puts in what fits, and the golem carries the rest on to another chest, where it was counted again, so those items were counted twice. A chest with no room at all still counted the whole stack. Now only the items that actually go in are counted.
  - Each delivery is counted once, whatever the timing. Paper reports a delivery twice: when the golem arrives and when the items go in. The plugin ignored the second report only within 10 seconds. With no player near, Paper pauses golems, and the second report can come 25 to 60 seconds later, so that delivery was counted twice. And a quick golem back at the same chest with its next load within 10 seconds wasn't counted at all. Now each load is counted once.
- **The join summary after a server crash**
  - After a crash (no clean stop), a player who was online saw a join summary that also counted everything golems sorted during the session the crash cut short: it counted from their quit before that session. The stats save every 5 minutes now notes everyone online, so after a crash the summary counts from the last save.
- **Empty buckets sent back to [Overflow]**
  - If a golem was stepping up or down a block at the moment it chose where to take items it carried (empty buckets for a [Fuel] chest, or items from a [Furnace Supply] for a furnace), the plugin found no way there, because Minecraft plans no path for a golem in the air. The items were then sorted like anything else: empty buckets went back into [Overflow], and weren't fetched again for a few minutes. The plugin now waits for the golem to land and asks again.
- **A [Fuel] container a golem can't get to**
  - A golem that couldn't get to a `[Fuel]` container in time (a crowded spot, say) gave up after one walk, and the item was sorted like anything else. For a lava bucket the golem had just filled, that usually meant `[Overflow]`, and nothing takes fuel from there back to `[Fuel]`. Now the golem tries up to 3 times, 5 seconds apart, going to another `[Fuel]` container if there is one, and only then is the item sorted.
  - Golems always used the nearest `[Fuel]` container, both to take fuel from and to put fuel, lava buckets or empty buckets into, even when they couldn't get to it. If the nearest one was walled off, a farther one was never used: furnaces got no fuel, and empty buckets meant to wait in `[Fuel]` were sorted into `[Overflow]`. If a golem couldn't get to it in time (a crowded spot, say), it tried the same one again and again before any other furnace work, so furnaces weren't loaded or emptied. Now a golem passes over a `[Fuel]` container it just failed to reach, uses the next nearest, and gets on with the other furnace work.
- **Golems that Paper pauses far from players**
  - With no player within about 32 blocks, Paper pauses an idle golem and runs it only about 5 seconds a minute, but the plugin's timers kept running. A paused golem sent to fetch from `[Overflow]`, or on a furnace job, was given up on after 10 seconds without having moved and tried again about a minute later, again while paused. In a test it was sent 6 times in 6 minutes and never moved, so items that turned up while it slept stayed where they were until a player came near. Now timers only run while the golem is running, and jobs are only given to golems that are awake, so a paused golem starts the job in its next waking spell. A paused walk is still dropped after about 5 extra minutes.
  - A golem carrying something could run out of search time while paused and put the item back too early. It no longer does.
  - A lost golem paused on its way home could set off a false "can't find a way back" alert. It no longer does.
- **Copper chests a golem can't reach or open**
  - An idle golem fetches from `[Overflow]` only when there is nothing to take from any copper chest in range. A copper chest with items counted even when the golem couldn't get to it (walled off, on another floor with no way there, in a neighbour's closed base) or couldn't open it (locked, covered by a block, waterlogged). Golems near one never fetched from `[Overflow]` at all. With `take-reach` or `search-distance` raised, one high or far copper chest they couldn't walk to also kept them from the other high or far ones. Now only copper chests a golem can open and walk to count. The answer is remembered for 30 seconds if there is a way and 1 minute if there isn't (2 minutes after a golem set off and found no way), so after you open a way it can take that long for golems to notice.

## 3.4.1 (2026-12-13)

Bug fixes only: no new settings or commands. Upgrading is recommended for every server, especially for the fix for a sign with several stars in a row that could stall the server, and the fix that stops `/cgc route`, `/cgc overflow` and `/cgc check` from showing chests in other players' claims.

### Fixed
- **Commands and reports**
  - `/cgc golems all` (admins) no longer errors when a remembered golem's world isn't loaded.
  - `/cgc route`, `/cgc overflow` and the "more specific chest" line in `/cgc check` no longer show chests in other players' claims, or locked ones, or their labels. They say "a chest you can't open (someone else's claim, or locked)". The console and `coppergolemclerk.allclaims` still see everything.
  - `/cgc route` refuses air as an item.
  - Distances read "1 block", "here" or "N blocks up/down". Before, they read "1 blocks" and "(1 blocks here)".
  - Coordinates without a world, from a command block or an entity, mean the sender's own world. Before, they always meant the first world.
  - A radius too big to be a whole number now means the largest radius. Before, it was refused with "must be a whole number of 1 or more". A player's `/cgc golems <big number>` no longer says only admins can give a position.
  - A player's `/cgc find` with a mistyped item no longer starts the 2-second cooldown.
  - A golem killed just before the server stops is no longer listed by `/cgc golems` as "last seen" for 30 days.
- **Sorting and labels**
  - Golems wait to tidy a double chest while a player has either half open, as they already did for single chests.
  - A label made only of dashes or underscores (`[-]`, `[_]`, `[---]`) matches nothing and is listed as ignored. Before, it made the chest a home for every item.
  - `/cgc label` and `/cgc check` no longer suggest "`[stone]` = just stone" when `[stone]` means the stone group. They suggest `[minecraft:stone]` for just that item, and never list the same label twice. The same applies to books, buckets, maps, rails, candles, shulker boxes and bundles.
  - A datapack enchantment whose key has double, leading or trailing underscores no longer causes an error near `[Books: ...]` chests.
  - A sign with several stars in a row (`[*******q]`) no longer stalls the server. It held the main thread for 20+ seconds, and any player who can place a sign could do it.
- **Furnaces, fuel and carrying**
  - A golem that can't reach a lava cauldron no longer fetches empty buckets for it over and over. Furnaces get fuel, items to cook and take-outs in the meantime. A golem already holding a bucket still waits and retries.
  - A golem doesn't take fuel for a furnace it can't reach. Fuel it fails to deliver goes back to `[Fuel]` instead of slowly filling `[Overflow]`.
  - Golems fetching from high or far copper chests take the sortable enchanted book, not a homeless one in front of it.
  - Golems never carry more than one stack of an item whose stack size was changed (`max_stack_size` component).
- **Reach**
  - No more delivering to or taking from a high chest through a floor, ceiling or wall corner.
  - A golem delivering to a high or far chest stops walking if it goes over `max-golems-per-claim`, or if its world is turned off.
  - Chests and golems at the edge of the loaded area no longer load neighbouring chunks on the main thread.
  - Hopper-fed `[Overflow]` chests at the same x, y, z in different worlds have separate waits. Long-unchecked waits are forgotten.
- **Golems**
  - A golem with no home no longer adopts, or walks to, a work place in another player's claim. It uses one only in the claim it stands in, or in unclaimed land if it's unclaimed.
  - A golem is only reported stuck if it can reach neither its home nor the nearest copper chest. The alert names its home.
  - A home that's broken or unlabelled mid-walk stops the walk quietly, with no false alert and no teleport.
  - A home in a deleted world is forgotten without the "different world" alert every 5 minutes. A home in a world that's only unloaded is kept.
  - With `lost-golem-teleport-home`, a golem that was leashed or put in a vehicle meanwhile isn't teleported. "Teleported" is only said when it worked, and a golem is never put into a block.
  - A golem that unloads or teleports during a chest gesture no longer freezes for good. Golems left paused by a crash in chunks loaded at startup start moving again.
  - A golem falling into a filled cauldron with nowhere to land drops in after a second (unharmed in lava), instead of hanging in the air. The move listener turns off again when a held golem dies or unloads.
  - A golem walking back after a greeting stops if it's switched to vanilla, goes over the claim limit, or `greet-other-golems` is turned off.
  - A golem the plugin sat on a cushion stands up when its chunk unloads and sits again later, so removing the plugin can't leave golems seated for good.
- **Update checks and alerts**
  - A failed update check (GitHub down or rate-limited) no longer forgets a newer release already found, so admins joining are still told. `/cgc version` says the last check failed and shows the one before.
  - "Couldn't check for updates" always gives the real reason; it could say "null" when two checks overlapped.
  - `/cgc version` followed by a stop or reload during the check no longer throws an error into the log.
  - Alerts queued for an offline claim owner aren't lost if they log off within 2 seconds of joining. They come on their next join.
- **Config**
  - A list setting written as one value (`disabled-worlds: world_nether`, `furnace-fuel: coal`, `destination-containers: barrel`, or a group with one entry) counts as a list of one. Before, it was ignored.
  - With a `config.yml` not saved as UTF-8, a deleted `groups.yml` is recreated again. `/cgc config`, the settings upgrade and the groups move leave the file alone and say how to fix it.
  - A `config.yml` saved with a byte-order mark no longer gets its first setting added a second time on upgrade. The default then overrode the owner's value.
  - `/cgc config greet-cooldown-minutes 0.5` (and `alert-cooldown-minutes`) accepts decimals.
  - New warnings, shown in `/cgc settings` and refused by `/cgc config`: `homeless-retry-minutes` below 1, `overflow-alert-percent` outside 0-100, cooldowns below 0.1, and numbers too big for a whole number (4294967328 silently became 32).
  - `/cgc config` refuses `null`, and quotes values YAML would misread. `#any` was written as a comment and reported as "Set to null".
  - A huge `greet-cooldown-minutes` now means never greet again. It used to wrap around to no cooldown.
  - A value `/cgc config` refuses no longer logs a "using N" warning to the console. One line says it was refused.
- **Data files**
  - `stats.yml`, `golems.yml` and `golem-sightings.yml` are written to a temporary file and then moved into place, so a crash or full disk can't leave them cut short.
  - A file that can't be read is kept as `<file>.broken-<date-time>`, with one warning. Before, lifetime stats were silently overwritten.

## 3.4.0 (2026-12-12)

### New
- `hopper-fed-chests` (default `labels-only`, or `any`). A chest that a hopper fills (a hopper above it facing down, or beside it facing in) is now a golem destination only through its labels. Before, a farm's collection chest looked like a home for every item in its group, and golems carried pumpkins 50+ blocks to a sugar cane farm's chest. What's in a hopper-fed chest came from the hopper, not from you, so it no longer counts as a same-item match, a group match or an empty-chest fallback. Labelled chests work as before: a `[Bone*]` chest a composter's hopper fills still gets bones, and `[Overflow]` chests still work. A hopper under the chest (emptying it) doesn't count. Add a label to let golems fill a hopper-fed chest too, or set `any` for the old behaviour. `/cgc check` says when a hopper-fed chest is skipped. Upgrading adds the setting.
- `far-delivery-alerts` (default 24) tells the claim owner when golems take an item out of a copper chest and put it in a chest no label chose (one that matched by contents or group, or an empty one) more than that many blocks away (the larger of the two horizontal distances, as `search-distance` counts). It covers items golems pick up from the copper chest themselves and items the plugin hands out from it. Chests with a label, `[No Golems]` chests, and items that came from a furnace or an `[Overflow]` chest are never reported. It works like the full-chest alerts: the owner is told at once or when they join, or players with `coppergolemclerk.alerts` outside claims, and the same chest and item aren't reported again within `alert-cooldown-minutes`. `0` turns it off; a negative number is warned about and 24 used. Upgrading adds the setting.
- `/cgc route [item]` says where golems at the chest you're looking at would take an item, and why. It runs the same chest choice a golem standing there makes, for the item in your hand or one you name (`/cgc route pumpkin`). It lists the chests they'd take it to with the distance and reason for each (a label, the same item, a group, an empty or an `[Overflow]` chest), up to 3 matching chests that lose to a more specific one, chests above vanilla's reach that are used only when nothing nearer qualifies, and chests skipped for having no room or for being unlabelled and filled by a hopper (up to 3 of each). With no chest in range it says so and suggests a label, and it hints at labelling a nearer chest when the choice is an unlabelled chest more than 16 blocks away. It looks at a container within 6 blocks. Players need `coppergolemclerk.route` (everyone by default) and can only route from containers they could open, and it refuses a block that isn't a container. The console form is `/cgc route <x> <y> <z> [world] <item>`.
- `/cgc config <setting> <value>` (admins and the console) changes one setting in `config.yml` and applies it at once, like `/cgc reload`. Only that setting's line changes: other lines and comments stay, a comment at the end of the line stays, and a setting missing from the file is added at the end with its explanation. The console logs each change with who made it, the new value and the old one. `/cgc config <setting>` with no value shows the setting like `/cgc settings <setting>`. Tab completion offers the setting names, then `true`/`false`, the current value and `default`.
  - **Values:** `true` or `false` (`on`/`off` and `yes`/`no` work too) for on/off settings, whole numbers for numbers, and lists as `coal, charcoal` or `[coal, charcoal]` (`none` for an empty list). `default` puts the shipped default back. Only letters, digits and `_ : # * . - /` can be set this way; anything else needs editing `config.yml`.
  - **Refused values:** if the reload warns about the setting (for example `carry-amount 99`, which must be 1 to 64), the change is put back and you're told why and what the setting still is, so `config.yml` never keeps a value the plugin isn't using. The exception is `disabled-worlds`, which keeps a world that doesn't exist yet and shows the warning.
  - **Mistakes in the file:** a `config.yml` with a YAML mistake is left alone. Fix it, then run `/cgc reload`.
  - **Groups:** item groups and `group-aliases` can't be changed this way. They're in `groups.yml`.

### Changed
- `trace-golems` now also logs every walk and teleport the plugin itself sends a golem on, with the code that sent it (such as `Class.method:line`). The once-a-second line shows the golem's exact height (`y=64.06`) and where its path ends (`path=to x,y,z`, or `path=false` when it isn't walking).
- Golems cost the server less while they search. Each chunk's containers are listed once and shared by every golem for up to a second, instead of every golem listing every block entity (hoppers, campfires, signs) in range each time. Placing, breaking or blowing up a block updates it at once; a chest added with `/setblock` or a world editor is seen within a second.
- Chest labels (signs and item frames) are read once and kept for up to a second per chest. Writing a sign, putting an item in a frame or taking it out, or placing or breaking a sign or frame updates them at once; changes made by commands are seen within a second.
- `avoid-cauldrons` no longer makes the server build a move event for every mob, every tick. It listens for moves only while a golem is within 5 blocks of a filled cauldron (lava, water or powder snow), checked twice a second, and stops about 2 seconds after the last one has gone.
- The bStats `golems` chart now counts golems seen in the last 24 hours, not the loaded golems at the moment bStats asked. Servers with nobody online reported 0. The plugin looks at the loaded golems every 5 minutes (first time 1 minute after start) and keeps each golem's ID and last sighting in a new file, `plugins/CopperGolemClerk/golem-sightings.yml`, so a restart doesn't reset the count. The file never leaves the server. With `enabled: false` in `plugins/bStats/config.yml`, no sightings are kept and the file isn't written.

### Fixed
- A golem could get stuck under a chest for good, trying the same path over and over. When the plugin teleported a golem (the set-down beside a cauldron after a fall into one, or `lost-golem-teleport-home`), it put the golem at the bottom of the block, inside a carpet or bottom slab, so it stood 1/16 of a block too low and could walk under a chest on the next carpet. Teleported golems are now set on top of carpets and slabs.

## 3.3.0 (2026-12-02)

### New
- Item groups have their own file, `groups.yml`, next to `config.yml`. It holds `groups:` and `group-aliases:`, and `config.yml` keeps every other setting. The first start of 3.3.0 moves an older `config.yml`'s groups and aliases there line for line, with everything inside them (comments, blank lines), under this version's explanations, and saves the old file as `config-before-3.3.0.yml`; the console says what moved. The new `groups.yml` gets `config.yml`'s file permissions and group, so whoever could edit `config.yml` can edit it. A `config.yml` with a YAML mistake is left alone until it's fixed. `/cgc reload` reads both files, and a mistake in either changes nothing. Upgrades bring the explanations in `groups.yml` up to date (keeping `groups-before-<version>.yml`) and never change the groups. Groups put back into `config.yml` are ignored with a warning, and a deleted `groups.yml` comes back with the built-in groups. See [GROUPS.md](GROUPS.md#groups-have-their-own-file-330).
  - **Going back to 3.2.0 or older:** those versions don't read `groups.yml`. They put the built-in groups back into `config.yml`, so golems sort by those, not yours. To keep yours, copy them from `groups.yml` into `config.yml` first. When 3.3.0 starts again it uses `groups.yml` and warns about the copy in `config.yml`, which you can delete.
- `/cgc settings` (admins and the console) lists the settings in `config.yml` that differ from this version's defaults: settings still at an old default (upgrading keeps your values, so a changed default stays the old one), names that aren't settings (with the nearest real one), settings no longer used or missing from the file, problems the console reported when `config.yml` was last loaded, and the settings you changed, each with its default. `/cgc settings all` lists every setting, and `/cgc settings <setting>` shows one with its explanation. Item groups aren't included.
- `/cgc groups` (admins and the console) compares the item groups in `groups.yml` with this version's built-in ones. Upgrading never changes your groups, so a server keeps the ones it started with. It lists problems first (what the console reported when the groups were loaded: entries that match no item, aliases that point to no group), then items you put in more than one group and which group golems prefer for them (the one with the fewest items), built-in groups you don't have (and an older name you have instead), built-in groups with other items, and your own groups. `/cgc groups <group>` shows one group's entries, sign label, items and differences; `/cgc groups item <item>` shows which groups an item is in.
- New [GROUPS.md](GROUPS.md) lists every built-in group with its sign label, entries and items, what changed in the built-in groups in each release, and exactly what an upgrade does to your groups: it never changes `groups:` or `group-aliases:`, only the explanation right above them. The README's table of default groups moved there. A unit test keeps the list in step with the shipped `groups.yml`, and another checks that upgrading keeps an owner's groups and aliases line for line.
- The console now also reports a group entry that matches no item, such as a `*` pattern with a typo. Before, only unknown item names, tags and properties were reported.
- Golems keep out of cauldrons (`avoid-cauldrons`, on by default). A copper golem never steps into or onto a cauldron holding lava, water or powder snow. Vanilla golems plan their paths around lava cauldrons, but one that slipped at the edge of its path or was pushed fell in and burnt to death. Water and powder snow cauldrons count as floor to vanilla, so golems walked across one set into the floor and dropped in. A golem turned back from one is walked around it (if there's a way within 24 blocks), one falling into one is set down beside it, and one that touches a lava cauldron anyway isn't hurt or set alight. Golems stepping aside for each other avoid these cauldrons too. Golems on a lead or riding something are left alone. Upgrading adds the setting.
- Empty buckets golems pick up for sorting, from an `[Overflow]` chest or a copper chest, are refilled at a lava cauldron and put in a `[Fuel]` container, as the empty buckets golems take out of furnaces always were. Idle golems fetch them out of `[Overflow]` one at a time while a cauldron is full, even when no chest would take an empty bucket. More than one at once, or with no cauldron full yet, they wait in a `[Fuel]` container. It needs a lava cauldron in range and a `[Fuel]` container with room; without them, buckets are sorted as before. So with a `[Fuel]` sign on the chest that feeds a hopper-fed furnace's fuel hopper, the empty buckets its bottom hopper drops into `[Overflow]` come back full.
- Golems put enchanted books in order when they tidy a chest (`tidy-chests`): A to Z by enchantment, using its English name (Curse of Binding under C), then by level, lowest first. A book with several enchantments is ordered by its first enchantment A to Z, then that level, then the next enchantment; a book whose enchantments are the start of another's comes first. Before, books stayed in the order they arrived. Other enchanted items, such as tools, keep their order.
- Sign labels can name an enchantment, so each enchantment gets its own chest: `[Mending]`, `[Efficiency]`, `[Fire Protection]`. A golem takes an enchanted book to the chest for its first enchantment A to Z (a Protection and Unbreaking book goes to a Protection chest, never `[Unbreaking]`). Such a label beats `[books]`, `[Enchanted Book]` and a framed enchanted book, and a group or item with the same name still comes first.
  - **Names:** `books`, `book`, `bks` or `bk` may follow the name (`[Efficiency bks]`). The four names too wide for a sign line have short forms (`[Bane]`, `[Binding]`, `[Vanishing]`, `[Projectile]`), and `[Curse]` takes both curses.
  - **Lists:** `[Books: Mending, Aqua, Silk, Bane]` names several (`Book:`, `Bks:` and `Bk:` work too), carried on over the sign's lines if need be, each line ending after a comma. In a list the first word of a name is enough (`Aqua`, `Silk`); `Fire` means both Fire Aspect and Fire Protection. A list also takes names by their start and A-to-Z ranges: `[Bk: A*, Fi*, C-H, So*-U]`. An entry that is not an enchantment is skipped, and `/cgc check` names it.
  - **Which wins:** the label covering fewer enchantments: a Protection book goes to `[Bk: Protection]` before `[Bk: P*]`, and that before `[Bk: A-Z]`, a safe catch-all that keeps books out of `[Overflow]`. Equal labels: the nearest chest.
  - **Limits:** `[Only ...]` filters on copper chests can't name an enchantment, and `/cgc find` doesn't search by enchantment.
  - A homeless book no longer keeps golems from taking the other books in a copper chest: homeless marks for books are per enchantment.
- Golems sit on cushions (`sit-on-cushions`, on by default). A copper golem that has had nothing to do for 20 seconds walks to a free cushion within 8 blocks (2 up or down, and within 16 blocks of its work) and sits on it. It gets up as soon as there's work: items in a copper chest, a furnace job or a fetch. Greetings come first: a golem on its way to a cushion goes to say hello instead, and a seated golem gets up for it. It only takes a path it could walk back along. Golems have no sitting pose, so a seated golem stands on the cushion. Golems the plugin sat down get up when the plugin stops, when the setting is turned off, and when the golem is switched to vanilla, since vanilla never gets a golem off a cushion. The status label and `/cgc golems` say `sitting on a cushion`. Upgrading adds the setting.
- Anonymous usage statistics go to [bStats](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857). bStats is bundled in the jar (relocated into the plugin's package, so it can't clash with another plugin's copy). It sends bStats' standard data: server software and Minecraft version, Java version, plugin version, players online, core count and OS, and a rough location (the country, which bStats works out from the IP; it doesn't store IPs). Two charts are this plugin's own: `golems` and `features`. No player names, UUIDs, coordinates, chest contents or config text are sent.
  - **`golems`:** how many copper golems the plugin looks after in loaded chunks, sent only as a range: 0, 1-5, 6-10, 11-25, 26-50, 51-100, 101-200 or over 200. Vanilla-mode golems and golems in disabled worlds aren't counted.
  - **`features`:** which of these are on: furnace feeding (`furnace-feeding`), reach above vanilla (`deliver-reach` or `take-reach` above 2), greetings (`greet-other-golems`), cushions (`sit-on-cushions`) and avoiding cauldrons (`avoid-cauldrons`).
  - **When:** every 30 minutes. Counting golems takes a moment on the main thread; bStats sends the data from its own background thread, so there's no measurable tick cost.
  - **Opting out:** set `enabled: false` in `plugins/bStats/config.yml` (one file for every plugin on the server that uses bStats) and restart. There's no setting for it in this plugin's `config.yml`.
  - bStats is MIT-licensed. The numbers are public at [bstats.org](https://bstats.org/plugin/bukkit/CopperGolemClerk/35857).

### Changed
- New built-in `resin` group with all 8 resin items (clump, brick, block, bricks, chiseled bricks, brick slab, stairs and wall), so a `[resin]` chest gets them all. The resin brick item moved there from `materials`, where it sat apart from the resin brick blocks; the blocks stay in `building` and the clump in `mob-drops` too, but golems prefer `resin`, the group with the fewest items. On an existing server add the group to `groups.yml` yourself and take `RESIN_BRICK` out of `materials` (see [GROUPS.md](GROUPS.md)), then run `/cgc reload`.
- New built-in `fish` group (raw and cooked cod and salmon, tropical fish, pufferfish), so fish can have their own `[fish]` chest. They stay in `food` too: `[fish]` beats `[food]`, having fewer items, and without a `[fish]` chest fish still go to `[food]`. Tidying keeps fish together, ahead of the other food. Fish buckets stay in `buckets`. On an existing server add the group to `groups.yml` yourself (see [GROUPS.md](GROUPS.md)), then run `/cgc reload`.
- The nether brick item is in the built-in `nether` group now, with the nether brick blocks (it was in `materials`). Golems took it to a `[materials]` chest, never to a `[nether]` one. Upgrading never changes your groups, so on an existing server move `NETHER_BRICK` from `materials` to `nether` in `groups.yml` yourself and run `/cgc reload`; `/cgc groups` shows the difference. See [GROUPS.md](GROUPS.md).
- Greetings stay out of the way of work. A copper golem only goes to say hello to an iron or snow golem within 2 blocks up or down (was 4) that it can walk close enough to say hello to (from outside a fence pen is fine). Before, it set off along a path that only led towards a golem on another floor or behind a wall, and walked at it until it gave up. It also never goes anywhere it couldn't walk back to work from: it won't take a path down a drop it can't climb back up, and a visit ends as soon as there's no way back to its copper chest or furnace. A visit now also ends if the other golem moves more than 2 blocks up or down.
- `fetchers-per-overflow-chest` now defaults to 4 (was 2), and 0 means no limit. With a limit of 2, three golems and one overflow chest full of different items left one golem idle. Fetching is the last thing an idle golem does, so more fetchers only put idle golems to work. A negative value is reported in the console and 4 is used. Upgrading updates the setting's explanation but keeps your value: change 2 to 4 yourself to use the new default. The README's new "How many fetchers" section explains how many is too many.
- Less server time per golem: checks that cost little now come before ones that read every container in range. Nothing golems do is meant to change, apart from the notes below.
  - A golem looks for sorting to do before saying hello or sitting down only when an iron or snow golem, or a free cushion, is actually near.
  - A golem carrying an item works out whether it could open and reach a chest only for chests that would take the item.
  - Signs are read after the cheap refusals when vanilla asks about a chest, once instead of twice per copper chest, and not at all for empty copper, `[Overflow]` and `[Furnace Supply]` chests.
  - Idle golems look for something to do (furnace jobs, copper chests to take from, `[Overflow]` items to fetch) a few at a time, spread over 5 seconds. Before, golems that came due together (after a reload or start-up) all looked in the same tick, which made one long tick every 5 seconds. A golem may wait up to 5 seconds longer for its first check.
  - With no labelled furnace in range, an idle golem no longer searches for fuel or items to cook. Fetching an empty bucket from a `[Fuel]` container to a full lava cauldron still works.
  - **Cushions:** an idle golem is only asked whether sorting is waiting when it's about to sit, and the answer is kept for 2 seconds, so a seated golem may take up to 2 seconds to get up for sorting. A golem that finds sorting waiting starts its 20 seconds of idling again. It still never sits while there's sorting to do.
  - **Furnaces:** a golem holding an item for a furnace, or for a chest too high for vanilla, may set off for it even if the only chest near is a `[No Golems]` one. It still never uses that chest.
  - **High chests:** when no chest qualifies for an item, a chest too high for vanilla that is blocked or otherwise ruled out is now refused. Before, the golem could be let through to it.

### Fixed
- Tab completion for `/cgc find <item>` and `/cgc groups item <item>` failed with an error instead of suggesting names. Paper still lists hundreds of old `LEGACY_` materials, and asking one for its name throws; they're now skipped before that. (Found by the new command tests.)
- An idle golem turned back from a cauldron (`avoid-cauldrons`) could hover at it forever. Vanilla's wandering kept picking spots over a cauldron in a nook, such as a dripstone lava farm with the cauldrons sunk into the floor, and each step in was undone, so the golem stayed at the mouth, turned back every few seconds. Now an idle golem turned back keeps its own wandering at least about 2 blocks from that cauldron for 30 seconds, and isn't sent again to a spot it was just found to have no way to. Golems carrying something, the plugin's own trips (fetching, furnace jobs, greetings, walking home) and paths to a container (a copper chest beside the cauldron) are never held back.
- A golem on its way to say hello could give up as it stepped down a block: the visit's check asked for a path while the golem was in the air, where vanilla plans none, and took the missing path for "can't get there". The check now waits until the golem is on the ground again. The debug line for a visit given up that way says where the path ended. And from the edge of a ledge, vanilla's new path to the other golem may skip the 1-block steps it came down and drop 2 blocks; that used to end the visit ("couldn't get back to its work") even with the steps right there. Now the golem keeps the path it's on, and the visit ends only if there's really no way back.
- Empty buckets (from a furnace, or picked up for sorting) were put into any `[Fuel]` container to wait for a lava cauldron, including one that feeds a furnace through a hopper. The hopper pushed them into the furnace's fuel slot, so they never waited for the cauldron. Empty buckets now skip those containers. With only those, buckets in `[Overflow]` wait there for a full cauldron; others (taken out of a furnace or a copper chest) are sorted.
- Golems didn't look as if they used a chest when the plugin moved the items for them: to chests above vanilla's reach (`deliver-reach`, `take-reach`) or past its range (`search-distance`), when fetching from `[Overflow]`, putting an item back in a copper chest, and at furnaces and `[Fuel]` or `[Furnace Supply]` containers. The item just appeared in or vanished from the golem's hand. The golem now turns to the chest and reaches in, with vanilla's animation, standing still for the 2 seconds the lid is open (vanilla golems stand at a chest for 3). In a stack, a chest with another on top can't visibly open (for vanilla golems too), so the animation is what shows which chest was used.
- A chest lid could stay open. A golem that had just put its item in (or looked in an empty copper chest) counted as having nothing to do while the lid was still up, so it could leave to greet an iron or snow golem. Vanilla then still counted it as holding that chest open, and the lid stayed up while it stood nearby. Golems now wait until the lid closes before going to say hello. Giving way already waited for it.

## 3.2.0 (2026-11-10)

### New
- Groups can have other names. Add them under `group-aliases` in `config.yml`, as `alias: group` (for example `mechanisms: redstone`) or `alias: [group, group]`. A sign, `[Only ...]` filter or `/cgc find` with an alias means that group. A group's own name always wins, and the console warns about aliases it can't use. Empty by default. Upgrading adds `group-aliases: {}`.
- `/cgc find <item> [radius]` and `/cgc golems [radius]` take an optional search radius. From the console, use `/cgc find <item> <x> <y> <z> [world] [radius]` and `/cgc golems <x> <y> <z> [world] [radius]`.
  - `/cgc find birch log 50` looks 50 blocks around you. It searches loaded chunks only, and says how many chunks in range weren't loaded.
  - `/cgc golems 50` lists the golems within 50 blocks, nearest first. Like find, it counts along each axis. The header says "within 50 blocks".
  - A number that ends an item's name is part of it. `/cgc find music disc 13` is the disc. `/cgc find music disc 13 50` is the disc within 50 blocks.
  - Without a radius, both work as before. No radius can go past 30,000,000.
- `find-max-radius` (default 64, 1 to 128) is the most a player can ask `/cgc find` for. A larger number is cut down to it, with a note. It never counts as less than `find-radius`. Ops (`coppergolemclerk.allclaims`) and the console aren't limited. `/cgc golems` isn't limited either.
- `/cgc check` and `/cgc label` now say when golems would take an item to a more specific chest. The rule is unchanged: the sign label covering the fewest items wins, so `[ingots and gems]` beats `[*copper*]` for a copper ingot. Now the commands tell you.
  - `/cgc check` with an item in hand says which chest wins, where it is, and to add `[copper ingot]` to this chest's sign to keep the item here. If that chest is labelled for exactly the item, it says to take it off that label.
  - `/cgc label`, and the label advice at the end of `/cgc check`, list the items in the chest that go to a more specific chest. They show 5 lines at most, then "... and N more". For an unlabelled chest they check the label they suggest.
  - Nearby means within `search-distance` sideways and 8 blocks up or down. Locked, blocked, full and hopper-fed chests don't count, as when golems choose.

### Changed
- Golems take finished items out of furnaces before they go back to sorting. Before, a golem sorted every copper chest first, so cooked items sat in the furnace while there was sorting to do. Taking items out is now part of furnace upkeep and counts toward `furnace-jobs-before-sorting`, so a busy copper chest still gets sorted. `furnace-take-out-at` still decides when a furnace is worth a trip.
- A golem's home is now the last place it got work from, not only the last copper chest it took from. Lost-golem rescue uses it.
  - Home is the copper chest it took items from, the `[Overflow]` chest it fetched from, the `[Furnace Supply]` or `[Fuel]` container it took from, or the furnace it took finished items (or an empty lava bucket) out of. Chests it only delivers into never become home.
  - A golem is lost when no work place (copper chest, furnace, smoker, blast furnace, `[Overflow]`, `[Fuel]` or `[Furnace Supply]` container) is in its range and its home is more than 40 blocks away (12 up or down). Alerts name the home ("its furnace", "its [Overflow] chest"). Copper chests still read "its copper chest".
  - If the home stops being a work place (broken, sign removed), the golem forgets it.
  - A golem with no home takes the nearest work place in its range as home. With none in range it walks to the nearest one within 64 blocks (12 up or down). With none within 64 blocks it's left alone, like vanilla, until there is one.
- Greeting visits stay near the golem's work. An idle copper golem only visits an iron or snow golem within 16 blocks of its home (if that is within `search-distance`), else of its nearest copper chest or furnace, else of where it stands. It turns back if it gets more than 20 blocks from there.
  - It gives up if it can't get within reach in 20 seconds, if it gets no closer for 8 seconds, if the other golem can no longer be reached, or if that golem dies or disappears. Work turning up still ends a visit at once.
  - A visit that ends without a hello walks the golem back to the spot beside its copper chest or furnace, for up to 15 seconds. It stops if work turns up.
  - With `debug: true`, every visit that ends without a hello is logged with the reason ("stopped going to say hello: ...").
- Golems now open a chest, barrel or shulker box lid briefly whenever the plugin moves items for them. This covers:
  - fetching from an `[Overflow]` chest
  - taking from or putting into a `[Fuel]` or `[Furnace Supply]` container
  - putting an item with no home back in its copper chest
  - taking more from a copper chest for `carry-amount`, as vanilla golems do

  Before, the items just moved with a pickup sound and the lid stayed shut, so it looked as if nothing had touched the chest. Closing a lid never loads a chunk.
- Default groups cleaned up:
  - `decorations` is split into `signs`, `banners` (and banner patterns), `pottery` (sherds and the decorated pot) and `beds`.
  - `decorations` keeps shelves, cushions, copper golem statues, item frames, the painting, armor stand, bookshelves and the flower pot.
  - Mob heads and skulls moved to `rare-items`.
  - `utility-blocks` is merged into `workstations` (22 items).
  - Cherry leaves, flowering azalea leaves and the mangrove propagule moved from `flowers` to `foliage`.
  - The chorus flower moved from `flowers` to `end`.
  - The name tag moved from `tools` to `animal-gear`.
  - `stone` (81 items) is split into `stone` (47), `deepslate` (20) and `tuff` (14), so each fits in a double chest.
  - A `[deepslate]` sign now means the deepslate group without the deepslate ores. Before, it took every item with deepslate in its name.
  - Creative-only items are in no group now: budding amethyst, infested cobblestone and mossy stone bricks, the command block minecart, the knowledge book, and the copper, iron and snow golem spawn eggs.
  - Existing servers keep their groups. Upgrading doesn't rewrite `groups:`, so copy the new ones from the default `config.yml` if you want them.
  - `[utility blocks]` still works on a fresh config (it finds `workstations`). `[workstations]` works on an older config.
- Built against the newest Paper API (26.3 build 244). It still runs on build 190 and later.

### Fixed
- Golems leave a furnace's output alone when a hopper minecart is under it, as they already did for a hopper. They check again when they reach the furnace, so a hopper placed while a golem was on its way is respected too.

## 3.1.0 (2026-11-05)

### New
- Golems tend furnaces before they sort. Before, they tended furnaces only when there was nothing to sort. An idle golem now picks its next job in this order:
  - **1.** Furnace upkeep: empty furnaces that stopped because their output is full, take out empty lava buckets, bring fuel, and bring items to cook from a `[Furnace Supply]`.
  - **2.** Sort the copper chests.
  - **3.** Take finished items out of furnaces.
  - **4.** Re-sort the `[Overflow]` chests.

  While a copper chest has items, `furnace-jobs-before-sorting` (default 3) sets how many furnace jobs in a row a golem does before it sorts once. Set it to 0 to go back to the old order.
- A sign label too wide for one line can carry on to the next. Leave the `[` open and close it with `]` on a later line: `[Only light` / `sources]` is `[Only light sources]`.
  - Lines are joined with a space, or with nothing after a `-` or `_`.
  - Before, a label had to fit on one line, so some group names and most `[Only <group>]` filters couldn't be written.
  - `/cgc check` points out a label that's never closed. `/cgc label` and `/cgc overflow` say how to write a label that's too wide.
- The README lists the default groups, with their sign labels and what's in them.
- `/cgc check` on a chest now ends with sign-label advice, the same as `/cgc label`.
  - Unlabelled chest: labels for what's in it (most specific first) and which items wouldn't fit.
  - Labelled chest: anything the label doesn't cover, and a label that would cover it.
  - Empty chest: labels for the item in your hand.
  - `[Overflow]`, `[Fuel]`, `[Furnace Supply]` and copper chests get none.
  - `/cgc label` on a labelled chest now also suggests a label for what its label doesn't cover.
- `search-distance` (default 32, vanilla's range, up to 128) sets how far golems look for chests, copper chests, `[Overflow]` chests and furnaces, in blocks each way sideways. Above 32, the plugin walks golems to chests vanilla golems can't see and moves the items for them. It also lets their paths reach that far and gives longer walks more time before giving up.
- `claim-blocks-per-extra-golem` (default 0, off) gives bigger claims more golems. A claim gets one more golem than `max-golems-per-claim` for every this many claim blocks. For example, with `max-golems-per-claim` at 5 and this setting at 2500, a 9×9 claim gets 5 golems and a 100×100 claim gets 9.

### Changed
- `/cgc check` on an `[Overflow]` chest now points to `/cgc overflow`. The range in the messages and help of `/cgc overflow` and `/cgc storage` now follows `search-distance` instead of always saying 32 blocks.
- Four default groups have shorter names, so their sign labels fit on one line.
  - `smithing-templates` is now `templates`.
  - `crafting-materials` is now `materials`.
  - `saplings-and-leaves` is now `foliage`.
  - `concrete-and-terracotta` is split into `concrete` (blocks, powder, slabs and stairs) and `terracotta` (plain, dyed and glazed).
  - Old and new names both work on signs, whichever your `config.yml` has. Upgrading doesn't change your `groups:`, so `[foliage]` finds an older config's `saplings-and-leaves`, and `[concrete and terracotta]` finds both new groups.
  - Concrete and terracotta no longer count as one group when golems match a chest by its contents.
  - A `[Terracotta]` sign now takes glazed terracotta too. Before, it took plain and dyed only.
  - `/cgc label` and `/cgc overflow` suggest the short name on an older config when there is one.
- Walks the plugin sends golems on (to furnaces, supplies, far or high chests, overflow chests) no longer stop at a fixed 30 seconds or so.
  - A golem gives up when it has gone 10 seconds without getting a block closer, in a straight line or along its path. Stuck golems move on sooner, and slow ones (Slowness, soul sand, crowds) still get there.
  - A time limit that grows with `search-distance` ends any walk that never arrives: 81 seconds at 32, 132 at 64, 235 at 128.
- How long a golem keeps trying to deliver an item now comes from the walk, not a setting.
  - Each fallback step (best chest, any matching chest, `[Overflow]` or empty chests) lasts as long as walking to the farthest chest it tries, and at least 30 seconds. A bigger `search-distance` gets longer steps automatically.
  - A step with nothing new to try is skipped. An item with no home in range is put back after the 30-second vanilla step, not after two minutes.
  - `matching-chest-timeout-seconds` is gone. It's removed from `config.yml` on upgrade, and the console says why.
- Adding or changing a sign or item frame label clears the "no home" marks on chests within `search-distance`. Golems try those items again straight away, not after `homeless-retry-minutes`.
- `max-golems-outside-claims` is gone, and golems on unclaimed land are no longer limited. It shared one limit among all the unclaimed land in a world, oldest golems first. One player's golems could leave another player's golems sorting like vanilla, with no explanation. Golems also switched between the two as players came and went. The setting is removed from `config.yml` on upgrade, and the console says why. `max-golems-per-claim` is unchanged.
- Console messages about updating `config.yml` link to that version's `config.yml` on GitHub instead of pointing into the jar.
- Built against the newest Paper API (26.3 build 238). Every build also checks that the plugin compiles against build 190's API, so it keeps running on every build from 190 on.

### Fixed
- Golems look for lava cauldrons as far out as for furnaces and chests: `search-distance` sideways and 8 blocks up or down. Before, it was always 16 sideways and 4 up or down. With `search-distance` 64, a golem tended a furnace 50 blocks away but never filled its bucket at a cauldron 20 blocks away. A cauldron you place is used within 5 seconds.
- A golem on a furnace job no longer has its item put back in a copper chest partway through a long walk. An empty bucket heading for a far cauldron, or fuel heading for a far furnace, has no chest of its own. After the 30-second steps of looking for one, the golem returned it and started over.
- Golems on furnace jobs no longer use a furnace, `[Fuel]`, `[Furnace Supply]` or cauldron through a wall or floor. Before, a golem counted as there once it was within 2.5 blocks in a straight line, so one behind a wall or a floor above could take or put items through it. Now it has to stand beside the block with open space to it, as for chests.
- With `deliver-reach` above 3, golems now feed furnaces (and use `[Fuel]` and `[Furnace Supply]` containers) in rows 4 to 6. Before, they walked to the foot of the stack, couldn't reach the block, and gave up.
- With `furnace-jobs-before-sorting` low (especially 1) and a copper chest that keeps getting items, golems stopped tending furnaces almost entirely. A golem let go to sort looked idle to the plugin, got a furnace job, then picked up its load at the copper chest, which silently ended the job. Now a golem let go to sort gets no furnace job until it has picked up its load, or 15 seconds pass.
- A golem that goes over `max-golems-per-claim` now loses the plugin's path settings straight away (the longer paths for `search-distance`, and `avoid-trapdoors`). It gets them back when it's under the limit again. Before, this waited for the next reload or for the golem's chunk to load again.
- A golem walking to an `[Overflow]` chest now checks on the way that the item still has a home. If that chest filled up, was removed or was relabelled, the golem stops without taking anything, instead of carrying the items straight back.
- With `deliver-reach` or `take-reach` raised, the top row of a wall of chests built against a hillside or another wall never got its items. They went to `[Overflow]`. The ground behind the wall, level with the top chests, counted as a place to stand, so those chests looked reachable. Vanilla golems can't open them from the floor in front. Now only a spot a golem can walk to counts, and the golem is sent there. `/cgc check` on such a chest now says golems can't walk to the spot level with it, and how many rows up it is from the floor they use. Before, it said nothing was wrong.

## 3.0.0 (2026-11-02)

"The Furnaces Are Alive." Golems now run your furnaces: feeding, fueling and emptying them. Your `config.yml` is also kept up to date with every new setting and its explanation when you upgrade.

### New
- Upgrading brings your `config.yml` up to date.
  - At startup, any setting the new version has that your file doesn't is added, with its default and its comment, in the same place as in a fresh config.
  - The comment above every setting you already have is replaced with the new explanation.
  - Your values are never changed, and a note at the end of a setting's line stays.
  - The old file is kept as `config-before-<version>.yml`. The console lists what was added and which explanations changed.
  - A `config.yml` with a YAML error is left alone. One that can't be written gets a clear console warning, and new settings use their defaults.
- Golems run your furnaces (`furnace-feeding`, on by default). Label a furnace, smoker or blast furnace like a chest (`[raw iron]`) and golems keep it going.
  - Items to cook come only from `[Furnace Supply]` containers. Each load is split between labelled furnaces that take it.
  - Golems take only as much as the furnaces have room for. They top a furnace up once it's running low (`furnace-refill-below`, default 16).
  - A load goes to at most 2 furnaces, in shares of at least 8 (`furnace-split-min`), emptiest furnaces first.
  - A golem never brings a load or fuel to a furnace another golem is already handling.
  - If a furnace filled up in the meantime, the golem waits for room (`furnace-wait-seconds`, default 20). Anything left over goes back in the supply instead of being sorted away.
  - Fuel comes only from `[Fuel]` (or `[Fuels]`) containers (`furnace-fuel`). The default order is charcoal, coal, then lava buckets.
  - Lava buckets are used only for a furnace with a backlog of 100 or more items (`furnace-lava-min-items`), and only if another fuel is there. A bucket lasts 100 items, and a lit furnace burns it out even with nothing to cook. The backlog counts items waiting, items on the way, and the furnace's share of the matching `[Furnace Supply]` items.
  - Empty buckets are refilled at a lava cauldron. If dripping lava refills the cauldron, empty buckets wait in a `[Fuel]` container until it's full. An idle golem then fills one and puts it back.
  - Golems bring enough fuel for what's waiting plus 16 more items (`furnace-fuel-ahead`), so the next load needs no fuel trip. Fuel a golem couldn't put in goes back to a `[Fuel]` container.
  - Golems take out finished items once 8 are ready (`furnace-take-out-at`) or the furnace has stopped. That includes a furnace that can't light because something is stuck in its output slot. They sort what they take out, unless a hopper under the furnace collects it or nothing in range would take it.
  - Urgent jobs come first: a full output slot, then fuel, then items to cook, then taking out finished items.
  - A golem that can't find a path to a furnace or container tries again after 10 seconds. One that walks there for 30 seconds without arriving waits a minute.
  - A chest on a hopper that leads into a furnace (a hand-built smelter) is never used for sorting.
  - With GriefPrevention, golems use only furnaces and containers in their copper chest's claim, or where its owner has container trust (`furnace-trusted-claims`).
  - `/cgc check` on a furnace explains what golems will do and why.
  - Sign spellings, in any case: `[Fuel]`, `[Fuels]`, `[Furnace Supply]`, `[Furnace Supplies]`, `[Furnaces Supply]`. The words may be joined by a dash or underscore, such as `[Furnace-Supply]`.
- Overflow chests that a hopper fills (a smelter's output chest) are emptied less often. Golems fetch an item only once 8 of it have built up (`overflow-fetch-min`) or it has waited 2 minutes (`overflow-fetch-wait-seconds`). Before, they walked over for every ingot. Overflow chests no hopper feeds are still emptied right away. `/cgc overflow` says when a hopper fills the chest.
- Every setting in `config.yml` now has its own explanation right above it. Settings that used to share one, like the `find-*` and `max-golems-*` settings, got their own. A setting added on upgrade always comes with its comment.
- `/cgc label` suggests a sign label for the chest you're looking at, from what's in it. It suggests the item's own label, the most specific group its items share, or the group most of them fit along with the items that don't. On a labelled chest it says whether everything matches. It only suggests, and you place the sign. Players get suggestions for containers they could open (`coppergolemclerk.label`, everyone by default).
- `/cgc storage` shows how full the storage around you is, by label (or by contents for unlabelled chests), fullest first. Full and nearly full chests are flagged. It also lists `[Overflow]` chests, empty chests left, and items waiting in copper chests. Players see only containers they could open (`coppergolemclerk.storage`, everyone by default).

### Changed
- Golems fetching from an `[Overflow]` chest take up to `carry-amount` of an item across several stacks. They used to take only the first stack: 3 ingots from a chest holding 3 + 5.
- `config.yml` and the README now fully explain `debug` (every decision the plugin logs; it changes nothing golems do) and `trace-golems` (how often it logs).
- The build checks that every setting is documented in `config.yml` with its own comment, in the README settings reference, and, for settings new since this changelog started, in the CHANGELOG. "Adding a setting" in the README lists the steps.
- The documentation explains what `*`, `#` and `@` do on a sign, with examples.
  - `*` is any letters in the item's name: `[*sand]`, `[sand*]`, and `[*]` for everything.
  - `#` is a Minecraft item tag: `[#logs]`.
  - `@` is a special group: `[@fuel]`.
  - `[*]` on a chest is picked before `[Overflow]`.
- The Hangar page text moved from `docs/hangar.md` to `docs/FullDescription.md`.
- The Hangar page has an icon for every section and a pixel-art copper golem (`docs/copper-golem.png`) beside the title.

### Fixed
- `max-golems-per-claim` is now counted for each claim on its own, as documented. It used to add up all the claims of one owner. Golems in admin claims counted as unclaimed land (`max-golems-outside-claims`). Admin claims now have their own limit too.
- `/cgc golems` no longer lists a golem as "not loaded" when it was killed just before its chunk unloaded (for example `/kill`, then everyone leaving). It used to stay in the list, and in `golems.yml`, for 30 days.

## 2.6.2 (2026-10-31)

### Changed
- `/cgc find torch` still finds only torches. It now adds an "Also nearby" line naming other nearby items with the word in their name (copper torch, soul torch...) and suggests `/cgc find *torch*` to find them all. `/cgc help find`, the README and the Hangar page say so too. Searches that already match by name, pattern, tag or group get no hint.
- README and Hangar page: the "For players" lists give every player command its own line (`find`, `check`, `overflow`, `stats`, `golems` where allowed, `help`). The README gets a "For admins" list like the Hangar page's. Both give the load test result: about 0.1 ms per golem per tick, as in vanilla.

### Fixed
- The "While you were away, golems sorted N items" message counted items sorted while you were still online. It used the whole hour you left in. A server stop or restart never noted you leaving at all, because Paper disconnects players after plugins stop, so your next join counted everything since your last real logoff. The plugin now notes the running count when you leave or the server stops, and reports only what was sorted after that. Players last seen under an older version get no count on their next join, instead of a wrong one.

## 2.6.1 (2026-10-30)

### Fixed
- On a Paper 26.3 build older than 190 (before Paper added the golem sorting event), the plugin now logs that it needs build 190 or newer and turns itself off. Before, it stayed on with its sorting missing, so golems sorted like vanilla while its other features kept running. Paper logged "Failed to register events for class SortListener".

### Changed
- README, Hangar page and CHANGELOG say which Paper build is needed: 26.3 build 190 or newer.

## 2.6.0 (2026-10-30)

### New
- `/cgc golems` finds your copper golems: the 10 nearest, or every one with `all`. Each entry shows its position (admins can click to teleport), distance and direction, what it's carrying, its copper and its mode. Golems in unloaded chunks are listed where they were last seen.
- Lost golems find their way home. A golem remembers the copper chest it last took items from. If it ends up far from any copper chest (more than 40 blocks, or 12 up or down), it walks back.
  - A golem that can't, or is stuck in a pit, is reported to its owner with an alert.
  - Teleporting it home is off by default (`lost-golem-teleport-home`). It also needs the claim owner to have `coppergolemclerk.teleport`.
  - `/cgc golems` shows lost golems.
  - Turn this off with `rescue-lost-golems: false`.
- Full-chest alerts. You are told when a golem finds the chest labelled for its item full, or when an `[Overflow]` chest is full or 90% full (`overflow-alert-percent`).
  - The owner of the GriefPrevention claim is told, when they join if they're offline.
  - Elsewhere, players with `coppergolemclerk.alerts` (ops by default) are told.
  - Alerts are logged and not repeated for `alert-cooldown-minutes` (30).
  - Turn them off with `full-chest-alerts: false`.
- Golems stay out of portals (`avoid-portals`, on by default). A copper golem never goes through a Nether portal, End portal or End gateway, so one that wanders into a portal stays in its own world. Golems on a lead or riding go through as usual.
- Copper chest filters. An `[Only ...]` sign on a copper chest (`[Only Logs]`, `[Only Oak Log]`, `[Only #planks]`) makes golems take only those items out of it. Several `[Only ...]` lines add up. `/cgc check` shows the filter.
- Status labels. While you hold bamboo, nearby copper golems show what they're doing (`carrying 12 birch log`, `fetching granite`, `lost, walking home`, `idle`...) and how weathered their copper is. Only players holding bamboo see them. Turn them off with `status-labels: false`.
- `/cgc stats` shows how many items golems have sorted today, this week and all time. Players see their own claims. Admins see the whole server, the most-sorted items and the busiest claims. Players are told when they join what golems sorted in their claims while they were away, and how many of their chests filled up (`join-summary`).
- Barrels and shulker boxes. `destination-containers` (default `[chest, trapped_chest]`, as in vanilla) can add `barrel` and `shulker_box`. Golems then use them like chests, with labels, contents matching and `[Overflow]`. The golem walks up and the plugin puts the item in. Leaving `chest` out keeps golems away from plain chests.
- Bigger loads. `carry-amount` (1 to 64, default 16 as in vanilla) sets how many items a golem carries per trip. After taking items from a copper chest, the golem takes more of the same from that chest, or puts some back if it's below 16. Overflow fetches take that many too.
- `/cgc find <item>` shows which containers near you hold an item (or a group, pattern or tag), nearest first. It counts items in shulker boxes. The nearest 5 glow for you for 10 seconds (`find-highlight-count`, `find-highlight-seconds`).
  - By default it only looks in GriefPrevention claims you own. `find-outside-own-claims` widens it to unclaimed containers and claims where you have container trust.
  - Players can search once every 2 seconds.
  - Other settings: `find-enabled`, `find-radius` (32).
- Players can use `/cgc check`, `/cgc overflow` and `/cgc stats` (permissions `coppergolemclerk.check`, `.overflow` and `.stats`, everyone by default). They are limited to containers they could open and their own claims. `/cgc golems` works too, for their own golems, if `golems-command-for-players` is on (off by default). `coppergolemclerk.allclaims` (op) sees into every claim.
- Golem limits. `max-golems-per-claim` and `max-golems-outside-claims` (per world) cap how many copper golems use the plugin. The oldest golems keep it. The newest ones over the limit sort like vanilla, and the claim owner is told. Off (0) by default. Load testing with up to 200 golems found each working golem costs about 0.1 ms per tick, with or without the plugin. The README's Golem limits section has the numbers.

### Changed
- Documentation:
  - The README now starts with what the plugin does, including golem limits. It has a feature overview, a full settings reference (every setting with its default) and a permissions table.
  - `docs/hangar.md` is the Hangar page text, with no overstated features and an invitation to suggest ideas.
  - The `config.yml` header and the `plugin.yml` description describe the plugin instead of vanilla golems.

### Fixed
- Golems on the floor above an `[Overflow]` chest never fetched from it. They were sent to the chest block itself, and the pathfinder stopped them on the floor above instead of finding the way round by the stairs. Golems now walk to a spot beside the chest that they have a whole path to, and skip an overflow chest they can't get to.

## 2.5.1 (2026-10-28)

### Changed
- The green antenna light shows only to players holding the toggle item (bamboo). Golems look normal the rest of the time.

## 2.5.0 (2026-10-28)

### New
- Taller stacks of chests. `deliver-reach` and `take-reach` (default 2, vanilla's limit, up to 6) set how many chest rows up golems put items in and take items out. For chests above row 2, the golem walks to the foot of the stack and the plugin moves the items. `/cgc check` says how high a chest is and whether golems reach it.
- Switch a single golem back to vanilla by right-clicking it with bamboo (`golem-toggle-item`). Right-click again to switch it back. Golems using the plugin wear a small green light on their antenna (`mode-markers`). This needs `coppergolemclerk.toggle` (everyone by default) and, with GriefPrevention, permission to build where the golem stands.
- Golems say hello. An idle copper golem walks over to a nearby iron or snow golem, waves, and goes back to its routine. It then waits `greet-cooldown-minutes` (default 5) before greeting again. Turn this off with `greet-other-golems` (on by default).

### Changed
- The plugin checks that a golem is a copper golem before doing anything with it, so iron and snow golems and other mobs are never affected.

## 2.4.1 (2026-10-28)

### New
- Golem deaths are logged (`log-golem-deaths`, on by default). When a copper golem dies, the server log says where, why (lava, a fall, a mob and which one, `/kill`...) and what it was holding. A golem turning into a statue, or removed by a plugin or command, is logged too.

## 2.4.0 (2026-10-27)

### New
- Update notices. Once a week the plugin checks GitHub for a newer release for your Minecraft version. A new one is logged, and admins are told when they join (once per release) with a link. Nothing is downloaded. Turn it off with `update-check: false`.
- `/cgc version` shows the installed version and checks for a newer release right away.

## 2.3.0 (2026-10-27)

### New
- Golems keep off trapdoors (`avoid-trapdoors`, on by default). Vanilla golems walk onto an open trapdoor as if it were floor and fall into the hole below. Now they walk around trapdoors, open or closed. Golems stepping aside for each other avoid them too.

## 2.2.0 (2026-10-27)

### New
- A `[No Golems]` sign (any case) keeps golems away from a chest. They never put items into it, and never take items out of a copper chest that has one. Handy for a copper chest used as plain storage. `/cgc check` shows it.

### Changed
- A sign naming an item that comes in all 16 dye colours also takes the dyed ones. `[Terracotta]`, `[Shulker Box]`, `[Candle]` and `[Bundle]` now take every colour, not just the plain item. `[Red Terracotta]` still takes only red, and wins over `[Terracotta]` for red. Look-alikes stay separate: `[Sand]` doesn't take red sand, and `[Ice]` doesn't take blue ice.

## 2.1.0 (2026-10-26)

### Chests golems can't use
- Golems skip waterlogged chests. Vanilla golems stop about 4 blocks short of one and hold their item forever. `/cgc check` and `/cgc overflow` now say when a chest is waterlogged.
- Idle golems no longer take items out of `[Overflow]` chests that are locked or have a block or cat on top, since vanilla golems can't open those. Items are also never returned into a locked chest.

### Fixes
- A golem stepping aside for another no longer steps into fire, lava, water, cobwebs, powder snow, berry bushes, campfires, magma or cactus. It backs up to a safe spot instead. (One test golem burned to death and lost its 16 items.)
- Items a golem fetched from an `[Overflow]` chest are no longer lost when the golem turns into a statue.
- A sign reading `[#]` no longer causes an error each time a golem checks that chest.
- A golem far from players could hold an item with no home forever, because its search restarted every 10 minutes. It now gets the item back to its copper chest as intended.
- A golem waiting beside a chest it can never reach gives the item back a minute after the normal return time.

## 2.0.0 (2026-10-25)

### Renamed: SmartCopperGolems is now Copper Golem Clerk
Another project already uses a similar name.
- The jar is `CopperGolemClerk-<version>.jar`. Delete the old `SmartCopperGolems-*.jar`, or the plugin warns that both are installed.
- Settings move to `plugins/CopperGolemClerk/`. On first start, `config.yml` is copied there from `plugins/SmartCopperGolems/`.
- The command is now `/cgc` (or `/coppergolemclerk`), replacing `/scg`.
- The permission is now `coppergolemclerk.admin`, replacing `smartcoppergolems.admin`.

### New
- `/cgc help` lists the commands. `/cgc help <command>` explains one. A bare `/cgc` or a mistyped subcommand shows the list.

### Changed
- Golems tidy a chest while they have the lid open, and again as the item drops in, instead of a few seconds after they leave.

## 1.3.0 (2026-10-25)

### New: see what golems will do
- **`/scg check`** while looking at a chest explains it. It shows what each sign or item-frame label means, which items its contents attract, and whether golems can use it (blocked, locked, full, or a hopper under it feeding a copper chest). It also says whether the item in your hand would go there.
- **`/scg overflow`** reports what's in the overflow chests near you and what to do about each item. The answer is one of: add a chest (with the sign label to use), fix a chest golems can't use, make room in a full chest, or nothing, because idle golems will move it.
- From the console, both commands take coordinates: `/scg check <x> <y> <z> [world]`.
- The short command is now **`/scg`** (was `/sg`). `/smartcoppergolems` still works.

### New: `disabled-worlds`
- List worlds where golems should behave as in vanilla, for example `disabled-worlds: [creative]`. Misspelled world names get a warning at startup.

### Labels
- Hanging signs just above a chest now count as labels.
- One sign line can hold several labels: `[ice][snow]`.

### Fixes
- Two golems meeting head-on in a 1-wide corridor no longer get stuck. One backs up (up to 16 blocks) to the first spot with room to step aside.
- Golems now give way on carpet and slab floors. These were treated as walls.
- A chest signed with both a label and `[Overflow]` (for example `[logs]` and `[Overflow]`) no longer makes idle golems take its logs out and put them back over and over.
- Chest tidying now respects `disabled-worlds`.
- Commands give clear errors for bad coordinates or world names. The plugin warns if a group in `config.yml` is named `overflow`, since signs can't use it: `[Overflow]` always means an overflow chest.

## 1.2.0 (2026-10-25)

### New: golems tidy the chests they use
A few seconds after a golem puts something in a chest, the chest is tidied:
- Partial stacks of the same item are merged (20 + 10 oak logs become one stack of 30). Renamed or enchanted copies stay separate.
- Like items are moved next to each other, by group in the order the groups are listed in `config.yml`, then by item. Stacks fill the chest from the first slot.

Copper chests are left alone, and so is a chest a player has open. That one is tidied after they close it.

On by default. Turn it off with `tidy-chests: false` in `config.yml`.

## 1.1.0 (2026-10-25)

### New: golems give way to each other
When a golem is stuck because another golem is in its way, one of them steps one block aside and waits for the other to pass.
- A golem with empty hands gives way to one carrying an item.
- If both carry something, or both are empty, the same golem of the pair always gives way, so they never both dodge.
- Golems busy at a chest, or just passing each other, are left alone.

On by default. Turn it off with `golems-give-way: false` in `config.yml`. In a busy sorting room, giving way didn't slow sorting down.

### Fixes
- The plugin now always reports the right version number.

## 1.0.0 (2026-10-24)

First release. Copper golems sort *similar* items into the same chest (for example birch logs into a chest of oak logs), not just identical items.
- 50 built-in item groups (logs, ores, food, fuel, records, ...), configurable in `config.yml`.
- Chest labels with item frames or signs (`[group]`, an item, a pattern or a `#tag`), plus `[Overflow]` catch-all chests.
- Golems head for the best matching chest. Items with no home go to an overflow or empty chest, or back to their copper chest.
- Idle golems fetch items out of overflow chests once a proper home exists.
