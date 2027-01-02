# In-game scenario tests

This README is the one place the test instructions live. Change it in the same PR as
anything that changes how tests are run, chosen or reported (`run.py`, `run-tests.sh`,
`impact.py`, `results.py`, suites, timings).

`run.py` tests CopperGolemClerk on the pluginDev server over RCON.

- Each scenario gets its own walled, glowstone-lit platform at x=-500, y=150. Platforms are
  80 blocks apart along z, so golems in different scenarios can't see each other's chests.
- Chunks are force-loaded, so no player needs to be nearby.
- The runner places chests, signs, frames and items, and summons copper golems.
- It polls chest contents until every check passes or time runs out.
- Then it removes everything, including the force-loads.

```
python3 -I tools/itest/run.py smoke               # quick sanity check, ~3 min
python3 -I tools/itest/run.py --changed --parallel-only   # smoke + what this branch touches, ~15-35 min
python3 -I tools/itest/run.py --changed           # the same with the one-at-a-time scenarios, up to ~2 h 10 min
python3 -I tools/itest/run.py                     # everything except manual scenarios (~2 h 10 min)
python3 -I tools/itest/run.py core world          # suites or scenario names (substring match)
python3 -I tools/itest/run.py server-restart      # manual: asks you to restart the server
python3 -I tools/itest/run.py soak                # manual: ~10-minute soak test (soak-hopper-stream)
python3 -I tools/itest/run.py smelter-replica     # manual: the three smelter-replica scenarios, 6 minutes each; prints trips and idle furnaces
python3 -I tools/itest/run.py work-order-balance-0 work-order-balance-1 work-order-balance-3 \
    work-order-balance-6 work-order-balance-12   # manual, ~30 min: furnace-jobs-before-sorting at each value; prints log wait and furnace idle time
python3 -I tools/itest/run.py --list              # what each scenario checks
python3 -I tools/itest/run.py --keep              # leave the arenas up to inspect
```

## Running tests yourself

`tools/itest/run-tests.sh` does the whole job in one command:

1. Builds the plugin from the checkout it's in.
2. Deploys it to pluginDev.
3. Starts (or restarts) the server and waits for it to answer.
4. Runs the tests.
5. Stops the server again when it ends, even if it was running before or the run fails.

The last line it prints says where the results were saved.

```
tools/itest/run-tests.sh smoke        # ~3 min: one or two scenarios per feature
tools/itest/run-tests.sh quick        # smoke + what this branch changes (--changed --parallel-only), ~15-35 min
tools/itest/run-tests.sh changed      # the same with the one-at-a-time scenarios, up to ~2 h 10 min
tools/itest/run-tests.sh full         # everything except manual scenarios, ~2 h 10 min
tools/itest/run-tests.sh core reach   # suites or scenario names (any part of a name matches)
tools/itest/run-tests.sh --no-deploy smoke   # test the jar pluginDev already has
```

