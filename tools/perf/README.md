# Performance tests

These measure how much server time copper golems cost with Copper Golem Clerk, on pluginDev.

They are separate from the in-game tests in `tools/itest`. Those check what golems do;
these measure what it costs. Both use pluginDev, so they can't run at the same time.

```
tools/perf/run-perf.sh all                 # ~2 h 45 min: everything except the stress test
tools/perf/run-perf.sh stress              # ~1 h 40 min: 0 and 100 golems, then an hour's watch for slowdowns and memory leaks
tools/perf/run-perf.sh --ref v3.0.0-paper26.3 golems --label 3.0.0   # an older version
python3 -I tools/perf/perf.py --estimate all   # what a run would do and how long, without running it
```

`run-perf.sh`:

1. Builds and deploys this tree's jar. With `--ref`, it builds that git ref instead and
   puts this tree's jar back afterwards.
2. Restarts pluginDev and waits for it to settle.
3. Runs `perf.py`.
4. Stops pluginDev if it wasn't running before.

`--no-deploy` uses the jar pluginDev already has: it skips steps 1 and 2, and starts the server only
if it isn't running. Options after the test names go to
`perf.py` (`--help` lists them):

- `--label NAME` names the results folder; `--compare FOLDER` and `--no-plugin-run FOLDER` take an earlier one.
- `--reps` (2), `--warmup` (60 s) and `--measure` (180 s) set how each point is repeated and sampled. `chests` and `soak` always run once.
- `--counts` (0,25) sets the golem counts for `golems` and `--stress-golems` (100) the count for `stress`, and for the hour's watch at its end; `--modes` (plugin,vanilla) picks the modes for the tests that have them.
- `--distances` (32), `--cauldron-distances` (32) and `--search-golems` (20) set the search, idle, cauldron and labels points.
- `--mobs` (300) sizes the `mobs` point and `--soak-minutes` (60) the hour's watch at the end of `stress`.
- `--jfr SECONDS` is under "Profiles"; `--clear` is under "When it's interrupted"; `--estimate` is at the top.
- `--force` runs even while an itest run is going or with players on pluginDev. `run-perf.sh` checks for an itest run itself and refuses before `perf.py` starts unless `--force` is given, so `--force` also works through `run-perf.sh`.

To keep a run going after you log out:

```
nohup tools/perf/run-perf.sh all >/dev/null 2>&1 &
```

## With the plugin removed

`disabled-worlds` (the `vanilla` points) only stops the plugin working in that world: its
listeners and timers still run. To see what the plugin really adds, take its jar out:

```
tools/perf/run-perf.sh --no-plugin quick --label nojar
tools/perf/run-perf.sh quick --jfr 60 --no-plugin-run ~/claude/perf-results/<the run above>
```

