# Tools changelog

Changes to the developer tools in `tools/`: the in-game tests (`itest`), the performance
tests (`perf`) and the sorting board scripts (`board`). These tools aren't part of the plugin
jar. Plugin changes are in the main [CHANGELOG](../CHANGELOG.md).

Versions are the plugin release each change came out with.

## 3.5.0 (not released yet)

### New
- `run-perf.sh stress`: an optional performance test with 0 and 100 golems (`--stress-golems`), with the plugin on and off, followed by an hour with 100 golems working, measured in 4 stretches. It only runs when named and takes about 1 h 40 min.
- `run-perf.sh stress` watches for slowdowns and memory leaks: after each stretch it reads what is alive in Java memory, and the report's "Over time" section flags tick time that got slower or memory that kept growing, and lists the classes that grew most. `run-perf.sh soak` runs only that part, with the same `--stress-golems` golems (the `--soak-golems` option is gone).
- GolemTestHooks: `/golemperf live` lists what is still in use after a full garbage collection.
- `rescue`: a new scenario `rescue-from-upstairs`. A golem on a floor 12 blocks above its copper chest, with stairs down, must count as lost and walk back down.
- `tidy`: a new scenario `tidy-jukebox-playlist`. A golem delivers birch logs to a `[logs]` chest on a jukebox. On Paper 26.4 the chest's split stacks must be left alone; on 26.3, which has no jukebox playlists, they must be merged.
- `commands`: a new scenario `getmanual-console`. From the console, `/cgc getmanual` must say how to use it, and name a player who isn't online. The `help` scenario also checks that the command is listed.
- `find`: two new scenarios. `find-enchantment` searches by enchantment and must find books and gear, one level, and books only. `find-enchantment-in-shulker` must find an enchanted book inside a shulker box.

### Changed
- The `golems` performance test now uses 0 and 25 golems (was 0, 20, 50, 100, 150, 200), and `quick` uses the same counts (was 0 and 200), because 25 golems per server is the load the plugin is optimized for and no server using the plugin reports more than 50. `--counts 0,25,75` adds 75 when a higher load is needed. `all` takes about 2 h 45 min instead of 5 h. Results at the new counts can't be compared with older runs' golem points: measure the older version again with `--ref`.
- The `search`, `idle` and `cauldrons` performance tests now measure one search distance, 32, instead of several (`--distances` 32, was 32,64,96,128; `--cauldron-distances` 32, was 32,128), so each takes about 20 minutes. After changing the chest search, or when a server with a higher search-distance reports lag, run `run-perf.sh search idle --distances 32,128` and `run-perf.sh cauldrons --cauldron-distances 32,128`.
- The itest hooks plugin is built against the Paper 26.4.1 API (build 103, beta) with Gradle 9.9.4, and its Gradle wrapper checks the download's checksum.
- `tools/perf/README.md` brought up to date: how long each test takes, which tests repeat, how often `soak` samples, what `--no-plugin` leaves out, and when pluginDev is restarted and stopped.

## 3.4.2 (2026-12-24)

