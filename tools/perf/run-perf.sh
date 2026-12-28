#!/bin/bash
# Performance tests on pluginDev: build, deploy, (re)start the server, run tools/perf/perf.py.
#   tools/perf/run-perf.sh all                       # ~2 h 45 min: everything except the stress test and the soak
#   tools/perf/run-perf.sh stress                    # ~36 min: 150 golems, more than any server reports
#   tools/perf/run-perf.sh soak                      # ~1 h: 100 golems for 60 minutes
#   tools/perf/run-perf.sh golems --counts 0,25,75 --modes plugin --reps 1   # perf.py options pass through
#   tools/perf/run-perf.sh --no-deploy search        # the jar pluginDev already has
#   tools/perf/run-perf.sh --ref v3.0.0-paper26.3 golems --label 3.0.0
#                                                    # an older version, built from that tag; this
#                                                    # tree's jar is put back afterwards
#   tools/perf/run-perf.sh --no-plugin quick         # with CopperGolemClerk's jar taken out of pluginDev
#                                                    # (put back afterwards): what the plugin really adds
#   python3 -I tools/perf/perf.py --estimate all     # what a run would do, and how long, without running it
# Results: ~/claude/perf-results/<time>-<label>/ (summary.md, results.json); latest -> the newest.
# Compare with an earlier run: add --compare ~/claude/perf-results/<that run>.
# It refuses to start while an itest run is going (same server); --force runs it anyway.
# Like run-tests.sh, it needs the minecraft group and passwordless sudo
# systemctl start|restart|stop mcd.
# To keep it going after you log out:  nohup tools/perf/run-perf.sh all >/dev/null 2>&1 &
set -uo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"
deploy=1
ref=""
noplugin=0
PLUGINS=/opt/minecraft/pluginDev/plugins
case "${1:-}" in
    --no-deploy) deploy=0; shift ;;
    --ref) ref=${2:?--ref needs a git ref}; shift 2 ;;
    --no-plugin) noplugin=1; shift ;;
esac
[ $# -gt 0 ] || { sed -n '2,19p' "$0" | sed 's/^# \{0,1\}//'; exit 2; }

log() { echo "[$(date "+%F %T")] $*"; }

force=0
for a in "$@"; do [ "$a" = --force ] && force=1; done
if [ $force = 0 ] && pgrep -f tools/itest/run.py >/dev/null; then
    log "an itest run is going on pluginDev: wait for it to finish (or pass --force)"
    exit 1
fi

restart() {
    if systemctl is-active --quiet mcd; then
        log "restarting pluginDev onto the new jar"
        sudo -n /usr/bin/systemctl restart mcd || { log "couldn't restart mcd (3 starts per 10 minutes at most)"; return 1; }
    else
        log "starting pluginDev"
        sudo -n /usr/bin/systemctl start mcd || { log "couldn't start mcd (3 starts per 10 minutes at most)"; return 1; }
    fi
    log "waiting for pluginDev to come up"
    for _ in $(seq 1 60); do
        if python3 -I -c 'import sys; sys.path.insert(0, "tools/itest"); from rcon import from_properties; from_properties("/opt/minecraft/pluginDev/server.properties").cmd("list")' 2>/dev/null; then
            sleep 30  # let start-up work (world loading, BlueMap) settle before measuring
            return 0
        fi
        sleep 5
    done
    log "pluginDev didn't answer RCON within 5 minutes"
    return 1
}

was_running=0
systemctl is-active --quiet mcd && was_running=1
here="$(git rev-parse --abbrev-ref HEAD) @ $(git rev-parse --short HEAD)"
PERF_REF="jar as deployed"
# The probe (/golemperf) the numbers come from: this tree's, whatever plugin version is measured.
(cd tools/itest/hooks && ./gradlew -q build) && install -m 664 tools/itest/hooks/build/libs/GolemTestHooks-1.0.0.jar "$PLUGINS/" \
    || { log "couldn't build or install GolemTestHooks"; exit 1; }

# --no-plugin: the jar waits beside the plugins folder, and goes back however the run ends.
aside=/opt/minecraft/pluginDev/perf-aside
put_back() {
    [ -d "$aside" ] || return 0
    if ls "$PLUGINS"/CopperGolemClerk-*.jar >/dev/null 2>&1; then
        rm -f "$aside"/CopperGolemClerk-*.jar && rmdir "$aside"  # one was deployed since: never put an older one over it
        return 0
    fi
    mv "$aside"/CopperGolemClerk-*.jar "$PLUGINS/" && rmdir "$aside" && log "CopperGolemClerk's jar is back in pluginDev"
}
put_back  # left by a run that was killed

if [ $noplugin = 1 ]; then
    mkdir "$aside" || exit 1
    trap put_back EXIT
    mv "$PLUGINS"/CopperGolemClerk-*.jar "$aside/" || { log "no CopperGolemClerk jar to take out"; exit 1; }
    PERF_REF="jar removed"
    export PERF_NO_PLUGIN=1
    restart || exit 1
elif [ -n "$ref" ]; then
    tmp=$(mktemp -d "${TMPDIR:-/tmp}/cgc-perf-ref.XXXXXX")
    log "building $ref"
    git worktree add -q --detach "$tmp/src" "$ref" || { log "no such ref: $ref"; exit 1; }
    (cd "$tmp/src" && ./gradlew -q build -x test && ./gradlew -q deploy) || { log "build of $ref failed"; git worktree remove --force "$tmp/src"; exit 1; }
    git worktree remove --force "$tmp/src"
    rmdir "$tmp" 2>/dev/null
    PERF_REF="$ref @ $(git rev-parse --short "$ref")"
    restart || exit 1
elif [ $deploy = 1 ]; then
    log "building $here"
    ./gradlew -q build || { log "build failed (see above); nothing deployed or tested"; exit 1; }
    ./gradlew -q deploy || { log "deploy failed"; exit 1; }
    PERF_REF="$here"
    restart || exit 1
elif [ $was_running = 0 ]; then
    restart || exit 1
fi

# Full CPU speed while measuring: with schedutil, a light, bursty load keeps the CPU near 800 MHz,
# which slows every tick, and more golems would get faster clocks than fewer. Needs the sudoers
# rule in tools/perf/README.md; without it, the run goes ahead at the normal setting.
governor=$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null)
restore_governor() {
    [ "$governor" = schedutil ] && sudo -n /usr/bin/cpupower frequency-set -g schedutil >/dev/null && log "CPU back to schedutil"
}
if [ "$governor" = schedutil ] && sudo -n /usr/bin/cpupower frequency-set -g performance >/dev/null; then
    log "CPU set to full speed (performance) for the run"
    trap 'restore_governor; put_back' EXIT
    export PERF_GOVERNOR=performance
else
    log "CPU left at ${governor:-unknown} (couldn't switch to performance): clock speeds will follow the load"
    export PERF_GOVERNOR=${governor:-unknown}
fi

log "running: perf.py $*"
PERF_REF="$PERF_REF" python3 -I tools/perf/perf.py "$@"
status=$?
restore_governor
put_back
trap - EXIT
if [ $noplugin = 1 ] && [ $was_running = 1 ]; then
    restart
fi

if [ -n "$ref" ]; then
    log "putting this tree's jar ($here) back on pluginDev"
    ./gradlew -q build -x test && ./gradlew -q deploy && restart
fi
if [ $was_running = 0 ]; then
    log "stopping pluginDev (it was stopped before)"
    sudo -n /usr/bin/systemctl stop mcd
fi
log "done (exit $status). Results: $(readlink -f ~/claude/perf-results/latest 2>/dev/null)"
exit $status
