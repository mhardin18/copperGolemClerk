"""Tests for perflib (no server needed): python3 -I -m unittest discover -s tools/perf"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import perflib as L  # noqa: E402

MSPT = ("§6Server tick times §e(§7avg§e/§7min§e/§7max§e)§6 from last 5s§7,§6 10s§7,§6 1m§e:\n"
        "§6◴ §a0.7§7/§a0.4§7/§a9.0§e, §a1.7§7/§a0.4§7/§a9.0§e, §a2.7§7/§a0.4§7/§a19.0")


class Parsing(unittest.TestCase):
    def test_mspt_takes_the_5_second_window(self):
        self.assertEqual(L.parse_mspt(MSPT), (0.7, 0.4, 9.0))

    def test_mspt_whole_numbers_and_garbage(self):
        self.assertEqual(L.parse_mspt("◴ 12/3/40, 1/1/1"), (12.0, 3.0, 40.0))
        self.assertIsNone(L.parse_mspt("Unknown command"))

    def test_players(self):
        self.assertEqual(L.parse_players("There are 0 of a max of 20 players online: "), 0)
        self.assertEqual(L.parse_players("§6There are §c3§6 of a max of 20 players online: a, b, c"), 3)
        self.assertIsNone(L.parse_players(""))


class Statistics(unittest.TestCase):
    def test_summary(self):
        s = L.summarize([1, 2, 3, 4, None, 100])
        self.assertEqual((s["n"], s["median"], s["p95"]), (5, 3, 100))

    def test_empty_summary(self):
        self.assertEqual(L.summarize([None])["median"], None)

    def test_slope_per_hour(self):
        times = [0, 1800, 3600]
        self.assertAlmostEqual(L.slope_per_hour(times, [10, 11, 12]), 2.0)
        self.assertIsNone(L.slope_per_hour([0, 1], [1, 2]), "too few points")

    def test_noise(self):
        cool = {"temp_c": 50, "mhz_top": 3492, "survival_players": 0, "survival_mspt": 1}
        hot = dict(cool, temp_c=95, mhz_top=2900)
        self.assertEqual(L.noise([cool] * 10), [])
        self.assertEqual(L.noise([cool] * 9 + [hot]), [], "one hot sample in ten is fine")
        reasons = L.noise([cool] * 5 + [hot] * 5)
        self.assertEqual(len(reasons), 2, reasons)
        self.assertTrue(L.noise([dict(cool, survival_players=2)] * 3)[0].startswith("players on survival"))
        self.assertEqual(L.noise([]), ["no samples"])
        self.assertEqual(L.noise([dict(cool, mhz_top=1600)] * 5), [], "a cool CPU idling slow is fine")


class Layout(unittest.TestCase):
    def test_units(self):
        units = L.unit_positions()
        self.assertEqual(len(units), 210)
        self.assertEqual(len(set(units)), 210)
        x1, z1, x2, z2 = L.unit_bounds(margin=0)
        self.assertLessEqual((x2 - x1 + 1) * (z2 - z1 + 1) * 7, 32768, "one /fill clears the units' area")

    def test_spread(self):
        units = L.unit_positions()
        self.assertEqual(L.spread(units, 0), [])
        self.assertEqual(len(set(L.spread(units, 20))), 20)
        self.assertEqual(L.spread(units, 500), units)

    def test_filler_reaches_128(self):
        pos = L.filler_positions()
        self.assertEqual(len(pos), 43 * 43)
        self.assertEqual(max(abs(x - L.CX) for x, _ in pos), 126)

    def test_forceload_strips_stay_under_the_limit_and_cover_everything(self):
        strips = L.forceload_strips(L.FAR + 16)
        chunks = set()
        for x1, z1, x2, z2 in strips:
            area = {(cx, cz) for cx in range(x1 >> 4, (x2 >> 4) + 1) for cz in range(z1 >> 4, (z2 >> 4) + 1)}
            self.assertLessEqual(len(area), 256)
            chunks |= area
        want = {(x >> 4, z >> 4) for x, z in L.chunk_centres(L.FAR + 16)}
        self.assertEqual(chunks, want)


OPTS = {"reps": 2, "warmup": 60, "measure": 180, "counts": [0, 25], "modes": ["plugin", "vanilla"],
        "distances": [32], "cauldron_distances": [32], "search_golems": 20,
        "soak_minutes": 60, "stress_golems": 100}


class Planning(unittest.TestCase):
    def test_all(self):
        points = L.plan(["baseline", "golems", "search", "cauldrons", "chests"], OPTS)
        self.assertEqual(len(points), 1 + 4 + 2 + 2 + 1)
        minutes = L.estimate_seconds(points, OPTS) / 60
        self.assertTrue(70 < minutes < 120, minutes)

    def test_soak(self):
        points = L.plan(["soak"], OPTS)
        self.assertEqual(points[0]["params"], {"golems": 100, "minutes": 60})
        self.assertTrue(60 < L.estimate_seconds(points, OPTS) / 60 < 65)

    def test_stress(self):
        points = L.plan(["stress"], OPTS)
        self.assertEqual([(p["test"], p["mode"], p["params"]["golems"]) for p in points],
                         [("golems", "plugin", 0), ("golems", "plugin", 100), ("golems", "vanilla", 0), ("golems", "vanilla", 100),
                          ("soak", "plugin", 100)])
        self.assertTrue(95 < L.estimate_seconds(points, OPTS) / 60 < 105)
        self.assertNotIn("soak", [p["test"] for p in L.plan(["stress"], dict(OPTS, modes=["nojar"]))])

    def test_creeping(self):
        def live(*mbs):
            return [{"mb": m, "classes": {"a.B": [int(m), int(m) * 10], "a.C": [5, 50]}} for m in mbs]
        self.assertEqual(L.creeping([5.0, 5.1, 5.0, 5.2], live(400, 450, 440, 455, 445)), [])
        self.assertEqual(L.creeping([5.0, 5.1, 5.0, 5.2], live(300, 450, 452, 454, 456)), [], "up every time, but hardly")
        self.assertIn("MEMORY", L.creeping([5.0, 5.0, 5.0, 5.0], live(400, 450, 480, 510, 540))[0])
        self.assertIn("SLOWER", L.creeping([5.0, 5.5, 6.0, 6.5], live(400, 450, 440, 455, 445))[0])
        self.assertEqual(L.creeping([5.0, 5.0], [None, None, None]), [])
        self.assertEqual(L.growers(live(400, 450, 480, 510, 540)), [("a.B", 450, 540)])

    def test_reading_live_memory(self):
        got = L.live_memory("live 5000000: java.lang.String=10/240 [B=20/4000")
        self.assertEqual(got, {"mb": 5.0, "classes": {"java.lang.String": [10, 240], "[B": [20, 4000]}})
        self.assertIsNone(L.live_memory("golemperf failed: x"))

    def test_golems_and_stress_measure_no_golems_once(self):
        counts = [p["params"]["golems"] for p in L.plan(["golems", "stress"], OPTS) if p["mode"] == "plugin"]
        self.assertEqual(counts, [0, 25, 100, 100])

    def test_unknown(self):
        with self.assertRaises(ValueError):
            L.plan(["nonsense"], OPTS)

    def test_compare_flags_only_clear_slowdowns(self):
        def pt(n, median):
            return {"test": "golems", "mode": "plugin", "params": {"golems": n}, "summary": {"median": median}}
        old = [pt(20, 4.0), pt(100, 10.0), pt(200, 20.0)]
        new = [pt(20, 4.4), pt(100, 11.5), pt(200, 21.0), pt(150, 9.0)]
        rows = {r[0]: r for r in L.compare(old, new)}
        self.assertFalse(rows["golems [plugin] golems 20"][4], "+10% but only 0.4 ms")
        self.assertTrue(rows["golems [plugin] golems 100"][4], "+15% and 1.5 ms")
        self.assertFalse(rows["golems [plugin] golems 200"][4], "+5%")
        self.assertNotIn("golems [plugin] golems 150", rows, "not in the old run")


class ProbeTest(unittest.TestCase):
    def test_reading_the_probe(self):
        self.assertEqual(L.parse_probe("ticks 3 delivered 32 dropped 0: 1.25 0.90 51.00"), ([1.25, 0.9, 51.0], 32, 0))
        self.assertEqual(L.parse_probe("ticks 0 delivered 0 dropped 0:"), ([], 0, 0))
        self.assertIsNone(L.parse_probe("Unknown or incomplete command"))
        self.assertIsNone(L.parse_probe("ticks 3 delivered 1 dropped 0: 1.25"), "cut short")

    def test_tick_stats_keep_the_spike_an_average_hides(self):
        s = L.tick_stats([1.0] * 197 + [60.0] * 3)
        self.assertEqual((s["tick_median"], s["tick_p99"], s["tick_max"], s["ticks_over_50ms"]), (1.0, 60.0, 60.0, 3))
        self.assertEqual(L.tick_stats([]), {})

    def test_attribution(self):
        def ev(thread, *frames):
            return ("jdk.ExecutionSample {\n  sampledThread = \"%s\" (javaThreadId = 1)\n  state = \"STATE_RUNNABLE\"\n"
                    "  stackTrace = [\n%s\n  ]\n}\n" % (thread, "\n".join(f"    {f}() line: 1" for f in frames)))
        pkg = L.PLUGIN_PACKAGE
        text = (ev("Server thread", "java.util.HashMap.get", pkg + "HomeFinder.scan", pkg + "SortListener.onValidateTarget")
                + ev("Server thread", "net.minecraft.world.Level.tick")
                + ev("Worker-1", pkg + "UpdateChecker.check"))
        self.assertEqual(L.attribute(text), (2, 1, {"HomeFinder.scan": 1}, {"SortListener.onValidateTarget": 1}))

    def test_against_the_jar_removed(self):
        def pt(mode, mean, p99, **params):
            return {"test": "search", "mode": mode, "params": dict(golems=20, **params),
                    "summary": {"tick_mean": mean, "tick_p99": p99, "delivered_per_min": 100}}
        base = [pt("nojar", 2.0, 5.0, distance=32)]
        rows = L.against([pt("plugin", 4.5, 9.0, distance=64), pt("vanilla", 2.3, 5.5, distance=32)], base)
        self.assertEqual([(r[3], r[4]) for r in rows], [(2.5, 4.0), (0.3, 0.5)])
        self.assertEqual(L.against([{"test": "chests", "mode": "plugin", "params": {}, "summary": {}}], base), [])

    def test_the_new_tests_are_planned(self):
        opts = dict(OPTS, mobs=300, distances=[32, 64, 96, 128])
        self.assertEqual([p["params"]["avoid_cauldrons"] for p in L.plan(["mobs"], opts)], [True, False, True])
        self.assertEqual(len(L.plan(["idle"], opts)), 5)
        for t in ("idle", "mobs", "labels", "search"):
            self.assertEqual(len(L.plan([t], dict(opts, modes=["nojar"]))), 1, t)


class PaperVersionTest(unittest.TestCase):
    def test_still_checking(self):
        self.assertIsNone(L.paper_version("§f§oChecking version, please wait...\n"))

    def test_running(self):
        reply = ("§fThis server is running Paper version 26.3-237-main@7e88a0d (2026-11-01T19:08:12Z) "
                 "(Implementing API version 26.3.build.237-stable)§r\n§eYou are 5 version(s) behind\n")
        self.assertEqual(L.paper_version(reply), "Paper version 26.3-237-main@7e88a0d")


if __name__ == "__main__":
    unittest.main()