`--no-plugin` moves the jar to `/opt/minecraft/pluginDev/perf-aside`, restarts pluginDev, runs
the points as `nojar` and puts the jar back. If the run is killed, the next `run-perf.sh` puts
it back first (unless a newer jar has been deployed). `cauldrons`, `chests` and `soak` (the hour's watch in `stress`) are left out,
because they test the plugin itself. `--no-plugin-run` adds a table of what
the plugin adds. Points are matched by scene, ignoring `search-distance` and `avoid-cauldrons`.

## Profiles

`--jfr SECONDS` profiles each point with Java Flight Recorder, after its samples so they aren't
slowed. The summary lists the plugin methods the main thread was in: the one nearest the work,
and the outermost one (which feature asked). The `.jfr` files are kept with the results.

## CPU speed

With the normal `schedutil` setting, a light load keeps this CPU near 800 MHz. That makes
every tick slower and makes few golems look dearer than many.

`run-perf.sh` switches the CPU to full speed (`performance`) for the run and back
afterwards, even if the run fails. This affects every server on the machine while it lasts.

It needs this sudoers rule (`sudo visudo -f /etc/sudoers.d/cpupower-governor`):

```
mhardin ALL=(root) NOPASSWD: /usr/bin/cpupower frequency-set -g performance, /usr/bin/cpupower frequency-set -g schedutil
```

Without the rule, the run goes ahead at the normal setting. The summary shows which
setting was in use.

## The tests

| Test | What runs | Points | Time |
|---|---|---|---|
| `baseline` | the server with nothing built | 1 | 9 min |
| `golems` | 0 and 25 golems sorting, with the plugin and with it off for the world (`disabled-worlds`) | 4 | 36 min |
| `search` | 20 golems sorting among 1,849 chests they can't reach, out to 128 blocks: the plugin off, then `search-distance` 32 | 2 | 20 min |
| `cauldrons` | 20 idle golems with 4 `[Fuel]` chests, each holding an empty bucket, at `search-distance` 32, without and then with an empty cauldron in every chunk out to 128 blocks | 2 | 19 min |
| `idle` | 20 golems with nothing to sort beside 1,849 chests, plugin off and at `search-distance` 32 | 2 | 19 min |
| `mobs` | 300 cows and no golems: `avoid-cauldrons` on, off, and the plugin off | 3 | 27 min |
| `labels` | 20 golems sorting among 441 labelled chests and 8 labelled furnaces, `search-distance` 64, `deliver-reach` 4 | 2 | 19 min |
| `chests` | the itest `perf` suite (`many-chests-tick-time`, `many-idle-golems-scan`): pass or fail | 1 | 11 min |
| `stress` | 0 and 100 golems sorting, more than any server reports, with the plugin and with it off; then the `soak` below. Only when named | 5 | 1 h 38 min |
| `soak` | 100 golems sorting for 60 minutes, in 4 stretches: whether tick time or memory creeps up. Part of `stress`; `run-perf.sh soak` runs only this | 1 | 1 h |

`all` (about 2 h 40 min) is everything but `stress`. `quick` (about 2 h 10 min) is `baseline`, `golems` (0 and 25), `search`, `idle`, `mobs` and `labels`. The times are estimates (`--estimate` works them out for any
options). 25 golems per server is the load the plugin is optimized for. Add 75 only when you need to see whether a difference shows up at a higher load: `run-perf.sh golems --counts 0,25,75` (6 points, 54 min). After changing the chest search, or when a server with a higher search-distance reports lag, add the longer distances: `run-perf.sh search idle --distances 32,128` and `run-perf.sh cauldrons --cauldron-distances 32,128`. The first run also generates the chunks the perf area uses.

### The golems' work

Golems work in units around x 3000, z 3000, standing at y 230 on a glowstone floor, far from the itest
platforms. Each unit has:

- a waxed copper chest full of birch logs
- a hopper beside it, feeding into it
- a chest on the hopper

Golems take logs from copper chests and put them in the chests on the hoppers. The hoppers
put them back. The work never runs out and needs no commands while it's measured.

Golems get an endless, invisible Luck effect. It keeps Paper from slowing them down when no
player is near, as `arena.golem` does for the itests.

### The cauldron test

This is the worst case for the lava cauldron lookup (`CauldronIndex`). Empty buckets are
waiting in 4 `[Fuel]` chests and there is no full cauldron. So:

- every idle golem looks for a cauldron on every upkeep check
- every chunk with a cauldron in it is scanned again every 5 seconds

## Each point

A point goes through these steps (`chests` runs its itest scenarios instead):

1. Reset: units refilled, golems killed and summoned again, settings set and reloaded.
2. Warm up for 60 seconds.
3. Sample every 5 seconds for 180 seconds (`soak`: every 30 seconds for `--soak-minutes`, in 4 equal stretches with a memory reading before, between and after them).
4. Do it all again (`--reps 2`; not for `soak`).

Each test loads the same chunks for all its points, so points within a test compare
fairly. `golems` loads only the units' area. `search` and `cauldrons` load everything out
to 144 blocks.

Each sample records (the first two from `/golemperf` in GolemTestHooks, which `run-perf.sh`
builds and installs):

- every tick's length, so the summary has the p99 and the worst tick, which averages hide
- items that left golems' hands, so faster ticks from sorting less show up
- Paper's `/mspt` average over the last 5 seconds (the main number), and its maximum.
- The CPU's package temperature, its fastest core's clock speed, and the host's load. Idle
  cores drop to 800 MHz to save power. When the fastest core is slow, heat or power limits
  are holding the CPU back.
- The server process's resident memory and CPU use, read from the process because spark's output doesn't reach RCON.
- How many items the golems are holding, as a check that they're working.
- Survival's player count and tick time.

A point is marked **noisy** when more than a fifth of its samples had any of these:

- the CPU at 90 °C or more
- the fastest core below 3,300 MHz while the CPU was at 80 °C or more (at light load the
  CPU idles slow anyway)
- a player on survival
- survival over 20 ms per tick

This machine's CPU reaches 96 °C and slows to about 2.9 GHz under full load. Check the
notes before trusting a number, especially at 100 golems.

## Results

Results go in `~/claude/perf-results/<time>-<label>/`. `latest` links to the newest.

- `summary.md` has one row per point:
  - the median and 95th-percentile ms per tick
  - what the point adds over the test's own reference (0 golems for `golems`, the plugin
    off for `search`, no cauldrons at the same distance for `cauldrons`)
  - the cost per golem
  - the server's CPU use
  - the hottest the CPU got, and the lowest its fastest core's clock fell
  - any noise

  For `soak`, it shows how fast tick time and memory grew per hour, and whether it was flagged (see "Over time").
- `results.json` has every sample, for anything the summary doesn't show.

### Over time

`soak` (the end of `stress`) adds an "Over time" section: one row per stretch, with the median ms per
tick and the MB in use after it. The first row is the reading before the first stretch. Each reading
is taken after a full garbage collection (`/golemperf live` in GolemTestHooks, which stops the server
for about a second, so ticks aren't recorded meanwhile). The server process's memory can't show a leak,
because Java claims the whole heap at start. Below the table are the 10 classes whose objects took the
most extra memory between the first reading after a stretch and the last.

The summary flags two things:

- `SLOWER`: the last stretch's median is more than 10% and 0.5 ms above the first's.
- `MEMORY KEEPS GROWING`: the MB in use rose after every stretch from the first on, and the last is more than 5% and 20 MB above the first stretch's. The reading before the first stretch isn't used, because caches fill then. One stretch up and the next down is normal.

If neither is flagged, the notes say "no slowdown, no leak".

`--compare <earlier results folder>` adds a table of the points both runs measured. It
marks a point **worse** when its median is more than 10% and 0.5 ms higher.

To compare two versions, run the same tests on each (for example `--ref v3.0.0-paper26.3`
and then this tree). Compare the second with the first. 3.0.0 has no `search-distance`, so
for it only the 32-block points mean anything.

## When it's interrupted

Ctrl-C or a failure still kills the golems, takes the filler chests and cauldrons away,
puts `config.yml` back and releases the force-loaded chunks.

After a reboot or `kill -9`:

1. Check pluginDev's `config.yml` (`disabled-worlds` and `search-distance` especially).
2. Run any short test to clear leftover golems, for example
   `perf.py baseline --reps 1 --warmup 1 --measure 5`.

Leftover filler chests and cauldrons are harmless while unloaded. `--clear` on a later run
removes the whole perf area.

## Tests for the tool

`python3 -I -m unittest discover -s tools/perf` checks the parts that don't need a server
(parsing, statistics, the layout, comparing and estimating).
