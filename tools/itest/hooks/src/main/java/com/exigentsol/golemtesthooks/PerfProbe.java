package com.exigentsol.golemtesthooks;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;
import java.time.Duration;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import javax.management.JMException;
import javax.management.ObjectName;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import org.bukkit.entity.CopperGolem;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * /golemperf, for tools/perf. Works with or without CopperGolemClerk installed. Does nothing
 * (no listener, no recording) until /golemperf on.
 *   on | off          start or stop recording ticks and deliveries
 *   read              "ticks N delivered M: 1.23 0.98 ..." since the last read: every tick's length in
 *                     ms, and items that left golems' hands. At most MAX_READ ticks a call, oldest first.
 *   jfr start         start a Java Flight Recorder profile (10 ms samples)
 *   jfr stop FILE     stop it and write it to FILE (under the server's folder)
 * Deliveries are counted by comparing each golem's hand once a tick, so a put-back counts too.
 */
final class PerfProbe implements Listener {

    private static final int MAX_KEPT = 20_000;
    private static final int MAX_READ = 1_000;
    private static final int LIVE_CLASSES = 60;

    private final JavaPlugin plugin;
    private final float[] ticks = new float[MAX_KEPT];
    private int kept;
    private int dropped;
    private long delivered;
    private final Map<UUID, Integer> hands = new HashMap<>();
    private boolean on;
    private Recording recording;

    PerfProbe(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTickEnd(ServerTickEndEvent event) {
        if (kept < MAX_KEPT) {
            ticks[kept++] = (float) event.getTickDuration();
        } else {
            dropped++;
        }
        for (Entity e : plugin.getServer().getWorlds().getFirst().getEntitiesByClass(CopperGolem.class)) {
            ItemStack held = ((CopperGolem) e).getEquipment().getItemInMainHand();
            int now = held.isEmpty() ? 0 : held.getAmount();
            Integer was = hands.put(e.getUniqueId(), now);
            if (was != null && now < was) {
                delivered += was - now;
            }
        }
    }

    String command(String[] args) {
        String what = args.length == 0 ? "" : args[0];
        try {
            return switch (what) {
                case "on" -> set(true);
                case "off" -> set(false);
                case "read" -> read();
                case "jfr" -> jfr(args);
                case "live" -> live();
                default -> "Usage: /golemperf on|off|read|live|jfr start|jfr stop FILE";
            };
        } catch (IOException | ParseException | JMException | RuntimeException e) {
            return "golemperf failed: " + e;
        }
    }

    private String set(boolean want) {
        if (want != on) {
            on = want;
            if (want) {
                plugin.getServer().getPluginManager().registerEvents(this, plugin);
            } else {
                org.bukkit.event.HandlerList.unregisterAll(this);
            }
        }
        kept = 0;
        dropped = 0;
        delivered = 0;
        hands.clear();
        return "golemperf " + (want ? "on" : "off");
    }

    private String read() {
        int n = Math.min(kept, MAX_READ);
        StringBuilder out = new StringBuilder("ticks " + n + " delivered " + delivered + " dropped " + dropped + ":");
        for (int i = 0; i < n; i++) {
            out.append(' ').append(String.format(java.util.Locale.ROOT, "%.2f", ticks[i]));
        }
        System.arraycopy(ticks, n, ticks, 0, kept - n);
        kept -= n;
        dropped = 0;
        delivered = 0;
        return out.toString();
    }

    /**
     * What is still in use after a full garbage collection (the server stands still for it, about a
     * second): "live BYTES:", then the classes taking the most, as name=objects/bytes, and every class
     * of CopperGolemClerk's. The process's memory can't show a leak: the whole heap is claimed at start.
     */
    private static String live() throws JMException {
        String histogram = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                new Object[] {new String[0]}, new String[] {String[].class.getName()});
        long total = 0;
        int rank = 0;
        StringBuilder out = new StringBuilder();
        for (String line : histogram.split("\n")) {
            String[] w = line.trim().split("\\s+"); // "1:  12345  67890  java.lang.String (java.base@25)"
            if (w.length < 4 || !w[0].matches("\\d+:")) {
                continue;
            }
            total += Long.parseLong(w[2]);
            if (rank++ < LIVE_CLASSES || w[3].startsWith("com.exigentsol.coppergolemclerk.")) {
                out.append(' ').append(w[3]).append('=').append(w[1]).append('/').append(w[2]);
            }
        }
        return "live " + total + ":" + out;
    }

    private String jfr(String[] args) throws IOException, ParseException {
        if (args.length == 2 && args[1].equals("start")) {
            stop();
            recording = new Recording(Configuration.getConfiguration("profile"));
            recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10));
            recording.start();
            return "golemperf jfr started";
        }
        if (args.length == 3 && args[1].equals("stop") && recording != null) {
            // A plain name in this plugin's own folder, never a path from the command.
            if (!args[2].matches("[A-Za-z0-9._-]+\\.jfr")) {
                return "golemperf failed: the file must be a plain name ending in .jfr";
            }
            Path dir = plugin.getDataFolder().toPath();
            Files.createDirectories(dir);
            Path file = dir.resolve(args[2]);
            recording.stop();
            recording.dump(file);
            stop();
            return "golemperf jfr wrote " + file.toAbsolutePath();
        }
        return "golemperf failed: no recording, or bad arguments";
    }

    /** Close any recording (the server is stopping). */
    void stop() {
        if (recording != null) {
            recording.close();
            recording = null;
        }
    }
}