### New
- `reach`: two new scenarios. `deliver-high-busy-spot` sends three golems with 16 tuff each to a `[tuff]` chest at the top of a 4-high stack with one spot to stand at, and checks that all 48 go into `[tuff]` and none into `[Overflow]`. `deliver-high-spot-blocked` fences that one spot off with glass, and checks that the golem tries 3 times and then the tuff goes to `[Overflow]`, none lost.
- `reach`: a new scenario `deliver-high-leashed-mid-walk`. A golem walking birch logs to a `[logs]` chest at the top of a 4-high stack is tied to a fence post mid-walk and then untied. The walk is let go at once, with no "couldn't get within reach" give-up, and the logs still reach the `[logs]` chest.
- `cauldrons`: a new scenario `cauldron-lava-row-under-ledge`. It builds a row of lava cauldrons set into the floor under a low ledge, the middle one empty, and puts a golem on the empty one's rim. Within 90 seconds the golem must be off the row, on the floor in front, and never in a filled cauldron.
- `run.py` log lines: every parallel-phase progress line and every one-at-a-time scenario's start now begins with the whole run's position, e.g. `64% (334/524), about 124 min left`. The percentage is by expected time, taken from each scenario's time in the newest earlier run that has it (half its time limit if none does). The start line, `N scenario(s), M run one at a time: about X minutes`, is now printed for every run, not only `--changed` and `--parallel-only`, and uses the same earlier times.
- `hunt`: seven scenarios from the 2026-12-17 bug hunt check 3.4.2's hopper lines and full-chest alerts on a real server. `hunt-smelter-through-dropper` (chest, hopper, dropper, furnace) and `hunt-smelter-chest-between-hoppers` (chest, hopper, chest, hopper, furnace) check that no chest in the line is sorted into. `hunt-crafter-fills-chest` and `hunt-dropper-fills-chest` check that a chest a crafter or dropper fills from below counts as hopper-fed. `hunt-crafter-facing-away` is the control: a crafter facing away doesn't count. `hunt-alert-full-but-other-has-room` checks that a full `[logs]` chest sends no alert while another `[logs]` chest has room, and `hunt-alert-all-full-one-line` that two full `[logs]` chests get one alert naming both.
- `hunt`: three scenarios from the 2026-12-20 bug hunt check crafters and droppers beside a chest, using the real server's block states. `hunt-crafter-beside-fills-chest` (a crafter with its front facing into the chest, `orientation=west_up`) and `hunt-dropper-beside-fills-chest` (a dropper facing into it) check that the chest counts as hopper-fed, so the dirt goes to the empty chest instead. `hunt-crafter-beside-facing-up` is the control: a crafter facing up (`orientation=up_west`) fills nothing, so the dirt joins the dirt in that chest.
- `config`: a new scenario `config-command-linked`. It makes `config.yml` a symbolic link to another file, runs `/coppergolemclerk config tidy-chests false`, and checks that `config.yml` is still a link and the target file got exactly that change. It puts the files back afterwards.
- `config`: a new scenario `config-command-number-like-words`. It runs `/cgc config disabled-worlds 007 0x1f 2026-12-20` and checks the reply, that the `config.yml` line is `disabled-worlds: ['007', '0x1f', '2026-12-20']`, and that `/cgc settings` shows the three worlds as typed.
- `stats`: a new scenario `stats-partial-fit-counted-once`. A golem carries 16 birch logs to a `[logs]` chest with room for only 4, and takes the other 12 to a second `[logs]` chest. It checks that `/cgc stats` raises the count for today by exactly 16, each item counted once, not 28.
- `furnace-edge`: a new scenario `furnace-edge-input-cant-cook`. A hand-built smelter (chest, hopper, unlabelled furnace) has 12 cooked chicken in the furnace's input slot. It checks that the debug log says so once, that `/cgc check` on the furnace says so, and that the chicken stays put. `impact.py` maps the new class `LogThrottle` to the sorting suites and adds `furnace-edge` to `ChestReports`.
- `cauldrons`: two new scenarios. `cauldron-lava-nudged-along-edge` puts a golem carrying logs in a dead end beside a row of lava cauldrons, with a villager standing where it nudges the golem toward them, and checks that the golem slides out along the edge and delivers. `cauldron-lava-wedged-set-down-elsewhere` adds an iron golem filling most of the way out, so the golem can't slide past, and checks that it is set down past the obstacle and delivers.
- `stats`: two new scenarios. `stats-quick-trips-all-counted` has a golem back at the `[logs]` chest with its next 16 logs within 10 seconds, and checks that `/cgc stats` raises the count for today by exactly the 64 logs sorted. `stats-paused-golem-counted-once` runs three golems with no player nearby, so Paper pauses them, and checks that the count for today goes up by exactly the 144 logs sorted.
- `cauldrons`: a new scenario `bucket-lava-fuel-way-blocked-a-while`. The way to the `[Fuel]` chest is a one-wide corridor with a shulker in it, so a golem with a bucket it just filled with lava can't get there in time. Then the shulker goes. The scenario checks that the golem tries again and the lava bucket ends in `[Fuel]`, not `[Overflow]`.
- `furnace-edge`: a new scenario `furnace-edge-nearest-fuel-walled-off`. It sets up two `[Fuel]` chests with coal, the nearer one walled in with glass, and checks that the golem fuels the furnace from the farther one and still brings raw iron from `[Furnace Supply]`.
- `core`: two new scenarios, with no player nearby so Paper pauses the golem. `sleepy-golem-fetches` puts granite in `[Overflow]` long after the idle golem was paused, and checks that the golem still fetches it into the stone chest in its next waking spell. `sleepy-golem-feeds-furnace` puts raw iron in `[Furnace Supply]` long after that, and checks that the golem still takes it to the `[Raw Iron]` furnace.
- `edge`: a new scenario `unreachable-copper-chest-overflow-still-fetched`. One copper chest is walled in with glass and one is under a stone block, both with dirt, and the scenario checks that an idle golem still fetches granite from `[Overflow]` into the stone chest.