It needs the `minecraft` group (to deploy and read pluginDev's RCON password) and
passwordless `sudo systemctl start|restart|stop mcd`.

Performance tests measure what golems cost in server time, not what they do. They are a
separate set: see [tools/perf/README.md](../perf/README.md). They also use pluginDev, so
they can't run alongside these.

### Another server

`run.py` reads everything from `/opt/minecraft/pluginDev` unless `CGC_ITEST_SERVER` names another server directory. Use it to test against a server you start and stop yourself, such as a separate Paper 26.4 test server. `run-tests.sh` always uses pluginDev, so with another server copy the jar into its `plugins/` and restart it yourself.

```
CGC_ITEST_SERVER=/path/to/server python3 -I tools/itest/run.py core reach   # no arguments = the full run
```

The server needs the same `level-name` (`pluginDev_world`) and RCON enabled. For the suites that use them it also needs GolemTestHooks, GriefPrevention and LuckPerms. `claims_fixture.py` follows `CGC_ITEST_SERVER` too.

### Before you start

- **Test the right code.** The script tests the checkout it lives in. For a feature
  branch, run it from that branch's working copy, not the release branch's.
- **Nobody should be on pluginDev.** The run restarts it.
- **One run at a time.** Two runs on the same server spoil each other's results.
- **Three starts per ten minutes.** pluginDev's service refuses a fourth start within ten
  minutes. If the script says it couldn't start or restart `mcd`, wait and run it again.
- **bStats is off on pluginDev** (`enabled: false` in `plugins/bStats/config.yml`), so test
  runs aren't counted in the plugin's public usage statistics. Keep it that way.
- The survival server isn't touched, but it shares the machine, and a run doesn't watch the
  host's load. Heavy work alongside one (a big build, a BlueMap render) can slow golems enough
  to fail timed scenarios. (Only `tune.py`, the tuning tool, records the host's load and the
  server's tick time while it runs.)

### Long runs

To keep a run going after you log out, start it with nohup (or run it inside tmux, so you
can come back to it):

```
nohup tools/itest/run-tests.sh full > /dev/null 2>&1 &
```

Watch it with `tail -f ~/claude/itest-results/latest/output.txt`. Ctrl-C stops watching,
not the run.

To stop the run early:

```
pkill -TERM -f 'tools/itest/run.py'
```

The run then restores pluginDev's `config.yml` and `groups.yml` and saves the results of every scenario that
finished. The rest are `NOT RUN`. The script always stops pluginDev when it ends, even if it was already running at the start.
Don't use `kill -9`, which skips all of this.

## Results

Every `run.py` run saves its results in `~/claude/itest-results/<date>-<time>-<what>/`.
`ITEST_RESULTS` overrides the folder. `~/claude/itest-results/latest` points at the
newest. Older runs are kept.

- `output.txt` is everything the run printed. Each line starts with the date and time,
  `[2026-12-12 01:23:45]`. Its plain summary line comes just before the `Results saved in`
  line, e.g. `412/414 passed, 0 skipped, in 168.3 min`.
  - Every run starts with `N scenario(s), M run one at a time: about X minutes`.
  - Each progress line and each one-at-a-time scenario's start begins with the run's position,
    e.g. `64% (334/524), about 124 min left: running option-allow-empty-off on its own ...`.
  - The percentage is by expected time, not by count: the parallel phase is about 5% of a
    full run's time but 64% of its scenarios. Each scenario is expected to take as long as in
    the newest earlier run that has it (`summary.json` in `~/claude/itest-results`, newest 30
    runs), or half its time limit if no run has it.
- `summary.json` holds:
  - the status (`running`, `finished` or `interrupted`), when it ran and the arguments
  - the git branch and commit, and whether it had uncommitted changes
  - the plugin jar's file name and sha256, and the Paper build
  - totals per status
  - every scenario, with its status, seconds and checks. For failures it also has the
    plugin's log lines for the scenario's platform.

Scenario status is `PASS`, `FAIL`, `SKIP`, or `NOT RUN` when the run was stopped first.
A stopped run (Ctrl-C or SIGTERM) still restores `config.yml` and `groups.yml` and saves what finished.

A quick look from the shell:

```
# the headline: status, totals, commit, jar
jq '{status, totals, minutes, git, plugin_jar}' ~/claude/itest-results/latest/summary.json
# just the failures, with their failed checks
jq '.scenarios[] | select(.status=="FAIL") | {name, checks: [.checks[] | select(.ok|not) | .text]}' \
  ~/claude/itest-results/latest/summary.json
```

To have Claude go through the results, ask it to "read the latest test results". It reads
`latest/summary.json` (and `output.txt` if it needs more) and checks which commit and jar
were tested. Then it says whether each failure is a plugin bug or a test-timing problem.

### When something goes wrong

| You see | What it means / what to do |
|---|---|
| `build failed` | The code doesn't compile or a unit test failed. Nothing was deployed or tested. The Gradle output above it says which. |
| `couldn't start mcd` / `couldn't restart mcd` | The 3-starts-in-10-minutes limit. Wait ten minutes and run again. |
| `pluginDev didn't answer RCON within 5 minutes` | The server didn't come up. See `/opt/minecraft/pluginDev/logs/latest.log`. |
| `unknown option(s)` | A typo in an option. Unknown options are refused (an unknown one used to start a full run). |
| A scenario fails in a big run but passes on its own | Probably timing under load. Re-run it by name (`run-tests.sh <name>`). If it keeps failing, it's real. |
| `note: checking N scenario(s) took 25s this round` | One round of checks took longer than 10 seconds. Scenarios that act while a golem walks (break a chest, kill the golem) can miss their moment and fail. Something is slow: RCON, or a very busy server. |
| The machine rebooted, or `kill -9` was used, mid-run | The results are cut off. pluginDev's `config.yml` may still have a test setting, and test golems and force-loaded chunks may be left around x=-500. Check the config against the shipped defaults and clear the leftovers. The next run that reuses a platform clears it too. |

## Which tests to run

| When | Command | Time |
|---|---|---|
| After every change | `run.py smoke` | ~3 min |
| Before opening a PR | `run.py --changed --parallel-only` | ~15-35 min |
| Before merging a PR that touches sorting code | `run.py --changed` | up to ~2 h 10 min |
| Before a release | `run.py` (full) | ~2 h 10 min |

`smoke` is the list `impact.SMOKE`: one or two quick scenarios per feature, almost all
run in parallel.

`--changed` works in four steps:

1. It compares the branch with its release branch (`origin/release/<version>`, or
   `--changed=<ref>`).
2. It maps each changed file to the suites that exercise it (`impact.SOURCE_SUITES`).
3. It runs those suites, the smoke set, and every scenario the branch adds or edits (manual ones only when named).
4. It lists files with no mapping, so the table can be extended.

Two mapping rules:

- A `config.yml` change that only touches comments maps to no suites (only the smoke set runs). ConfigDocsTest covers it.
- `CopperGolemClerk.java` maps to the options and config suites only when the change reads
  settings.

`--parallel-only` leaves out the scenarios that run one at a time, except ones the branch
edits. Those scenarios change server-wide settings, so they can't share the server.

Add `--list` to any of these to see what would run without running it.

Exit code 0 means all passed. On failure, the run prints each check and the plugin's debug
log lines for that scenario's area. The runner turns on `debug: true` in pluginDev's
`config.yml` for the run and puts the file back as it found it afterwards, so pluginDev's
config can stay at the defaults. Any unexpected
error or exception in the server log during a scenario fails it.

## Suites

| Suite | What it covers |
|---|---|
| core | groups, frame and sign labels, plurals, most-specific chest, overflow, returns, fetching, golems far from players (`sleepy-golem-fetches`, `sleepy-golem-feeds-furnace`: a paused idle golem still fetches and feeds in its next waking spell) |
| world | the world changing mid-task: chests or signs destroyed or edited, golem killed, chunk unloaded, double chest split |
| setup | blocked chests, trapped chests and barrels, enchanted items, partial deliveries, crowds |
| edge | locked chests, hoppers, shulker/bundle contents, odd sign text and placement, renamed groups and `group-aliases`, range limits, fetch limits, copper chests no golem can reach or open not stopping `[Overflow]` fetching (`unreachable-copper-chest-overflow-still-fetched`) |
| scenes | whole sorting rooms end to end; a manual 10-minute soak |
| conflicts | other plugins deciding where golems may put things (needs GolemTestHooks) |
| commands | `/cgc check` on chests (including when a more specific chest wins), `/cgc route`, `/cgc overflow`, `disabled-worlds` |
| config | broken configs: unknown entries, bad values, YAML errors, minimal config, console commands, the `/cgc settings` and `/cgc groups` reports, `/cgc config` (`config-command`, `config-command-linked` for a symbolic-link `config.yml`, and `config-command-number-like-words` for world names that look like numbers or dates) |
| books | sign labels naming an enchantment (`[Mending]`, `[Efficiency bks]`, `[Books: Silk, Aqua]` over two lines, ranges like `[Bk: A-E]`) send enchanted books to their own chests; a homeless book doesn't block the others |
| tidy | golems tidy chests they deliver to (while the lid is open): stacks merged, like items together, enchanted books A to Z then by level, option off; a chest on a jukebox is left alone on Paper 26.4 and tidied on 26.3 (`tidy-jukebox-playlist`) |
| options | each config switch changes what golems do |
| lifecycle | reloads mid-task, reload spam; manual server restart |
| perf | hundreds of chests in range, many golems: tick time stays healthy |
| dimensions | sorting, overflow, fetching, returns, giving way and `/cgc check` in the Nether and the End |
| reach | chests stacked above vanilla's reach: delivering and taking with `deliver-reach` / `take-reach` raised, and at the default; a delivery spot another golem is on, one no golem can get to, and a golem tied to a fence post mid-walk (the walk is let go at once) |
| cushions | idle copper golems sitting on cushions: sitting down, one golem per cushion, getting up for work and sitting again, greetings first (and getting up to greet), `sit-on-cushions: false`, turning it off stands golems up but not one put there with `/ride` |
| greet | idle copper golems greeting iron and snow golems: cooldown, not while sorting, off, vanilla mode, unreachable, another floor, no way back, crowds, work interrupting a visit, a golem that dies on the way, no visits far from the copper chest |
| limits | `max-golems-per-claim` / `claim-blocks-per-extra-golem`: the newest golem over a limit sorts like vanilla and the owner is told; each claim on its own, admin claims, bigger claims get more, under the limit, unclaimed land not limited, vanilla-mode golems not counted, the removed `max-golems-outside-claims` warned about, bad values |
| work-order | what an idle golem does first: furnace upkeep (including taking out finished items) before sorting, `furnace-jobs-before-sorting` (1, and 0 for the old order); manual `work-order-balance-<n>` benchmarks for choosing its default |
| distance | `search-distance` above 32: golems finding, walking to and moving items for chests, copper chests, `[Overflow]` chests and furnaces past vanilla's range |
| lava | lava bucket fuel, a cauldron dripping lava refills, `furnace-lava-min-items`, and cauldron search range |
| furnace, furnace-edge, furnace-trips, furnace-refill | furnace feeding, fuelling and taking out, mid-job changes, fewer fuller trips, `furnace-refill-below` and `furnace-wait-seconds`; a walled-off nearest `[Fuel]` chest is passed over for the next one (`furnace-edge-nearest-fuel-walled-off`) |
| modes | golems switched to vanilla (sort like vanilla, no marker), antenna markers through switches, unloads and statues; iron and snow golems untouched |
| alerts | full-chest and filling-[Overflow] alerts: the chest and item named once, no alert when there's room, `full-chest-alerts` and `overflow-alert-percent`; far deliveries to an unlabelled chest (`far-delivery-alerts`) |
| carry | `carry-amount`: bigger loads per trip, stack-size caps, fetching from [Overflow], out-of-range values |
| claims | GriefPrevention claims: alerts go to the claim owner, lost-golem teleport by owner permission, `/cgc stats` counted per owner |
| destinations | barrels and shulker boxes as destinations (`destination-containers`): labels, contents, blocked lids, reach, full-container alerts |
| filters | `[Only <group>]` filters on copper chests: only matching items are taken, two filter lines, `/cgc check`, returns skip filtered chests |
| find | `/cgc find`: items, groups, patterns and tags, enchantments (books and gear, one level, books only, inside shulker boxes), shulker contents, other containers, radius, a radius argument (and `find-max-radius` not limiting the console), the note on unloaded chunks, off switch, related-name hints |
| finder | `/cgc golems`: loaded and unloaded golems, last-seen spots, a radius argument (counted per axis, like find), killed golems forgotten, positions saved to `golems.yml` |
| labels | status labels over golems (bamboo in hand): what they say, off switch, removed with the golem, tick time with many |
| overflow-hopper | hopper-fed [Overflow] chests: golems wait for `overflow-fetch-min` or `overflow-fetch-wait-seconds`; chests no hopper feeds are emptied at once |
| portals | `avoid-portals`: golems stay out of Nether portals unless the option is off or they're in vanilla mode |
| rescue | lost or stuck golems (`rescue-lost-golems`): walking back to their home (copper chest, furnace, `[Furnace Supply]`), alerts, teleport home, adopting a new home, golems with no home seeking work |
| stats | `/cgc stats` counts deliveries and saves them to `stats.yml`; a delivery split between two chests is counted once per item (`stats-partial-fit-counted-once`); quick back-to-back trips are all counted, and golems Paper pauses far from players are counted once (`stats-quick-trips-all-counted`, `stats-paused-golem-counted-once`) |
| lids | chest lids left open: busy rooms, fetching, reach, furnaces, give-way corridors and greetings soak for minutes while every lid on the platform is sampled; one open over 20 s fails, naming the golem still holding it (needs GolemTestHooks) |
| cauldrons | `avoid-cauldrons`: golems never step into a cauldron of lava, water or powder snow set into the floor (walking past, pushed, dropped in, giving way, with the setting off and in vanilla mode as controls); empty buckets from `[Overflow]` or a copper chest refilled at a lava cauldron for `[Fuel]`, and when they're sorted instead; a lava bucket whose way to `[Fuel]` is blocked for a while is still taken there on a later try; the survival hopper-fed smelter; a golem on an empty cauldron's rim in a row of lava cauldrons under a low ledge; a golem nudged toward the cauldrons in a dead end slides out along the edge, and one that can't is set down on a different block |
| gestures | the chest animation for moves the plugin makes itself: reach deliveries, [Overflow] fetches, furnace takes and puts, with a vanilla delivery as the control (needs GolemTestHooks) |
| traffic | `golems-give-way`: golems meeting in corridors and doorways step aside or back out, avoiding fire, cobwebs and holes |
| tuning | manual (never in a full run): furnace-feeding layouts that measure items cooked, trips and idle time; run by `python3 -I tools/itest/tune.py <batches.json> <results.jsonl>` (the docstring has the batch format) |
| edge26, edge30 | extra edge cases for `carry-amount` and `/cgc find` (edge26), and for furnaces, lava and hopper-fed [Overflow] chests (edge30) |
| hunt | edge cases from the 2026-12-13, 2026-12-17 and 2026-12-20 bug hunts: a `[-]` divider sign, a hopper draining a chest while golems deliver and tidy, a lava cauldron no golem can reach, fuel for a furnace no golem can reach, smelter lines through a dropper or a chest between hoppers, chests a crafter or dropper fills from below, chests a crafter or dropper beside them fills (and a crafter facing up that doesn't), and full-chest alerts with two `[logs]` chests; and (3.4.2) `hunt-paper-26-4-items`, which checks that Paper 26.4's new items go to `[ice and snow]`, `[stone]` and `[nether]` chests (skipped on Paper 26.3 or with a `groups.yml` older than 3.4.2) |

Scenarios that change something server-wide (config, reloads, tick timing) run one at a
time after the others. The runner restores `config.yml` and `groups.yml` after each.

## Reading containers in a check

Count items with `c.count(name, item)`. It uses `execute if items`.

To see one slot, use `slot(c, name, n)` from `suite_furnace`. Furnace slots are 0 input,
1 fuel and 2 output. It asks for that slot alone with `data get block ... Items[{Slot:<n>b}]`.

Don't parse a whole `data get block ... Items`. The server cuts long output short
(`{Slot:...`), so anything after the first item or two goes missing. Until 3.1.0 `slot()`
did that, and a furnace with input in slot 0 always read as having no fuel.

## Checking the server log

Scenarios run side by side, so `c.log_lines()` holds every platform's lines. To react to
what this scenario's golem did, use one of these:

- `c.cell_lines()`: only lines with a coordinate on this platform.
- `logged(c, text)` from `suite_furnace_edge`, which uses `c.cell_lines()`.

Until 3.1.0 `logged()` read the whole log. One golem's "waits up to" set off the triggers
of every waiting scenario, which broke a supply chest or killed a golem before it had
picked anything up. `c.log_lines()` is fine for warnings from scenarios that run `alone`.

## Minecarts in a scenario

Minecarts ignore `NoGravity`. A cart summoned over a hole drops out of the arena within a
second, and the plugin never sees it. Put a block under it and add that block to
`c.cleanup`, as `furnace-collected-by-hopper-minecart` does. Until 3.2.0 that scenario
removed the floor under the furnace and always failed.

## Golems near and far from players

Paper only runs a mob's AI in short bursts (about 100 ticks a minute) when no player is
within the activation range and the mob isn't moving. The range is set in `spigot.yml`
(32 blocks for golems).

Test golems get an invisible, endless Luck effect. Paper treats that as a reason to keep a
mob active, so they behave as if a player were nearby. `golem(dx, dz, awake=False)` leaves
the effect out. The `sleepy-golem-*` scenarios test the far-from-players case.

## GolemTestHooks

`hooks/` is a tiny test-only plugin. It pretends to be another plugin deciding where
golems may put items, keyed on the block under a chest. It only acts inside the test arena
(x < -400, y >= 140).

It also adds `/golemlids x1 y1 z1 x2 y2 z2`, which lists the open chest, barrel and shulker
lids in a box (vanilla's opener count and the `Lidded.open()` flag) and the copper golems
there that vanilla still counts as holding a chest open. It reads server internals by
reflection, so a new Paper version may break it.
Each golem line carries `id=` and the first 8 characters of the golem's UUID, so the `lids`
suite can tell one golem from another; rebuild the hooks jar and copy it to the plugins
folder, or an older jar leaves the suite unable to tell golems apart.

`/golemstates x1 y1 z1 x2 y2 z2` records the state of every copper golem in a box each tick
(`IDLE`, or the chest animation: `GETTING_ITEM`, `DROPPING_ITEM` and their `_NO_ITEM`
forms). The first call starts watching; each call lists the stretches that ended since the
last one as `STATE ticks`, then `NOW STATE ticks` for any still going.

`/golemwalk x1 y1 z1 x2 y2 z2 tx ty tz` sends every copper golem in a box to a spot through
Paper's pathfinder, as vanilla's wandering does. Coming from another plugin, the walk counts
as the golem's own (not a CopperGolemClerk job), which the cauldron keep-away scenarios rely on.

`/golemperf` records tick lengths, deliveries and profiles for `tools/perf` (see its README).
It does nothing until `/golemperf on`.

`/golemperf live` runs a full garbage collection and lists what is still in use: `live BYTES:` and then
the 60 classes taking the most, and every CopperGolemClerk class, as `name=objects/bytes`. The server
stands still for about a second. `tools/perf` uses it to look for memory leaks.

Build it with `./gradlew build` in `hooks/` and copy the jar to pluginDev's plugins
folder. Without it the `conflicts`, `lids` and `gestures` suites, and the cauldron
keep-away scenarios, are skipped.

## Code coverage

Unit tests: `./gradlew test jacocoTestReport`, then open
`build/reports/jacoco/test/html/index.html`.

In-game tests: give pluginDev the JaCoCo agent for the run with a systemd drop-in, for example
`/etc/systemd/system/mcd.service.d/coverage.conf`:

```
[Service]
Environment="JVM_MISC=<the unit's JVM_MISC> -javaagent:/opt/minecraft/pluginDev/coverage/jacocoagent.jar=destfile=/opt/minecraft/pluginDev/coverage/itest.exec,append=true,includes=com.exigentsol.coppergolemclerk.*"
```

(`jacocoagent.jar` is inside `org.jacoco.agent-<version>.jar` in Gradle's cache.) Run
`systemctl daemon-reload`, run the tests (the data is written when the server stops), then
`./gradlew jacocoItestReport -PitestExec=<the .exec file> -PitestClasses=<dir>` for the
report, in `build/reports/jacoco/itest/html/index.html`. Paper changes plugin classes as it
loads them, so the report needs the classes exactly as the agent saw them: add
`classdumpdir=<dir>` to the agent's options and pass that folder as `-PitestClasses`
(classes built from the same commit don't match). A JaCoCo `.exec` written that way can't be
merged with the unit tests' data for the same reason; report them separately. Remove the
drop-in and reload afterwards.

## Unit tests

`./gradlew test` in the project root runs the JUnit tests (over 1,400). They need no server:
most run the plugin on MockBukkit, a fake Paper server, and cover about 94% of the plugin's
lines (`./gradlew test jacocoTestReport` for the report). MockBukkit has no pathfinder, so
the tests that walk golems use small fake golems with scripted pathfinders (`DisplayGolem`,
`PathGolem`, `ScriptGolem`, `WalkGolem` in `src/test`), and fake GriefPrevention and
LuckPerms classes (`src/test/java/me/ryanhamshire`, `src/test/java/net/luckperms`) stand in
for those plugins. What only a real server shows (real paths, timing, chunk loading) is what
these in-game tests are for.

MockBukkit quirks the tests work around: `Block.getLocation()` hands out one shared Location
(real Paper returns a new one), entities aren't on the ground until `setOnGround(true)`,
`getTargetBlockExact`, `Mob.getPathfinder` and a golem's height aren't implemented, and an
unimplemented call shows up as a skipped test, which the build turns into a failure.

## RCON access

`run.py` reads `server.properties` in the server directory (`/opt/minecraft/pluginDev`, or
`CGC_ITEST_SERVER`) for the RCON port and password, so run it as a user in the `minecraft` group. It uses the Python standard library only.
