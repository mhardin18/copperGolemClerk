"""How far a run has got, for run.py's log lines: "37% (192/524), about 80 min left".

The percentage is by expected time, not by count: a full run starts 330-odd scenarios in
parallel that are done in about 6 minutes, then runs about 190 one at a time for about two
hours, so by count it would say 64% after 6 minutes. Each scenario is expected to take as
long as it did in the newest earlier run that has it (from the summary.json files in
~/claude/itest-results), or half its time limit if no run has it yet.
"""
import glob
import json
import math
import os
import time

from results import RESULTS

LOOK_BACK = 30              # newest summary.json files read for past times
PARALLEL_FALLBACK = 12 * 60  # the parallel phase when no earlier run has any of its scenarios
BUILD_PER_PLATFORM = 0.2    # seconds to build each parallel platform
ALONE_OVERHEAD = 3          # seconds a one-at-a-time scenario costs beyond its own time (build, reload)


def past_seconds(results_dir=RESULTS, look_back=LOOK_BACK):
    """Scenario name -> seconds it took in the newest earlier run that has it (passed or failed)."""
    seen = {}
    paths = sorted(glob.glob(os.path.join(results_dir, "2*", "summary.json")), reverse=True)[:look_back]
    for path in paths:
        try:
            with open(path) as f:
                scenarios = json.load(f).get("scenarios") or []
        except (OSError, ValueError, AttributeError):
            continue
        for s in scenarios:
            if isinstance(s, dict) and s.get("status") in ("PASS", "FAIL") and s.get("name") not in seen:
                seen[s["name"]] = s.get("seconds") or 0
    return seen


class Progress:
    """The run's position. parallel and alone are run.py's [(index, scenario)] lists."""

    def __init__(self, parallel, alone, past=None):
        past = past_seconds() if past is None else past
        self.count = len(parallel) + len(alone)
        self.parallel_count = len(parallel)
        known = [past[s["name"]] for _, s in parallel if s["name"] in past]
        if not parallel:
            self.parallel_weight = 0.0
        elif known:
            # The phase lasts as long as its slowest scenario, plus building the platforms.
            self.parallel_weight = max(known) + BUILD_PER_PLATFORM * len(parallel) + 30
        else:
            self.parallel_weight = float(PARALLEL_FALLBACK)
        self.weights = {i: past.get(s["name"], s["timeout"] / 2) + ALONE_OVERHEAD for i, s in alone}
        self.total = self.parallel_weight + sum(self.weights.values())
        self.parallel_done = 0
        self.alone_done = set()

    def parallel(self, finished):
        """finished of the parallel scenarios are done."""
        self.parallel_done = min(finished, self.parallel_count)

    def finished(self, i):
        """The one-at-a-time scenario i is done."""
        if i in self.weights:
            self.alone_done.add(i)

    def done(self):
        return self.parallel_done + len(self.alone_done)

    def done_weight(self):
        w = sum(self.weights[i] for i in self.alone_done)
        if self.parallel_count:
            w += self.parallel_weight * self.parallel_done / self.parallel_count
        return w

    def minutes(self):
        """Expected minutes for the whole run."""
        return max(1, math.ceil(self.total / 60))

    def __str__(self):
        done = self.done()
        if not self.count:
            return "0% (0/0)"
        if done >= self.count:
            return f"100% ({done}/{self.count})"
        w = self.done_weight()
        # Below 100 until the last one is done, however the estimates turn out.
        pct = min(99, int(100 * w / self.total)) if self.total else 0
        left = max(1, math.ceil((self.total - w) / 60))
        return f"{pct}% ({done}/{self.count}), about {left} min left"