### Changed
- The `greet` and `lids` scenarios give the iron or snow golem fire resistance. A test platform can be in a desert, where a snow golem melts within 2 seconds, and `greet-snow-golem` failed when new scenarios moved it onto one.
- `greet-not-another-floor` no longer fails when the copper golem wanders onto the steps before it greets. From the first step up, the iron golem is only 2 blocks higher, so a visit is allowed.
- The itest hooks plugin (`tools/itest/hooks`) is built against Paper API 26.4 (build 71-alpha), the same API as the plugin. It still runs on Paper 26.3 servers.
- `arena.py`: the server directory the tests read (`server.properties`, `logs/latest.log`, the plugin's `config.yml` and `groups.yml`) can be set with the environment variable `CGC_ITEST_SERVER`. The default is still `/opt/minecraft/pluginDev`. `claims_fixture.py` follows it too. This is for running the tests against another server you start and stop yourself, such as a separate Paper 26.4 test server.
- `hunt`: a new scenario `hunt-paper-26-4-items` puts 26.4's new items (icicle, ice ball, packed ice bricks, snow bricks, polished calcite, calcite pillar, chiseled soulshale) in a copper chest and checks that golems take them to `[ice and snow]`, `[stone]` and `[nether]` chests. It is skipped on Paper 26.3, and when the server's `groups.yml` predates 3.4.2.
- Two flaky scenarios, in `lava` and `options`, are steadier (0075ca8):
  - `lava-two-golems-one-cauldron` counts each time the cauldron empties. A dripstone refill during the test used to fail it, though the second golem filling the refilled cauldron is correct.
  - `option-unlimited-fetchers` fills `[Overflow]` 3 s after the golems are summoned. A golem summoned that tick can have no path yet; it skipped the chest and started late, so the test saw only 4 fetching at once.
- `lids`: `lids-golem-frozen-mid-open` now expects the lid to close, with the plugin clearing the frozen golem's note of the open chest and logging it. Before, it checked that vanilla's stuck lid stays open.
- `lids`: a lid now counts as stuck only when one golem, or none, has held it up for 20 seconds. If a different golem starts holding that chest (or its other half), the 20 seconds start over, so a double chest kept busy by deliveries is no longer a false failure (seen in `lids-crowded-chests`). GolemTestHooks' `/golemlids` now gives each golem's `id=` (the first 8 characters of its UUID) for this. With an older hooks jar, lids are judged as before.
- `cushion-up-to-greet` gets 240 seconds instead of 150. Even at 0.75 minutes the next hello sometimes still comes before the golem sits, and it sits only after the following one, which costs another 45 seconds. Passes took 57 to 108 seconds, and one took 153 seconds and failed.
- `bucket-overflow-drip-waits` also passes when the bucket ends up in `[Fuel]` filled. The dripstone can fill the cauldron before the golem fetches the single bucket from `[Overflow]` (it may wait up to `overflow-fetch-wait-seconds` for more), and then the golem fills it at once and stores it as lava, which is right too.
- Text corrections: the board README names `groups.yml` (not `config.yml`) for the `groups:` section, the itest README gives the unit test count as over 1,400, and two `hunt` comments and a scenario description say 3.4.2 instead of 3.5.0.

## 3.4.1 (2026-12-13)

### New
- `hunt`: a new suite (`tools/itest/suite_hunt.py`) for edge cases from the 2026-12-13 bug hunt. `hunt-divider-sign` checks that a `[-]` sign isn't a label. `hunt-hopper-drains-while-tidying` checks that a hopper draining a chest while golems deliver and tidy loses or doubles no cobblestone. `hunt-cauldron-unreachable` checks that a furnace still gets coal when the only lava cauldron can't be reached. `hunt-fuel-for-unreachable-furnace` checks that no coal ends up in `[Overflow]` for a furnace no golem can reach.

### Fixed
- `golems-radius` left its far golem behind after every run, because it stands outside the area `clear()` sweeps. The scenario now kills that golem by name afterwards.
- `greet-no-way-back` no longer fails when the golem wanders off its ledge on its own later in the run (vanilla wandering). It now only checks the golem was on the ledge at the start, and that it never set off to greet from there.
- The `carry` suite counts how many items a golem holds only when the same amount is seen on two readings at least half a second apart. `carry-4` once failed by seeing vanilla's 8-item pickup in the one tick before the plugin trimmed it to 4.
- `run-tests.sh` always stops pluginDev when it ends, even if it was already running when the run started or the run fails. It used to leave pluginDev on whenever it had been running at the start.
- `cushion-up-to-greet` uses a 0.75-minute greet cooldown instead of 0.5. With 0.5 the golem often reached its cushion just as the next hello was due, so it sometimes never sat down within the scenario's time.

## 3.4.0 (2026-12-12)

### New
- `alert-far-delivery`: a new scenario in the `alerts` suite. Logs go from a copper chest to an unlabelled chest 12 blocks away with `far-delivery-alerts: 6`, and one alert names the item and the distance.
- `route-explains-the-chest-choice`: a new scenario in the `commands` suite for `/cgc route`. `impact.py` maps `RouteReport` to the commands suite.
- `config-command`: a new scenario in the `config` suite for `/cgc config`. `impact.py` maps `ConfigCommand` to the config suite.

### Changed
- Test logs show the date and time on every line: `[2026-12-12 01:23:45]`. Before, `run-tests.sh` and `run-perf.sh` showed only the time on their own lines, and the scenario results and progress lines from `run.py` (in the terminal and `output.txt`) had none. A long run's log now shows when each scenario finished.

### Fixed
- `run-perf.sh` now honours `--force`. Before, it refused while an itest run was going even with `--force`, which only `perf.py` read.
- `classify.py` now writes the board page with the item list filled in. The README said it did, but nothing did.
- The `furnace-collected-by-hopper` itest scenario places the redstone block before the hopper. Placed first, the hopper could pull an ingot before it was locked, failing the scenario under a busy run.

## 3.3.0 (2026-12-02)

### New
- `perf`: what the plugin really costs. `run-perf.sh --no-plugin` measures with the jar removed, and `--no-plugin-run` shows what the plugin adds to that (the `vanilla` points leave its listeners and timers running). Every tick's length is recorded (p99, worst tick, ticks over 50 ms) and so are items delivered per minute. `--jfr SECONDS` profiles each point and lists the plugin methods the time went to. New tests `idle`, `mobs` and `labels`, and a `quick` set. GolemTestHooks has `/golemperf` for this, and `run-perf.sh` builds and installs it.
- `cushion-greet-first` puts the cushion within 8 blocks of both the start and the iron golem. A golem with no chest stays where it said hello, and from there the old spot was 8.9 blocks away, past the range golems look for cushions in (it failed once that way).
- `cushions`: a new suite for `sit-on-cushions`. An idle golem sits on a cushion 6 blocks away; three golems and two cushions give two seated golems; a seated golem gets up when logs land in its copper chest, sorts them and sits again; with an iron golem nearby it says hello before sitting, and with a short greeting cooldown a seated golem gets up to greet again; `sit-on-cushions: false` never sits, and turning it off stands the plugin's golem up but leaves one put on a cushion with `/ride`. The platform clean-up also removes cushions.
- `books`: a new suite for enchantment sign labels. Books from a copper chest go to `[Mending]`, `[Efficiency bks]` and `[books]` chests by their first enchantment; a `[Books: Silk,` / `Aqua, Fire]` list over two sign lines takes those books; `[Bk: A-E]` and `[Bk: F*, So*-U]` take books by A-to-Z range; a far `[Bk: Protection]` beats a near `[BK: P*]`, with `[Bk: A-Z]` as the catch-all; a Smite book with no chest is returned while the Mending book behind it is still delivered.
- `tidy-enchanted-books`: a golem delivers a Mending book to a `[books]` chest of jumbled enchanted books, which end up A to Z by enchantment, lowest level first.
- Code coverage: `./gradlew test jacocoTestReport` (unit tests) and `jacocoItestReport` (the in-game tests, from the JaCoCo agent on pluginDev; see itest README, "Code coverage"). About 860 new unit tests took line coverage from 48% to 94% (branches 34% to 84%), with fake golems that have scripted pathfinders and fake GriefPrevention and LuckPerms classes. They found two bugs, both fixed: tab completion for `/cgc find` and `/cgc groups item` threw on Paper's `LEGACY_` materials, and an unreachable `find-enabled` check.
- `commands`: `storage-report` runs `/cgc storage` on a server for the first time (a full `[logs]` chest flagged FULL, `[Overflow]`, an empty chest and a copper chest's waiting items). In-game coverage showed `StorageReport` at 3%.
- `run.py` turns on `debug: true` in pluginDev's `config.yml` for the run (its checks read the debug lines) and puts the file back as it found it at the end, so pluginDev's config can stay at the shipped defaults. A dev server whose config had been replaced with one with `debug: false` failed 52 scenarios.
- `cauldrons`: `cauldron-nook-idle-keeps-away` rebuilds survival's dripstone lava farm (cauldrons sunk into the floor of a 1-high nook under pointed dripstone), throws an idle golem toward the lava until the guard turns it back, then sends it back over the cauldrons every 5 s as vanilla's wandering did: those paths must be refused. `cauldron-nook-carrying-not-held-back` is the same with the golem holding a stone: no path is refused while it holds it.
- GolemTestHooks: `/golemwalk x1 y1 z1 x2 y2 z2 tx ty tz` sends the copper golems in a box to a spot through Paper's pathfinder, the way vanilla's wandering does (coming from another plugin, it counts as the golem's own path).
- `config`: `groups-yaml-syntax-error` checks that a YAML mistake in `groups.yml` keeps the previous settings and groups (a settings change made alongside it doesn't apply either) and names the line; `groups-left-in-config` checks that groups put back into `config.yml` are ignored with a warning. The runner restores `groups.yml` as well as `config.yml` after each scenario, and `set_options(group_aliases=...)` edits `groups.yml`. `bad-group-entries`, `groups-report`, `missing-groups` and `config-name-warnings` edit `groups.yml`; `minimal-config` now loads an empty `config.yml`.
- `GroupsFileTest` and `GroupsFilePaperTest` check the move of an older `config.yml`'s groups and aliases into `groups.yml` (line for line, CRLF, settings after the groups, a broken `config.yml` left alone until fixed) and how `groups.yml` is reloaded.
- `config`: `settings-report` checks that `/cgc settings` names an old default, a misspelt setting (with the real name), a retired setting and a load warning, leaves out item groups, and explains one setting.
- `lids`: a new suite for chest lids left open. Seven scenarios keep golems busy for 4 to 6 minutes (a sorting room, crowded chests, `[Overflow]` fetching, reach, furnaces, give-way in a corridor lined with chests, greetings) and fail if any lid stays open over 20 seconds, or if a golem is more than 3 blocks from a chest vanilla says it still has open (it was sent off mid-visit). `lids-greet-between-jobs` (and `-crowd`, with 4 golems) checks that a golem idle between jobs, looking into its empty copper chest, doesn't leave to greet while the lid is up; `lids-fetch-between-jobs` and `lids-furnace-between-jobs` check the same for being sent to fetch from `[Overflow]` or to refuel a furnace. Two probes: a golem killed with its lid open (the lid closes) and one frozen with NoAI (the lid stays open: how an interrupted visit leaves a lid up).
- GolemTestHooks: `/golemlids x1 y1 z1 x2 y2 z2` lists open lids in a box and the golems vanilla still counts as holding a chest open.
- `config`: `groups-report` checks that `/cgc groups` names a group entry that matches no item, an item put in a second group (and which group golems prefer), a built-in group the config has under its older name, and a changed group, and that it shows one group and one item.
- `gestures`: a new suite for the chest animation when the plugin moves the items itself. A reach delivery to row 4, an `[Overflow]` fetch, and a furnace job (take from `[Furnace Supply]`, put into the furnace) each pass when the move happened and the golem held the matching state (`DROPPING_ITEM` or `GETTING_ITEM`) for at least 35 of the 40 ticks it's held still. `gesture-vanilla-baseline` checks the recorder against a plain vanilla delivery.
- GolemTestHooks: `/golemstates x1 y1 z1 x2 y2 z2` records every copper golem's state in a box each tick and lists the stretches since the last call.
- `cauldrons`: a new suite for `avoid-cauldrons` and refilling empty buckets from sorting. Cauldrons are set into the floor (rim level with it), as in the survival room where a golem burnt in one. Walking: a row of water, powder snow or lava cauldrons with one gap (the golem is walked round through the gap and delivers), a row with no gap (it never steps in and doesn't cross), a golem thrown at lava cauldrons 10 times (unhurt), one dropped from 4 blocks over the middle of a ring of them (set down outside it), one put inside a water cauldron (climbs out), and two golems meeting in a corridor lined with lava cauldrons. Every poll counts golems standing in a filled cauldron; any sighting or death fails. Controls: `avoid-cauldrons: false` and a vanilla-mode golem both burn. Buckets: one bucket from `[Overflow]` (with and without a `[bucket]` chest, and with the `[bucket]` chest up a 4-high stack), three with one cauldron (one is filled, two stay) or with a dripstone cauldron (two wait in `[Fuel]`), one or two from a copper chest, and the cases that still sort them (no `[Fuel]` chest, `[Fuel]` full, only an empty cauldron, `furnace-feeding: false`). Three scenarios copy the survival hopper-fed smelter: one empty bucket goes round and comes back full, two fill both cauldrons, and with the only `[Fuel]` chest on the fuel hopper an empty bucket waits in `[Overflow]` for a dripstone cauldron.
- `GroupsDocPaperTest` keeps the built-in groups list in `GROUPS.md` in step with the shipped `groups.yml` (the build fails when it's out of date; `UPDATE_GROUPS_DOC=1 ./gradlew test --tests '*GroupsDoc*'` rewrites it). `ConfigUpgradeTest` checks that an owner's groups and aliases, with comments, blank lines and commented-out lines, survive an upgrade line for line.
- `greet`: `greet-not-another-floor` puts the iron golem on a terrace 3 blocks up, with steps the copper golem could climb, and checks it isn't visited (greetings reach only 2 blocks up or down). It only fails a visit that starts below the terrace: a copper golem that wanders up the steps first is on the terrace's floor and may say hello (it failed once that way). `greet-no-way-back` puts the copper golem on a fenced 2-high ledge whose only way down is a 2-block drop, and checks it doesn't set off for the iron golem below (it couldn't climb back to work). `greet-way-back-by-steps` adds 1-block steps, and the golem goes.
- `options`: `option-unlimited-fetchers` checks that `fetchers-per-overflow-chest: 0` (no limit) lets more than 4 golems fetch from one overflow chest at once.

### Changed
- `impact.py` maps the new `UsageStats` (bStats) to `lifecycle`.
- The build bundles bStats with the Shadow Gradle plugin: `./gradlew build` and `deploy` use the shadow jar, still named `CopperGolemClerk-<version>.jar`. Unit tests set `coppergolemclerk.noUsageStats` so they never start bStats. pluginDev has bStats turned off (`plugins/bStats/config.yml`), so test runs aren't counted.
- `edge`: `fetcher-limit` expects at most 4 golems fetching from one overflow chest (the new default of `fetchers-per-overflow-chest`), not 2. It passed before only because pluginDev's old config still had 2.
- The `no_errors` check (`furnace-edge`, `lava`, `cauldrons` and others) skips the log lines `run.py` already treats as harmless. In a full run another platform summoning an item frame logged "Block-attached entity at invalid position", which failed every scenario running at the time.
- `settings-report` expects the summary's new pointer to `/cgc groups` for item groups.
- `impact.py` maps `SettingsReport` and `GroupsReport` to the `config` suite, `GolemGestures` to `gestures`, `reach` and `lids`, adds `gestures` for `FurnaceFeeder`, `OverflowFetcher` and `ReachDelivery`, and runs `lids` and `gestures` for changes to GolemTestHooks.
- `impact.py` maps the new `GolemCauldrons` to `cauldrons` and `traffic`, and adds `cauldrons` for `FurnaceFeeder`, `GolemTraffic`, `OverflowFetcher` and `SortListener`.
- `impact.py` maps `GolemGreetings` and `ChestVisits` to `greet` and `lids`, and `GolemTraffic` to `lids`.
- `SortingPaperTest`'s return tests use a golem that keeps its state (MockBukkit's doesn't), and check that a return shows the golem putting the item in.
- `bad-numbers` sets `fetchers-per-overflow-chest` to -1 instead of 0, since 0 now means no limit, and checks for the console warning.

## 3.2.0 (2026-11-10)

### New
- `greet`: `greet-stays-near-work` checks that a golem doesn't visit an iron golem that is within 16 blocks of it but more than 16 from its copper chest.
- `rescue`: `rescue-home-from-furnace-supply` checks that taking from a `[Furnace Supply]` container makes it the golem's home. `rescue-walks-back-to-furnace` checks that a lost golem walks back to its furnace. `rescue-no-home-seeks-work` checks that a golem with no home walks to a work place up to 64 blocks away.
- `edge`: `group-alias-signs` checks that `[mechanisms]` and `[cooking]` signs take the groups their `group-aliases` point to. `group-alias-warnings` checks the console warnings for an alias that points to a missing group, and for one that is already a group's name.
- `commands`: `check-says-more-specific-chest-wins` checks that `/cgc check` and `/cgc label` say golems take copper ingots from a `[*copper*]` chest to a nearby `[ingots and gems]` chest, and how to keep them. It also checks that a chest with no rival says nothing of the kind.

### Changed
- `greet-interrupted-by-work`: the iron golem now stands within 16 blocks of the copper chest, so the visit can start now that greetings stay near work.
- `greet`: `greet-other-dies-on-the-way` also checks that the end of the visit is logged and that the golem walks back to its copper chest. `greet-unreachable` looks for the new "stopped going to say hello" log line.
- `run.py` sets clear weather (`weather clear 1000000`) at the start of every run. Rain hurts snow golems and made `greet-snow-golem` fail once.
- `work-order`: `take-out-after-sorting` is now `take-out-before-sorting`. It checks that the golem takes finished items out of the furnace before it takes any logs from the copper chest, then sorts them.
- Updated the `itest` scenarios for the optional `[radius]` on `/cgc find` and `/cgc golems`, for the furnace-output hopper minecart (#130), and for the new `/cgc find` chunk message.
- The `itest` test hooks plugin builds against Paper API 26.3 build 244.

### Fixed
- `furnace-collected-by-hopper-minecart` put the minecart over a hole, so it fell out of the arena and the test always failed. It now sits on a block.
- The music disc scenarios put one disc in each slot, so a stack can't hide a miscount.
- The `/cgc help` scenario expects the `[radius]` argument.

## 3.1.0 (2026-11-05)

### New
- New tool `tools/perf` (see its [README](perf/README.md)). It measures how much server time
  golems cost, with the plugin off and at each `search-distance`, and compares versions. It
  changes nothing in the plugin.
- `run-tests.sh` builds the plugin, deploys it to the dev server, starts or restarts the server, runs the tests and stops the server again if it was off. Modes are `smoke`, `quick`, `changed` and `full`, and `--no-deploy` reuses the jar already deployed.
- Every `run.py` run saves its results under `~/claude/itest-results/`, with `output.txt` and `summary.json` per run and a `latest` link. `ITEST_RESULTS` changes the folder.
- `run.py smoke` runs a short list of quick scenarios (`impact.SMOKE`) as a sanity check (#103).
- `run.py --changed[=ref]` runs the suites that exercise the files your branch changed, plus the smoke set and the scenarios the branch adds or edits. `--parallel-only` leaves out the one-at-a-time scenarios (#103).
- New suites `distance` (`search-distance`, including a value that isn't a multiple of 16) and `work-order` (furnace upkeep before sorting).
- Regression scenarios for 3.1.0 fixes.

### Changed
- `run.py` refuses unknown options. Before, `--help` started a full run.
- A stopped run (Ctrl-C or SIGTERM) still restores `config.yml`.
- Manual scenarios that a branch edits still run only when named.
- The `itest` README is now the one place for test instructions, and the separate runbook is folded into it.

### Fixed
- Many flaky scenarios made steadier (#102, #112). Mid-walk checks poll faster, carries are longer instead of using slow golems, and furnace and supply layouts are walled off from golem pathing.
- Tests survive blocks left over from earlier runs, count only the golems the limit counts, and read only the log lines from their own test platform.
- `tools/perf`: the run uses full CPU speed (performance governor) and restores it afterwards. It reads the server's count reply reliably and reports Paper's real version.

## 3.0.0 (2026-11-02)

### New
- New suites `limits`, `furnace-edge`, `furnace-refill`, `furnace-trips`, `overflow-hopper`, `lava` and `edge30`.
- New tuning harness (`tune.py` and the `tuning` suite) that measures furnace behavior, including fuel still burning and wasted burn.
- `cfg_upgrade_test.py` tests config upgrades, including a config that can't be written.
- The `furnace` suite covers `[Fuel]` chests, fuel order, burn-out and the `/cgc check` report.

### Fixed
- Steadier scenarios for overflow fetch, furnace refill, the cauldron-emptied test and the walled supply.

## 2.6.2 (2026-10-31)

### Changed
- Updated the `find` scenarios for the `Also nearby` line of `/cgc find`.

## 2.6.0 (2026-10-30)

### New
- New suites `finder`, `alerts`, `rescue`, `portals`, `filters`, `labels`, `stats`, `destinations`, `carry`, `find`, `claims` and `edge26`.
- `claims_fixture.py` sets up test claims for the `claims` suite.
- Pinned scenarios (`place=`) run at a fixed spot in the arena.
- Perf scenarios for status labels (60 labelled golems) and destinations (363 barrels).

### Changed
- Timing-sensitive scenarios (`vanilla-switch-mid-sidestep` and four more) run on their own.

### Fixed
- The RCON client joins replies that span several packets, so long command output is no longer cut off.
- `find-many-shulkers-time` keeps each command under the RCON size limit.

## 2.5.0 (2026-10-28)

### New
- New suites `reach`, `modes` and `greet`.
- Tests only kill the iron and snow golems on their own test platform.

## 2.4.1 (2026-10-28)

### Changed
- Added a test that trapdoor avoidance survives a server restart.

## 2.1.0 (2026-10-26)

### New
- New suite `dimensions` tests golems in the Nether and the End.
- Test for a give-way side pocket with no floor.

## 1.3.0 (2026-10-25)

### New
- New suites `commands` and `traffic` (narrow corridors, wide corridors, doorways, long corridors).
- Tests for several labels on one sign line, hanging signs and a two-line sign that mixes a group and an item.

### Fixed
- The `config` tests wait for the server's async log before reading it.

## 1.2.0 (2026-10-25)

### New
- New suite `tidy`.

## 1.0.0 (2026-10-24)

### New
- New tool `tools/itest`. `run.py` places chests, signs and golems on a dev server over RCON, checks the results and cleans up. It takes suite or scenario names, `--list` and `--keep`. A small test hooks plugin supports it.
- Suites `core`, `world`, `setup`, `edge`, `options`, `config`, `conflicts`, `lifecycle`, `scenes` and `perf`. Any unexpected error in the server log fails a scenario.
- New tool `tools/board`: `classify.py` and `to_config.py` generate the item groups in `config.yml` from the Golem Sorting Board's categories. Output is deterministic, and raw ore blocks group with ores.
