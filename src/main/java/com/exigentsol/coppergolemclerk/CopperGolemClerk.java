package com.exigentsol.coppergolemclerk;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class CopperGolemClerk extends JavaPlugin { // not final: MockBukkit subclasses it in unit tests

    private volatile ItemGroups groups;
    private volatile boolean matchModeAll;
    private volatile boolean hopperFedLabelsOnly;
    private volatile boolean allowEmptyChests;
    private volatile boolean debug;
    private volatile boolean traceGolems;
    private volatile boolean itemFrameLabels;
    private volatile boolean signLabels;
    private volatile boolean overflowBeforeEmpty;
    private volatile boolean returnUnsortableItems;
    private volatile boolean fetchFromOverflow;
    private volatile int fetchersPerOverflowChest;
    private volatile int overflowFetchMin = 8;
    private volatile int overflowFetchWaitSeconds = 120;
    private volatile int carryAmount = GolemCarry.VANILLA;
    private GolemCarry carry;
    private volatile boolean furnaceFeeding = true;
    private volatile List<Material> furnaceFuel = FurnaceFeeder.defaultFuel();
    private volatile boolean furnaceTrustedClaims = true;
    private volatile int furnaceRefillBelow = 16;
    private volatile int furnaceWaitSeconds = 20;
    private volatile int furnaceTakeOutAt = 8;
    private volatile int furnaceJobsBeforeSorting = 3;
    private volatile int furnaceFuelAhead = 16;
    private volatile int furnaceLavaMinItems = 100;
    private volatile int furnaceSplitMin = 8;
    private volatile long homelessRetryMillis;
    private SortListener listener;
    private GolemTraffic traffic;
    private volatile boolean giveWay;
    private GolemPaths paths;
    private volatile boolean avoidTrapdoors;
    private volatile boolean avoidPortals = true;
    private volatile boolean avoidCauldrons = true;
    private GolemCauldrons cauldrons;
    private UpdateChecker updates;
    private org.bstats.bukkit.Metrics usageStats;
    private GolemSightings sightings;
    private volatile boolean logGolemDeaths;
    private volatile int deliverReach = Reach.VANILLA;
    private volatile int takeReach = Reach.VANILLA;
    private volatile int searchDistance = HomeFinder.VANILLA_DISTANCE;
    private GolemModes modes;
    private GolemStats stats;
    private volatile boolean joinSummary = true;
    private GolemGreetings greetings;
    private GolemCushions cushions;
    private ChestVisits chestVisits;
    private LidWatch lidWatch;
    private GolemGestures gestures;
    private GolemLabels labels;
    private volatile boolean statusLabels = true;
    private volatile boolean statusLabelsEverywhere;
    private GolemFinder finder;
    private ItemFinder itemFinder;
    private ManualBook manual;
    private LabelAdvisor labelAdvisor;
    private StorageReport storageReport;
    private SettingsReport settingsReport;
    private ConfigCommand configCommand;
    private GroupsReport groupsReport;
    /** config.yml as last loaded (null if it couldn't be read at startup), and the warnings that load logged about settings. */
    private volatile YamlConfiguration loadedConfig;
    private volatile List<String> settingWarnings = List.of();
    /**
     * Where the item groups in use came from (groups.yml as last loaded; config.yml while it
     * still has them and they couldn't be moved), or null if neither could be read at startup
     * and the built-in groups are in use. groupsFileName says which file it is.
     */
    private volatile YamlConfiguration loadedGroups;
    private volatile String groupsFileName = GROUPS_FILE;
    static final String GROUPS_FILE = "groups.yml";
    private GolemLimits limits;
    private volatile int maxGolemsPerClaim;
    private volatile int claimBlocksPerExtraGolem;
    private final Claims claims = new Claims(this);
    private volatile boolean findOutsideOwnClaims;
    private volatile boolean golemsCommandForPlayers;
    private volatile boolean findEnabled = true;
    private volatile int findRadius = 32;
    private volatile int findMaxRadius = 64;
    private volatile int findHighlightSeconds = 10;
    private volatile int findHighlightCount = 5;
    private GolemRescue rescue;
    private volatile boolean rescueLostGolems = true;
    private volatile boolean lostGolemTeleportHome;
    private Alerts alerts;
    private volatile boolean fullChestAlerts = true;
    private volatile int overflowAlertPercent = 90;
    private volatile int farDeliveryAlerts = 24;
    private volatile long alertCooldownMillis = 30 * 60_000L;
    private volatile boolean greetOtherGolems = true;
    private volatile long greetCooldownMillis = 5 * 60_000L;
    private volatile boolean sitOnCushions = true;
    private volatile Material golemToggleItem = Material.BAMBOO;
    private volatile boolean modeMarkers = true;
    private volatile float modeMarkerHeight = 0.3f;
    private volatile boolean updateCheck;
    private volatile String updateCheckUrl;
    private volatile boolean tidyChests;
    private ChestReports reports;
    private RouteReport routeReport;
    private volatile Set<String> disabledWorlds = Set.of();
    private volatile boolean preferMatchingChests;
    private volatile long fixedStepMillis;

    @Override
    public void onEnable() {
        String missing = PaperSupport.firstMissing(PaperSupport.REQUIRED, getClass().getClassLoader());
        if (missing != null) {
            getLogger().severe(PaperSupport.tooOldMessage(missing, getServer().getVersion()));
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        carryOverOldSettings();
        if (getServer().getPluginManager().getPlugin(OLD_NAME) != null) {
            getLogger().severe(OLD_NAME + " (this plugin's old name) is also installed. Delete its jar from plugins/"
                    + " and restart, or golems are handled twice.");
        }
        saveDefaultConfig();
        setUpGroupsFile();
        addMissingSettings();
        explainGroups();
        loadSettings();
        getServer().getPluginManager().registerEvents(new LoadedGolems(), this); // before everything that goes over the golems
        LoadedGolems.resync(getServer());
        getServer().getScheduler().runTaskTimer(this, () -> LoadedGolems.refresh(getServer()),
                LoadedGolems.RESYNC_TICKS, LoadedGolems.RESYNC_TICKS);
        stats = new GolemStats(this);
        getServer().getPluginManager().registerEvents(stats, this);
        getServer().getPluginManager().registerEvents(claims, this); // who has opened which locked chest
        getServer().getScheduler().runTaskTimer(this, stats::checkpoint, 20 * 300, 20 * 300);
        alerts = new Alerts(this);
        getServer().getPluginManager().registerEvents(alerts, this);
        getServer().getScheduler().runTask(this, alerts::findProtection); // after every plugin has enabled
        rescue = new GolemRescue(this);
        getServer().getScheduler().runTaskTimer(this, rescue::tick, 20, 20);
        chestVisits = new ChestVisits(); // before the listeners that ask it where a golem's item came from
        getServer().getPluginManager().registerEvents(chestVisits, this);
        listener = new SortListener(this);
        reports = new ChestReports(this);
        routeReport = new RouteReport(this, new ChestMatcher(this));
        getServer().getPluginManager().registerEvents(listener, this);
        carry = new GolemCarry(this, listener.returns());
        getServer().getPluginManager().registerEvents(carry, this);
        traffic = new GolemTraffic(this);
        getServer().getPluginManager().registerEvents(traffic, this);
        traffic.setEnabled(giveWay);
        lidWatch = new LidWatch(this);
        getServer().getPluginManager().registerEvents(lidWatch, this);
        getServer().getScheduler().runTaskTimer(this, lidWatch::sweep, LidWatch.SWEEP_TICKS, LidWatch.SWEEP_TICKS);
        PluginPaths.lidWatch = lidWatch;
        Awake.logger = getLogger();
        StaleChestOpens staleOpens = new StaleChestOpens(this);
        getServer().getScheduler().runTaskTimer(this, staleOpens::sweep, StaleChestOpens.SWEEP_TICKS, StaleChestOpens.SWEEP_TICKS);
        gestures = new GolemGestures(this);
        getServer().getPluginManager().registerEvents(gestures, this);
        // The plugin enables after the worlds load, so golems already loaded (forceloaded chunks,
        // or after /reload) fired their add event before the listeners above existed: one left
        // paused mid-sidestep or mid-gesture by a crash would stay frozen. Release those now.
        for (World world : getServer().getWorlds()) {
            for (org.bukkit.entity.CopperGolem golem : world.getEntitiesByClass(org.bukkit.entity.CopperGolem.class)) {
                traffic.releaseIfLeftPaused(golem);
                gestures.releaseIfLeftPaused(golem);
            }
        }
        greetings = new GolemGreetings(this, listener.fetcher(), listener.returns(), traffic, chestVisits);
        getServer().getScheduler().runTaskTimer(this, greetings::tick, 10, 10);
        cushions = new GolemCushions(this, greetings);
        getServer().getScheduler().runTaskTimer(this, cushions::tick, 10, 10); // after greetings: they come first
        getServer().getPluginManager().registerEvents(cushions, this);
        paths = new GolemPaths(this);
        getServer().getPluginManager().registerEvents(paths, this);
        paths.setSearchDistance(searchDistance);
        paths.setAvoidTrapdoors(avoidTrapdoors);
        getServer().getPluginManager().registerEvents(new GolemDeaths(this), this);
        getServer().getPluginManager().registerEvents(new ContainerIndex(), this);
        getServer().getPluginManager().registerEvents(new GolemPortals(this), this);
        cauldrons = new GolemCauldrons(this);
        getServer().getPluginManager().registerEvents(cauldrons, this);
        cauldrons.setEnabled(avoidCauldrons);
        getServer().getScheduler().runTaskTimer(this, cauldrons::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, cauldrons::watch, GolemCauldrons.WATCH_TICKS, GolemCauldrons.WATCH_TICKS);
        modes = new GolemModes(this);
        getServer().getPluginManager().registerEvents(modes, this);
        getServer().getScheduler().runTaskTimer(this, modes::syncAll, 40, 40);
        getServer().getScheduler().runTask(this, modes::findProtection); // after every plugin has enabled
        getServer().getScheduler().runTaskTimer(this, modes::follow, 1, 1);
        labels = new GolemLabels(this);
        getServer().getPluginManager().registerEvents(labels, this);
        getServer().getScheduler().runTaskTimer(this, labels::tick, 1, 1);
        finder = new GolemFinder(this);
        getServer().getPluginManager().registerEvents(finder, this);
        getServer().getScheduler().runTaskTimer(this, finder::tick, 20 * 30, 20 * 30);
        itemFinder = new ItemFinder(this);
        manual = new ManualBook(this);
        labelAdvisor = new LabelAdvisor(this);
        storageReport = new StorageReport(this);
        settingsReport = new SettingsReport(this);
        configCommand = new ConfigCommand(this);
        groupsReport = new GroupsReport(this);
        limits = new GolemLimits(this);
        getServer().getScheduler().runTaskTimer(this, limits::tick, 100, 100);
        getServer().getPluginManager().registerEvents(itemFinder, this);
        updates = new UpdateChecker(this);
        getServer().getPluginManager().registerEvents(updates, this);
        updates.configure(updateCheck, updateCheckUrl);
        if (UsageStats.allowed() && UsageStats.enabledInBStatsConfig(getDataFolder().getParentFile())) {
            sightings = new GolemSightings(this);
            // Every 5 minutes, so golems are counted whenever someone is near them, not only
            // if they happen to be when bStats asks.
            getServer().getScheduler().runTaskTimer(this, () -> sightings.sample(System.currentTimeMillis()), 20 * 60, 20 * 300);
            usageStats = UsageStats.start(this, sightings);
        }
        registerCommand("coppergolemclerk", "Copper Golem Clerk: smart copper golem sorting", List.of("cgc"), new Command());
    }

    /** This version's config.yml on GitHub, with every setting explained. */
    private String configUrl() {
        return Versions.configUrl(getPluginMeta().getVersion(), getPluginMeta().getAPIVersion());
    }

    /**
     * Makes sure groups.yml exists. Before 3.3.0 the groups were in config.yml: the first start
     * moves group-aliases: and groups: from there, line for line, keeping the old config.yml
     * as config-before-<version>.yml. A fresh install gets the built-in groups. A config.yml
     * with a YAML error, or one that can't be written, is left alone, and its groups stay in
     * use from there until the move can be made.
     */
    void setUpGroupsFile() { // package-private: unit tests
        File file = new File(getDataFolder(), GROUPS_FILE);
        if (file.exists() && !(file.isFile() && file.length() == 0)) {
            return; // an empty groups.yml (a write cut short, say) counts as none
        }
        File config = new File(getDataFolder(), "config.yml");
        File backup = null;
        try {
            Text read = config.isFile() ? readText(config.toPath()) : new Text("", true);
            String raw = read.text();
            boolean crlf = raw.contains("\r\n");
            String current = crlf ? raw.replace("\r\n", "\n") : raw;
            if (!GroupsFile.hasGroups(current)) {
                java.nio.file.Files.createDirectories(getDataFolder().toPath());
                DataFiles.writeAtomically(file, shippedGroupsText());
                return;
            }
            if (!read.utf8()) {
                getLogger().warning(notUtf8("config.yml") + ", so its item groups weren't moved to " + GROUPS_FILE
                        + ": rewriting it could garble those characters. Save it as UTF-8, then /cgc reload."
                        + " The groups in config.yml are used.");
                return;
            }
            try {
                new YamlConfiguration().loadFromString(current);
            } catch (InvalidConfigurationException e) {
                return; // loadSettings reports the error; move the groups once the file is fixed
            }
            GroupsFile.Move move = GroupsFile.move(current, shippedGroupsText().replace("\r\n", "\n"));
            if (!java.nio.file.Files.isWritable(config.toPath()) || !java.nio.file.Files.isWritable(getDataFolder().toPath())) {
                getLogger().warning("Item groups now belong in " + GROUPS_FILE + ", but config.yml or its folder can't be"
                        + " written (check the permissions), so they weren't moved. The groups in config.yml are used.");
                return;
            }
            backup = backupFile("config");
            java.nio.file.Files.copy(config.toPath(), backup.toPath());
            // groups.yml first: if config.yml can't be written after it, the groups are in both, never in neither.
            DataFiles.writeAtomically(file, crlf ? move.groups().replace("\n", "\r\n") : move.groups());
            File written = backup;
            backup = null; // groups.yml has them now: keep the backup
            // config.yml keeping its owner, as the settings upgrade does; a crash now loses nothing
            // (groups.yml has them, and the backup).
            DataFiles.writeKeepingOwner(config, crlf ? move.config().replace("\n", "\r\n") : move.config(), getLogger());
            getLogger().info("Moved " + String.join(" and ", move.moved()) + " from config.yml to " + GROUPS_FILE
                    + ", unchanged: item groups have their own file now. Edit them there. The old config.yml is "
                    + written.getName() + ".");
        } catch (IOException e) {
            if (backup != null) {
                backup.delete(); // nothing was moved: don't leave a new backup behind on every reload
            }
            boolean moved = file.isFile() && file.length() > 0;
            getLogger().warning("Couldn't " + (moved ? "finish moving the item groups to " : "set up ") + GROUPS_FILE
                    + " (" + e.getClass().getSimpleName() + ": " + e.getMessage() + "); "
                    + (moved ? GROUPS_FILE + " has them, and the copy left in config.yml is ignored."
                       : "the groups in config.yml, or the built-in ones, are used."));
        }
    }

    /** config-before-<version>.yml (or groups-before-...), with a timestamp if that name is taken. */
    private File backupFile(String base) {
        String version = getPluginMeta().getVersion();
        File backup = new File(getDataFolder(), base + "-before-" + version + ".yml");
        if (backup.exists()) {
            backup = new File(getDataFolder(), base + "-before-" + version + "-" + System.currentTimeMillis() + ".yml");
        }
        return backup;
    }

    /**
     * After an upgrade: the explanation above group-aliases: and groups: in groups.yml becomes
     * this version's. Nothing else in the file changes. The old file is kept as
     * groups-before-<version>.yml. A groups.yml with a YAML error is left alone.
     */
    private void explainGroups() {
        File file = new File(getDataFolder(), GROUPS_FILE);
        if (!file.isFile()) {
            return;
        }
        try {
            Text read = readText(file.toPath());
            String raw = read.text();
            boolean crlf = raw.contains("\r\n");
            String current = crlf ? raw.replace("\r\n", "\n") : raw;
            try {
                new YamlConfiguration().loadFromString(current);
            } catch (InvalidConfigurationException e) {
                return;
            }
            ConfigUpgrade.Result result = ConfigUpgrade.explainOnly(current, shippedGroupsText().replace("\r\n", "\n"));
            if (!result.changed() || !java.nio.file.Files.isWritable(file.toPath())) {
                return;
            }
            if (!read.utf8()) {
                getLogger().warning(notUtf8(GROUPS_FILE) + ", so the explanation above " + String.join(" and ",
                        result.explained()) + " wasn't brought up to date: rewriting it could garble those characters."
                        + " Your groups are unchanged.");
                return;
            }
            File backup = backupFile("groups");
            java.nio.file.Files.copy(file.toPath(), backup.toPath());
            DataFiles.writeKeepingOwner(file, crlf ? result.text().replace("\n", "\r\n") : result.text(), getLogger());
            getLogger().info("Updated the explanation above " + String.join(" and ", result.explained()) + " in "
                    + GROUPS_FILE + " to this version's. Your groups are unchanged; the old file is " + backup.getName() + ".");
        } catch (IOException e) {
            getLogger().warning("Couldn't bring " + GROUPS_FILE + "'s explanations up to date (" + e.getMessage() + ").");
        }
    }

    /**
     * After an upgrade: add the settings this version has that config.yml doesn't, each with
     * the comment that explains it, and bring the explanation above the other settings up to
     * date; values are never changed. The old file is kept as config-before-<version>.yml.
     * A config.yml with a YAML error is left alone.
     */
    private void addMissingSettings() {
        File config = new File(getDataFolder(), "config.yml");
        try (java.io.InputStream in = getResource("config.yml")) {
            if (in == null || !config.isFile()) {
                return;
            }
            String shipped = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).replace("\r\n", "\n");
            Text read = readText(config.toPath());
            String raw = read.text();
            boolean crlf = raw.contains("\r\n");
            String current = crlf ? raw.replace("\r\n", "\n") : raw;
            try {
                new org.bukkit.configuration.file.YamlConfiguration().loadFromString(current);
            } catch (org.bukkit.configuration.InvalidConfigurationException e) {
                return; // loadSettings reports the error; don't touch a file the owner is fixing
            }
            ConfigUpgrade.Result result = ConfigUpgrade.addMissing(current, shipped);
            if (!result.changed()) {
                return;
            }
            boolean writable = java.nio.file.Files.isWritable(config.toPath());
            if (!writable || !read.utf8()) {
                getLogger().warning((writable ? notUtf8("config.yml") + " and rewriting it could garble those characters"
                        : "config.yml can't be written (check its permissions)")
                        + ", so it wasn't brought up to date: "
                        + (result.added().isEmpty() ? "" : "new settings " + String.join(", ", result.added())
                        + " use their defaults; ") + (result.removed().isEmpty() ? "" : String.join(", ", result.removed())
                        + " are no longer used; ") + "see " + configUrl() + " for what each setting does.");
                return;
            }
            File backup = backupFile("config");
            java.nio.file.Files.copy(config.toPath(), backup.toPath());
            String text = crlf ? result.text().replace("\n", "\r\n") : result.text();
            DataFiles.writeKeepingOwner(config, text, getLogger());
            if (!result.added().isEmpty()) {
                boolean one = result.added().size() == 1;
                getLogger().info("Added " + result.added().size() + " new setting" + (one ? "" : "s") + " to config.yml, with "
                        + (one ? "its default and an explanation" : "their defaults and an explanation of each") + ": "
                        + String.join(", ", result.added()) + ".");
            }
            for (String key : result.removed()) {
                getLogger().info("Removed " + key + " from config.yml: it's no longer used ("
                        + ConfigUpgrade.RETIRED.get(key) + ").");
            }
            if (!result.explained().isEmpty()) {
                getLogger().info("Updated the explanation above " + result.explained().size() + " setting"
                        + (result.explained().size() == 1 ? "" : "s") + " in config.yml to this version's: "
                        + String.join(", ", result.explained()) + ". Their values are unchanged.");
            }
            getLogger().info("Your settings' values are unchanged; the old file is " + backup.getName() + ".");
        } catch (IOException e) {
            getLogger().warning("Couldn't bring config.yml up to date (" + e.getClass().getSimpleName() + ": " + e.getMessage()
                    + "); new settings use their defaults. See " + configUrl() + " for what they do.");
        }
    }

    /** A file's text, and whether it's valid UTF-8 (so it can be written back as it was). */
    record Text(String text, boolean utf8) {
    }

    /**
     * A file's text as YamlConfiguration reads it: UTF-8, with a byte that isn't (an é saved by
     * an editor using Windows-1252, say) read as \uFFFD instead of failing.
     */
    static Text readText(java.nio.file.Path path) throws IOException {
        byte[] bytes = java.nio.file.Files.readAllBytes(path);
        try {
            return new Text(StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString(), true);
        } catch (java.nio.charset.CharacterCodingException e) {
            return new Text(new String(bytes, StandardCharsets.UTF_8), false);
        }
    }

    /**
     * Why a file that isn't valid UTF-8 isn't rewritten: its odd characters would be saved as
     * \uFFFD, garbling them for good. The settings in it are still read, as Bukkit reads them.
     */
    static String notUtf8(String file) {
        return file + " isn't saved as UTF-8 (an accented letter saved by an editor using another encoding, say)";
    }

    /** This plugin's name before 2.0; its settings lived in plugins/SmartCopperGolems/. */
    private static final String OLD_NAME = "SmartCopperGolems";

    /** First start after the rename: copy config.yml from the old folder, so settings carry over. */
    private void carryOverOldSettings() {
        File config = new File(getDataFolder(), "config.yml");
        File old = new File(getDataFolder().getParentFile(), OLD_NAME + "/config.yml");
        if (config.exists() || !old.isFile()) {
            return;
        }
        try {
            java.nio.file.Files.createDirectories(getDataFolder().toPath());
            java.nio.file.Files.copy(old.toPath(), config.toPath());
            getLogger().info("Copied your settings from plugins/" + OLD_NAME + "/config.yml (the plugin's old name)."
                    + " You can delete the plugins/" + OLD_NAME + "/ folder.");
        } catch (IOException e) {
            getLogger().warning("Couldn't copy plugins/" + OLD_NAME + "/config.yml: " + e.getMessage()
                    + ". Copy it to plugins/" + getName() + "/ yourself.");
        }
    }

    @Override
    public void onDisable() {
        PluginPaths.trace = null;
        PluginPaths.lidWatch = null;
        ReachDelivery.closeFlashedLids(); // their scheduled closes won't run now
        if (usageStats != null) {
            usageStats.shutdown();
            usageStats = null;
        }
        if (sightings != null) {
            sightings.save(System.currentTimeMillis());
            sightings = null;
        }
        LoadedGolems.clear();
        CauldronIndex.clear();
        ContainerIndex.clear();
        ChestLabels.clearCache();
        if (cushions != null) {
            cushions.standUpAll(); // vanilla never gets a golem off a cushion
        }
        if (itemFinder != null) {
            itemFinder.removeAll();
        }
        if (traffic != null) {
            traffic.setEnabled(false);
        }
        if (gestures != null) {
            gestures.releaseAll();
        }
        if (paths != null) {
            paths.setSearchDistance(HomeFinder.VANILLA_DISTANCE); // and vanilla path lengths
            paths.setAvoidTrapdoors(false); // a reloaded plugin starts from vanilla costs
        }
        if (updates != null) {
            updates.stop();
        }
        if (finder != null) {
            finder.save();
        }
        if (stats != null) {
            stats.everyoneLeaves(); // players are disconnected after plugins stop: note them as leaving now
            stats.save();
        }
        if (labels != null) {
            labels.removeAll();
        }
        if (modes != null) {
            modes.removeAll(); // markers aren't saved, but don't leave them behind on a plugin reload
        }
    }

    /**
     * Reads config.yml. If it can't be parsed (a YAML typo), the current settings stay
     * in force and the error is returned, so a bad edit never silently turns sorting
     * off; at startup, with nothing to keep, the defaults shipped in the jar are used.
     *
     * @return null on success, otherwise a short description of the problem
     */
    String loadSettings() { // package-private: unit tests reload settings
        return loadSettings(null);
    }

    /**
     * loadSettings, held back from the log when held isn't null: what it would log goes into
     * held instead, for the caller to log (pass each to getLogger().log) or drop. /cgc config
     * tries a value this way, so a value it puts back never shows in the console as used.
     */
    String loadSettings(List<java.util.logging.LogRecord> held) {
        List<String> warnings = new ArrayList<>();
        java.util.logging.Handler catcher = new java.util.logging.Handler() {
            @Override
            public void publish(java.util.logging.LogRecord record) {
                if (record.getLevel().intValue() >= java.util.logging.Level.WARNING.intValue() && record.getMessage() != null) {
                    warnings.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        getLogger().addHandler(catcher);
        java.util.logging.Filter filter = getLogger().getFilter();
        if (held != null) {
            Thread reloading = Thread.currentThread();
            getLogger().setFilter(record -> { // before any handler: the console's and the catcher alike
                if (Thread.currentThread() != reloading) {
                    return filter == null || filter.isLoggable(record); // another thread's line (an update check, say): not ours to hold
                }
                held.add(record);
                catcher.publish(record);
                return false;
            });
        }
        try {
            String problem = readSettings();
            if (problem == null) {
                settingWarnings = settingsOnly(warnings);
            }
            return problem;
        } finally {
            if (held != null) {
                getLogger().setFilter(filter);
            }
            getLogger().removeHandler(catcher);
        }
    }

    /** The warnings about top-level settings (they start with the setting's name), not about item groups. */
    private List<String> settingsOnly(List<String> warnings) {
        Set<String> keys = new HashSet<>(shippedConfig().getKeys(false));
        YamlConfiguration loaded = loadedConfig;
        if (loaded != null) {
            keys.addAll(loaded.getKeys(false));
        }
        keys.remove("groups");
        keys.remove("group-aliases");
        List<String> out = new ArrayList<>();
        for (String w : warnings) {
            for (String key : keys) {
                if (w.startsWith(key + " ") || w.startsWith(key + ":")) {
                    out.add(w);
                    break;
                }
            }
        }
        return List.copyOf(out);
    }

    YamlConfiguration loadedConfig() {
        return loadedConfig;
    }

    List<String> settingWarnings() {
        return settingWarnings;
    }

    /** This version's config.yml, as shipped in the jar. */
    String shippedConfigText() {
        try (var in = getResource("config.yml")) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    SettingsReport settingsReport() {
        return settingsReport;
    }

    YamlConfiguration shippedConfig() {
        return defaultConfig();
    }

    /** The groups in use as last loaded (see loadedGroups), or null if the built-in ones are in use. */
    YamlConfiguration loadedGroups() {
        return loadedGroups;
    }

    /** The file the groups in use are read from: groups.yml, or config.yml before they could be moved. */
    String groupsFileName() {
        return groupsFileName;
    }

    /** This version's groups.yml, as shipped in the jar. */
    String shippedGroupsText() {
        try (var in = getResource(GROUPS_FILE)) {
            return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    YamlConfiguration shippedGroups() {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(shippedGroupsText());
        } catch (InvalidConfigurationException e) {
            throw new IllegalStateException("the shipped groups.yml is broken", e);
        }
        return yaml;
    }

    private String readSettings() {
        setUpGroupsFile(); // groups.yml deleted, or groups put back into config.yml: sort it out first
        YamlConfiguration config = new YamlConfiguration();
        boolean configRead = false;
        try {
            config.load(new File(getDataFolder(), "config.yml"));
            configRead = true;
        } catch (IOException | InvalidConfigurationException e) {
            String problem = "config.yml could not be read: " + firstLine(e.getMessage());
            if (groups != null) {
                getLogger().severe(problem + " Keeping the previous settings.");
                return problem;
            }
            getLogger().severe(problem + " Using the default settings until it is fixed.");
            config = defaultConfig();
        }
        // The groups are read before any setting changes, so a mistake in either file changes nothing.
        YamlConfiguration groupsRoot = null;
        String groupsFrom = GROUPS_FILE;
        File groupsFile = new File(getDataFolder(), GROUPS_FILE);
        boolean oldGroups = configRead && (config.contains("groups") || config.contains("group-aliases"));
        if (groupsFile.isFile()) {
            YamlConfiguration read = new YamlConfiguration();
            try {
                read.load(groupsFile);
                groupsRoot = read;
            } catch (IOException | InvalidConfigurationException e) {
                String problem = GROUPS_FILE + " could not be read: " + firstLine(e.getMessage());
                if (groups != null) {
                    getLogger().severe(problem + " Keeping the previous settings and groups.");
                    return problem;
                }
                getLogger().severe(problem + " Using the built-in groups until it is fixed.");
            }
            if (oldGroups) {
                getLogger().warning("config.yml has groups or group-aliases, which are ignored: item groups are in "
                        + GROUPS_FILE + " now. Move any you want there, then delete them from config.yml.");
            }
        } else if (oldGroups) {
            groupsRoot = config; // they couldn't be moved (setUpGroupsFile said why): use them where they are
            groupsFrom = "config.yml";
        } else if (!configRead) {
            groupsFrom = "config.yml"; // unreadable before its groups could be moved: the built-in groups are in use
        } else if (groupsFile.exists()) {
            getLogger().warning(GROUPS_FILE + " isn't a file (a folder?), so the built-in groups are used. Remove it"
                    + " and run /cgc reload to get a new one.");
        }
        if (configRead) {
            loadedConfig = config;
        }
        String mode = config.getString("match-mode", "all").toLowerCase(Locale.ROOT);
        if (!mode.equals("all") && !mode.equals("any")) {
            getLogger().warning("match-mode must be 'all' or 'any'; using 'all'.");
            mode = "all";
        }
        matchModeAll = mode.equals("all");
        String hopperFed = config.getString("hopper-fed-chests", "labels-only").toLowerCase(Locale.ROOT);
        if (!hopperFed.equals("labels-only") && !hopperFed.equals("any")) {
            getLogger().warning("hopper-fed-chests must be 'labels-only' or 'any'; using 'labels-only'.");
            hopperFed = "labels-only";
        }
        hopperFedLabelsOnly = hopperFed.equals("labels-only");
        allowEmptyChests = config.getBoolean("allow-empty-chests", true);
        debug = config.getBoolean("debug", false);
        traceGolems = config.getBoolean("trace-golems", false);
        PluginPaths.trace = traceGolems ? getLogger()::info : null;
        itemFrameLabels = config.getBoolean("item-frame-labels", true);
        signLabels = config.getBoolean("sign-labels", true);
        overflowBeforeEmpty = config.getBoolean("overflow-before-empty", true);
        returnUnsortableItems = config.getBoolean("return-unsortable-items", true);
        fetchFromOverflow = config.getBoolean("fetch-from-overflow", true);
        long fetchers = wholeSetting(config, "fetchers-per-overflow-chest", 4);
        if (fetchers < 0) {
            getLogger().warning("fetchers-per-overflow-chest must be 0 (no limit) or more (it's " + fetchers + "); using 4.");
            fetchers = 4;
        }
        fetchersPerOverflowChest = fetchers == 0 ? Integer.MAX_VALUE : atMostInt(fetchers); // 0 = no limit
        overflowFetchMin = rangeSetting(config, "overflow-fetch-min", 8, 1, 64);
        overflowFetchWaitSeconds = rangeSetting(config, "overflow-fetch-wait-seconds", 120, 0, 3600);
        carryAmount = rangeSetting(config, "carry-amount", GolemCarry.VANILLA, 1, 64);
        findEnabled = config.getBoolean("find-enabled", true);
        maxGolemsPerClaim = rangeSetting(config, "max-golems-per-claim", 0, 0, 100_000);
        claimBlocksPerExtraGolem = rangeSetting(config, "claim-blocks-per-extra-golem", 0, 0, 10_000_000);
        if (config.contains("max-golems-outside-claims")) {
            getLogger().warning("max-golems-outside-claims is no longer used: golems on unclaimed land aren't limited"
                    + " (see max-golems-per-claim). Delete it from config.yml.");
        }
        findOutsideOwnClaims = config.getBoolean("find-outside-own-claims", false);
        golemsCommandForPlayers = config.getBoolean("golems-command-for-players", false);
        findRadius = rangeSetting(config, "find-radius", 32, 1, 64);
        findMaxRadius = rangeSetting(config, "find-max-radius", 64, 1, 128);
        findHighlightSeconds = rangeSetting(config, "find-highlight-seconds", 10, 0, 120);
        findHighlightCount = rangeSetting(config, "find-highlight-count", 5, 0, 30);
        long homelessRetry = wholeSetting(config, "homeless-retry-minutes", 5);
        if (homelessRetry < 1) {
            getLogger().warning("homeless-retry-minutes must be 1 or more (it's " + homelessRetry + "); using 1.");
            homelessRetry = 1;
        }
        homelessRetryMillis = atMostInt(homelessRetry) * 60_000L;
        if (listener != null) {
            listener.clearHomeless();
        }
        giveWay = config.getBoolean("golems-give-way", true);
        if (traffic != null) {
            traffic.setEnabled(giveWay);
        }
        tidyChests = config.getBoolean("tidy-chests", true);
        avoidTrapdoors = config.getBoolean("avoid-trapdoors", true);
        avoidPortals = config.getBoolean("avoid-portals", true);
        avoidCauldrons = config.getBoolean("avoid-cauldrons", true);
        if (cauldrons != null) {
            cauldrons.setEnabled(avoidCauldrons);
        }
        logGolemDeaths = config.getBoolean("log-golem-deaths", true);
        deliverReach = reachSetting(config, "deliver-reach");
        HomeFinder.setDestinations(destinationSetting(config));
        furnaceFeeding = config.getBoolean("furnace-feeding", true);
        furnaceFuel = fuelSetting(config);
        furnaceTrustedClaims = config.getBoolean("furnace-trusted-claims", true);
        furnaceRefillBelow = rangeSetting(config, "furnace-refill-below", 16, 0, 64);
        furnaceWaitSeconds = rangeSetting(config, "furnace-wait-seconds", 20, 0, 300);
        furnaceTakeOutAt = rangeSetting(config, "furnace-take-out-at", 8, 1, 64);
        furnaceJobsBeforeSorting = rangeSetting(config, "furnace-jobs-before-sorting", 3, 0, 64);
        furnaceFuelAhead = rangeSetting(config, "furnace-fuel-ahead", 16, 0, 64);
        furnaceLavaMinItems = rangeSetting(config, "furnace-lava-min-items", 100, 0, 1000);
        furnaceSplitMin = rangeSetting(config, "furnace-split-min", 8, 1, 64);
        if (listener != null) {
            listener.furnaces().clear();
            listener.fetcher().clear();
            Reach.clearWalkCache();
        }
        takeReach = reachSetting(config, "take-reach");
        searchDistance = rangeSetting(config, "search-distance", HomeFinder.VANILLA_DISTANCE,
                HomeFinder.VANILLA_DISTANCE, HomeFinder.MAX_DISTANCE);
        HomeFinder.setSearchDistance(searchDistance);
        golemToggleItem = GolemModes.parseItem(config.getString("golem-toggle-item", "bamboo"), getLogger());
        modeMarkers = config.getBoolean("mode-markers", true);
        statusLabels = config.getBoolean("status-labels", true);
        statusLabelsEverywhere = config.getBoolean("status-labels-everywhere", false); // not in config.yml: for tests
        greetOtherGolems = config.getBoolean("greet-other-golems", true);
        greetCooldownMillis = minutesSetting(config, "greet-cooldown-minutes", 5);
        sitOnCushions = config.getBoolean("sit-on-cushions", true);
        rescueLostGolems = config.getBoolean("rescue-lost-golems", true);
        lostGolemTeleportHome = config.getBoolean("lost-golem-teleport-home", false);
        fullChestAlerts = config.getBoolean("full-chest-alerts", true);
        joinSummary = config.getBoolean("join-summary", true);
        overflowAlertPercent = rangeSetting(config, "overflow-alert-percent", 90, 0, 100);
        long farAlerts = wholeSetting(config, "far-delivery-alerts", 24);
        if (farAlerts < 0) {
            getLogger().warning("far-delivery-alerts must be 0 or more (it's " + farAlerts + "); using 24.");
            farAlerts = 24;
        }
        farDeliveryAlerts = atMostInt(farAlerts);
        alertCooldownMillis = minutesSetting(config, "alert-cooldown-minutes", 30);
        if (alerts != null) {
            alerts.clearCooldowns();
        }
        modeMarkerHeight = (float) config.getDouble("mode-marker-height", 0.3); // not in config.yml: fine-tuning
        updateCheck = config.getBoolean("update-check", true);
        updateCheckUrl = config.getString("update-check-url", UpdateChecker.DEFAULT_URL); // not in config.yml: for tests
        if (updates != null) {
            updates.configure(updateCheck, updateCheckUrl);
        }
        Set<String> off = new HashSet<>();
        for (String name : stringList(config, "disabled-worlds")) {
            off.add(name.trim().toLowerCase(Locale.ROOT));
            if (getServer().getWorld(name.trim()) == null) {
                getLogger().warning("disabled-worlds: no world named '" + name.trim() + "' (yet); check the spelling.");
            }
        }
        disabledWorlds = Set.copyOf(off);
        if (paths != null) {
            paths.setSearchDistance(searchDistance);
            paths.setAvoidTrapdoors(avoidTrapdoors); // after disabled-worlds: golems there keep vanilla paths
        }
        preferMatchingChests = config.getBoolean("prefer-matching-chests", true);
        // Not in config.yml: for tests. Fixed-length search steps instead of walk-based ones (0 = off).
        fixedStepMillis = Math.max(0, config.getInt("fixed-step-seconds", 0)) * 1000L;
        if (config.contains("matching-chest-timeout-seconds")) {
            getLogger().warning("matching-chest-timeout-seconds is no longer used: golems now get as long as the walk"
                    + " to each chest takes (see search-distance). Delete it from config.yml.");
        }
        ConfigurationSection groupsSection = groupsRoot != null ? groupsRoot : shippedGroups();
        groups = ItemGroups.load(groupsSection.getConfigurationSection("groups"),
                groupsSection.getConfigurationSection("group-aliases"), getLogger(), groupsFrom);
        loadedGroups = groupsRoot;
        groupsFileName = groupsFrom;
        getLogger().info("Loaded " + groups.groupCount() + " item groups (match-mode: " + mode + ").");
        return null;
    }

    private YamlConfiguration defaultConfig() {
        try (var in = getResource("config.yml")) {
            return in == null ? new YamlConfiguration()
                    : YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return new YamlConfiguration();
        }
    }

    static String firstLine(String message) {
        if (message == null) {
            return "unknown error";
        }
        String line = message.strip().lines().findFirst().orElse(message);
        Matcher at = Pattern.compile("line (\\d+), column (\\d+)").matcher(message);
        return at.find() ? line + " (line " + at.group(1) + ", column " + at.group(2) + ")" : line;
    }

    ItemGroups groups() {
        return groups;
    }

    GolemCauldrons cauldrons() {
        return cauldrons;
    }

    boolean matchModeAll() {
        return matchModeAll;
    }

    /** hopper-fed-chests: labels-only. A chest a hopper fills is a destination only through its labels. */
    boolean hopperFedLabelsOnly() {
        return hopperFedLabelsOnly;
    }

    /** False in worlds listed under disabled-worlds: golems there behave as in vanilla. */
    boolean enabledIn(World world) {
        return world == null || disabledWorlds.isEmpty()
                || !disabledWorlds.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    boolean tidyChests() {
        return tidyChests;
    }

    boolean allowEmptyChests() {
        return allowEmptyChests;
    }

    boolean preferMatchingChests() {
        return preferMatchingChests;
    }

    /** Fixed search-step length for tests (hidden setting fixed-step-seconds), or 0 for walk-based steps. */
    long fixedStepMillis() {
        return fixedStepMillis;
    }

    boolean signLabels() {
        return signLabels;
    }

    /** overflow-fetch-min: from a hopper-fed [Overflow] chest, golems fetch an item once this many are there. */
    int overflowFetchMin() {
        return overflowFetchMin;
    }

    /** overflow-fetch-wait-seconds: ...or once it has waited this long. */
    int overflowFetchWaitSeconds() {
        return overflowFetchWaitSeconds;
    }

    int fetchersPerOverflowChest() {
        return fetchersPerOverflowChest;
    }

    /** carry-amount: items a golem carries per trip (vanilla 16). */
    int carryAmount() {
        return carryAmount;
    }

    GolemCarry carry() {
        return carry;
    }

    /** furnace-feeding: golems feed, fuel and empty labelled furnaces. */
    boolean furnaceFeeding() {
        return furnaceFeeding;
    }

    /** furnace-trusted-claims: golems also use furnaces and supplies in claims where their owner has container trust. */
    boolean furnaceTrustedClaims() {
        return furnaceTrustedClaims;
    }

    /** furnace-refill-below: a furnace gets more to cook only once this many or fewer items are waiting in it. */
    int furnaceRefillBelow() {
        return furnaceRefillBelow;
    }

    /** furnace-take-out-at: golems take out what a furnace made once this many are ready (or it has stopped). */
    int furnaceTakeOutAt() {
        return furnaceTakeOutAt;
    }

    /**
     * furnace-jobs-before-sorting: furnace upkeep jobs a golem does in a row while a copper chest
     * waits to be sorted, before it sorts once. 0 = sorting always comes first (the order before 3.1.0).
     */
    int furnaceJobsBeforeSorting() {
        return furnaceJobsBeforeSorting;
    }

    /** furnace-fuel-ahead: fuel golems bring also covers this many more items than are waiting. */
    int furnaceFuelAhead() {
        return furnaceFuelAhead;
    }

    /** furnace-lava-min-items: lava buckets go in only for a backlog of this many items or more (if another fuel is there). */
    int furnaceLavaMinItems() {
        return furnaceLavaMinItems;
    }

    /** furnace-split-min: each furnace a load is split between gets at least this many items. */
    int furnaceSplitMin() {
        return furnaceSplitMin;
    }

    /** furnace-wait-seconds: how long a golem waits at a full furnace before taking its load back to the supply. */
    int furnaceWaitSeconds() {
        return furnaceWaitSeconds;
    }

    /** furnace-fuel: what golems put into furnaces as fuel, most preferred first. */
    List<Material> furnaceFuel() {
        return furnaceFuel;
    }

    /** max-golems-per-claim: golems in one claim that use the plugin (0 = no limit unless claim-blocks-per-extra-golem). */
    int maxGolemsPerClaim() {
        return maxGolemsPerClaim;
    }

    /** claim-blocks-per-extra-golem: each claim's limit grows by one golem per this many claim blocks (0 = off). */
    int claimBlocksPerExtraGolem() {
        return claimBlocksPerExtraGolem;
    }

    GolemLimits limits() {
        return limits;
    }

    /** find-outside-own-claims: players' /cgc find also looks outside claims they own. */
    boolean findOutsideOwnClaims() {
        return findOutsideOwnClaims;
    }

    /** golems-command-for-players: players may use /cgc golems (their own golems only). */
    boolean golemsCommandForPlayers() {
        return golemsCommandForPlayers;
    }

    /** /cgc find (also used by unit tests). */
    void findItems(CommandSender sender, String text, org.bukkit.Location around) {
        itemFinder.find(sender, text, around, null);
    }

    /** /cgc find with a radius (null = find-radius). */
    void findItems(CommandSender sender, String text, org.bukkit.Location around, Integer radius) {
        itemFinder.find(sender, text, around, radius);
    }

    GolemLabels labels() {
        return labels;
    }

    /** GriefPrevention claims and LuckPerms permissions. */
    RouteReport routeReport() {
        return routeReport;
    }

    Claims claims() {
        return claims;
    }

    /** find-radius: how far /cgc find looks (1-64). */
    int findRadius() {
        return findRadius;
    }

    /** find-max-radius: the biggest radius a player can ask /cgc find for (1-128). */
    int findMaxRadius() {
        return findMaxRadius;
    }

    /** find-highlight-count: how many of the nearest containers /cgc find makes glow (0-30). */
    int findHighlightCount() {
        return findHighlightCount;
    }

    /** find-highlight-seconds: how long /cgc find makes containers glow (0 = not at all). */
    int findHighlightSeconds() {
        return findHighlightSeconds;
    }

    boolean fetchFromOverflow() {
        return fetchFromOverflow;
    }

    boolean returnUnsortableItems() {
        return returnUnsortableItems;
    }

    long homelessRetryMillis() {
        return homelessRetryMillis;
    }

    boolean overflowBeforeEmpty() {
        return overflowBeforeEmpty;
    }

    boolean itemFrameLabels() {
        return itemFrameLabels;
    }

    boolean traceGolems() {
        return traceGolems;
    }

    /** furnace-fuel: fuels in order of preference (unknown names and non-fuels are warned about). */
    private List<Material> fuelSetting(YamlConfiguration config) {
        if (!config.isList("furnace-fuel") && !config.isString("furnace-fuel")) {
            return FurnaceFeeder.defaultFuel();
        }
        java.util.LinkedHashSet<Material> fuel = new java.util.LinkedHashSet<>();
        for (String raw : stringList(config, "furnace-fuel")) {
            Material m = Material.matchMaterial(raw.trim().replace(' ', '_'));
            if (m == null || !m.isItem()) {
                getLogger().warning("furnace-fuel: '" + raw + "' isn't an item; ignored.");
            } else if (!m.isFuel()) {
                getLogger().warning("furnace-fuel: " + m.getKey().getKey() + " doesn't burn in a furnace; ignored.");
            } else {
                fuel.add(m);
            }
        }
        return List.copyOf(fuel);
    }

    /** A list setting; one value without brackets (disabled-worlds: world_nether) is a list of one. */
    static List<String> stringList(ConfigurationSection config, String key) {
        return config.isString(key) ? List.of(config.getString(key)) : config.getStringList(key);
    }

    /**
     * A whole-number setting as written. getInt would cut a number too big for an int down to its
     * last 32 bits (4294967328 becomes 32), so a big number stays big here; one too big even for a
     * long counts as the biggest long.
     */
    static long wholeSetting(ConfigurationSection config, String key, int def) {
        Object value = config.get(key);
        if (value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte) {
            return ((Number) value).longValue();
        }
        if (value instanceof Number n) {
            return (long) n.doubleValue(); // BigInteger or a decimal: saturates instead of wrapping around
        }
        return config.getInt(key, def);
    }

    /** A count with no upper limit, as an int: past the biggest int, nothing changes anyway. */
    private static int atMostInt(long value) {
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    /** A whole-number setting kept within min..max; out-of-range values are warned about and clamped. */
    private int rangeSetting(YamlConfiguration config, String key, int def, int min, int max) {
        long value = wholeSetting(config, key, def);
        if (value < min || value > max) {
            int used = Math.clamp(value, min, max);
            getLogger().warning(key + " must be " + min + " to " + max + " (it's " + value + "); using " + used + ".");
            return used;
        }
        return (int) value;
    }

    /** A cooldown in minutes, 0.1 or more (decimals allowed), in milliseconds; less is warned about. */
    private long minutesSetting(YamlConfiguration config, String key, double def) {
        double minutes = config.getDouble(key, def);
        if (!(minutes >= 0.1)) {
            getLogger().warning(key + " must be 0.1 or more (it's " + plain(minutes) + "); using 0.1.");
            minutes = 0.1;
        }
        return (long) (minutes * 60_000L);
    }

    /** A number as typed: 0, 0.05, 1000 (not 0.0 or 1.0E3). */
    static String plain(double d) {
        return Double.isFinite(d) ? java.math.BigDecimal.valueOf(d).stripTrailingZeros().toPlainString() : String.valueOf(d);
    }

    /** destination-containers: chest, trapped_chest, barrel, shulker_box (every colour). */
    private Set<Material> destinationSetting(YamlConfiguration config) {
        List<String> names = config.isList("destination-containers") || config.isString("destination-containers")
                ? stringList(config, "destination-containers") : List.of("chest", "trapped_chest");
        Set<Material> types = java.util.EnumSet.noneOf(Material.class);
        for (String raw : names) {
            String name = raw.trim().toLowerCase(Locale.ROOT).replace("minecraft:", "").replace(' ', '_');
            switch (name) {
                case "chest" -> types.add(Material.CHEST);
                case "trapped_chest" -> types.add(Material.TRAPPED_CHEST);
                case "barrel" -> types.add(Material.BARREL);
                case "shulker_box", "shulker_boxes" -> types.addAll(org.bukkit.Tag.SHULKER_BOXES.getValues());
                default -> getLogger().warning("destination-containers: '" + raw
                        + "' isn't one of chest, trapped_chest, barrel, shulker_box; ignored.");
            }
        }
        if (types.isEmpty()) {
            getLogger().warning("destination-containers is empty: golems won't put items anywhere.");
        }
        return types;
    }

    /** A reach setting in chest rows, kept within what golems can do (2, vanilla, up to Reach.MAX). */
    private int reachSetting(YamlConfiguration config, String key) {
        long value = wholeSetting(config, key, Reach.VANILLA);
        if (value < Reach.VANILLA || value > Reach.MAX) {
            getLogger().warning(key + " must be " + Reach.VANILLA + " to " + Reach.MAX + " (chest rows); using "
                    + Math.clamp(value, Reach.VANILLA, Reach.MAX) + ".");
        }
        return Math.clamp(value, Reach.VANILLA, Reach.MAX);
    }

    /** How many chest rows up golems deliver to (2 = vanilla). */
    int deliverReach() {
        return deliverReach;
    }

    /** How many chest rows up golems take from copper and [Overflow] chests (2 = vanilla). */
    int takeReach() {
        return takeReach;
    }

    /** How far golems look for chests, in blocks each way sideways (32 = vanilla, up to 128). */
    int searchDistance() {
        return searchDistance;
    }

    /**
     * True if the plugin handles this entity: a copper golem (never any other mob, even if Paper
     * someday fires its sorting events for others), in a world that isn't disabled, that a
     * player hasn't switched to vanilla.
     */
    boolean manages(Entity golem) {
        return golem instanceof org.bukkit.entity.CopperGolem && enabledIn(golem.getWorld())
                && (modes == null || !modes.isVanilla(golem))
                && (limits == null || !limits.isOver(golem.getUniqueId()));
    }

    /** This golem went over a golem limit, or back under one: refresh its path settings. */
    void limitChanged(UUID golem) {
        if (paths != null && getServer().getEntity(golem) instanceof org.bukkit.entity.CopperGolem copper) {
            paths.refresh(copper);
        }
    }

    /** A player switched this golem's mode: drop what the plugin was doing with it. */
    void modeChanged(Entity golem) {
        if (paths != null) {
            paths.refresh(golem);
        }
        if (listener != null) {
            listener.golemModeChanged(golem);
        }
    }

    /** The item players right-click a golem with to switch its mode, or null if switching is off. */
    Material golemToggleItem() {
        return golemToggleItem;
    }

    boolean greetOtherGolems() {
        return greetOtherGolems;
    }

    long greetCooldownMillis() {
        return greetCooldownMillis;
    }

    boolean sitOnCushions() {
        return sitOnCushions;
    }

    boolean statusLabels() {
        return statusLabels;
    }

    boolean statusLabelsEverywhere() {
        return statusLabelsEverywhere;
    }

    SortListener sortListener() {
        return listener;
    }

    /** Debug's record of chest lids golems opened; null before onEnable. */
    ChestVisits chestVisits() {
        return chestVisits;
    }

    LidWatch lidWatch() {
        return lidWatch;
    }

    GolemGreetings greetings() {
        return greetings;
    }

    GolemCushions cushions() {
        return cushions;
    }

    GolemTraffic traffic() {
        return traffic;
    }

    GolemGestures gestures() {
        return gestures;
    }

    GolemModes modes() {
        return modes;
    }

    boolean modeMarkers() {
        return modeMarkers;
    }

    float modeMarkerHeight() {
        return modeMarkerHeight;
    }

    GolemRescue rescue() {
        return rescue;
    }

    boolean rescueLostGolems() {
        return rescueLostGolems;
    }

    boolean lostGolemTeleportHome() {
        return lostGolemTeleportHome;
    }

    GolemStats stats() {
        return stats;
    }

    boolean joinSummary() {
        return joinSummary;
    }

    Alerts alerts() {
        return alerts;
    }

    boolean fullChestAlerts() {
        return fullChestAlerts;
    }

    int farDeliveryAlerts() {
        return farDeliveryAlerts;
    }

    int overflowAlertPercent() {
        return overflowAlertPercent;
    }

    long alertCooldownMillis() {
        return alertCooldownMillis;
    }

    boolean avoidPortals() {
        return avoidPortals;
    }

    boolean avoidCauldrons() {
        return avoidCauldrons;
    }

    boolean logGolemDeaths() {
        return logGolemDeaths;
    }

    boolean debug() {
        return debug;
    }

    /**
     * The world a sender is in, for coordinates given without one: a player's or entity's own
     * world, a command block's world, else the first world (the console).
     */
    static World worldOf(CommandSender sender, org.bukkit.Server server) {
        if (sender instanceof org.bukkit.entity.Entity e) {
            return e.getWorld();
        }
        if (sender instanceof org.bukkit.command.BlockCommandSender b) {
            return b.getBlock().getWorld();
        }
        return server.getWorlds().getFirst();
    }

    /** The permission a player needs for a subcommand (admins may use them all); null = anyone who can use /cgc. */
    private static String permissionFor(String sub) {
        return switch (sub) {
            case "find" -> "coppergolemclerk.find";
            case "check" -> "coppergolemclerk.check";
            case "route" -> "coppergolemclerk.route";
            case "label" -> "coppergolemclerk.label";
            case "overflow" -> "coppergolemclerk.overflow";
            case "storage" -> "coppergolemclerk.storage";
            case "stats" -> "coppergolemclerk.stats";
            case "golems" -> "coppergolemclerk.golems";
            case "getmanual" -> "coppergolemclerk.getmanual";
            case "", "help", "?" -> null;
            default -> "coppergolemclerk.admin";
        };
    }

    /** True if this sender may use this subcommand now (permission, and the setting that turns it on). */
    boolean mayUse(CommandSender sender, String sub) {
        if (sub.equals("find") && !findEnabled) {
            return false;
        }
        if (sender.hasPermission("coppergolemclerk.admin")) {
            return true;
        }
        if (sub.equals("golems") && !golemsCommandForPlayers) {
            return false;
        }
        String permission = permissionFor(sub);
        return permission == null || sender.hasPermission(permission);
    }

    private final class Command implements BasicCommand {

        @Override
        public void execute(CommandSourceStack source, String[] args) {
            CommandSender sender = source.getSender();
            String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            try {
                run(sender, sub, args);
            } catch (IllegalArgumentException e) {
                sender.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            }
        }

        private void run(CommandSender sender, String sub, String[] args) {
            boolean admin = sender.hasPermission("coppergolemclerk.admin");
            if (!mayUse(sender, sub)) {
                String why = sub.equals("find") && !findEnabled ? "/cgc find is turned off on this server (find-enabled: false)."
                        : sub.equals("golems") && !golemsCommandForPlayers ? "/cgc golems is for admins on this server."
                        : HelpText.names().contains(sub) ? "You don't have permission for /cgc " + sub + "."
                        : "Unknown command '" + sub + "'.";
                sender.sendMessage(Component.text(why, NamedTextColor.RED));
                HelpText.send(sender, null, s -> mayUse(sender, s));
                return;
            }
            if (!admin && args.length > 2 && !sub.equals("find") && !sub.equals("help") && !sub.equals("getmanual")) {
                throw new IllegalArgumentException("Only admins can give a position or 'all'.");
            }
            if (!admin && sub.equals("golems") && args.length > 1 && !(args.length == 2 && args[1].matches("-?\\d+"))) {
                throw new IllegalArgumentException("Only admins can give a position or 'all'.");
            }
            switch (sub) {
                case "find" -> { // find-enabled: false is turned away by mayUse above
                    if (args.length < 2) {
                        throw new IllegalArgumentException(sender instanceof Player
                                ? "Usage: /cgc find <item, group, pattern, #tag or enchantment> [radius]"
                                : "Usage: /cgc find <item> <x> <y> <z> [world] [radius]");
                    }
                    findCommand(sender, args);
                }
                case "reload" -> {
                    String problem = loadSettings();
                    if (problem != null) {
                        sender.sendMessage(Component.text(problem + " Nothing changed; fix the file and reload again.",
                                NamedTextColor.RED));
                    } else {
                        sender.sendMessage(Component.text("Copper Golem Clerk config reloaded ("
                                + groups.groupCount() + " groups).", NamedTextColor.GREEN));
                    }
                }
                case "check" -> {
                    Block at = blockArg(sender, args);
                    if (at != null) {
                        reports.checkChest(sender, at, sender instanceof Player p
                                ? p.getInventory().getItemInMainHand() : ItemStack.empty());
                        return;
                    }
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(Component.text("Only players can use this.", NamedTextColor.RED));
                        return;
                    }
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    Block target = player.getTargetBlockExact(6);
                    if (target != null && target.getState(false) instanceof Container) {
                        if (!player.hasPermission(Claims.ALL_CLAIMS) && !claims.mayOpen(player, target)) {
                            sender.sendMessage(Component.text("You can't open that container (locked, or in someone else's"
                                    + " claim), so you can't check it either.", NamedTextColor.RED));
                            return;
                        }
                        reports.checkChest(player, target, hand);
                        return;
                    }
                    if (hand.isEmpty()) {
                        sender.sendMessage(Component.text("Look at a chest to see what it takes, or hold an item to see its groups.",
                                NamedTextColor.YELLOW));
                        return;
                    }
                    List<String> names = groups.namesOf(hand.getType());
                    sender.sendMessage(Component.text(hand.getType().name() + ": "
                            + (names.isEmpty() ? "no groups (exact-match sorting only)" : String.join(", ", names)),
                            NamedTextColor.AQUA));
                    // Groups alone don't say where it goes: labels and nearer chests decide that.
                    routeReport.nearest(player, player.getLocation(), hand, b -> claims.seesInto(player, b));
                }
                case "route" -> {
                    if (args.length >= 4) { // /cgc route <x> <y> <z> [world] <item>
                        if (args.length < 5) {
                            throw new IllegalArgumentException("From the console: /cgc route <x> <y> <z> [world] <item>");
                        }
                        Block at = blockArg(sender, java.util.Arrays.copyOf(args, args.length - 1));
                        if (at == null || !(at.getState(false) instanceof Container)) {
                            sender.sendMessage(Component.text("Look at a chest to see where golems at it would take an item.",
                                    NamedTextColor.YELLOW));
                            return;
                        }
                        routeReport.report(sender, at, new ItemStack(routeItem(args[args.length - 1])));
                        return;
                    }
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(Component.text("From the console: /cgc route <x> <y> <z> [world] <item>", NamedTextColor.RED));
                        return;
                    }
                    Block target = player.getTargetBlockExact(6);
                    if (target == null || !(target.getState(false) instanceof Container)) {
                        sender.sendMessage(Component.text("Look at a chest to see where golems at it would take an item.",
                                NamedTextColor.YELLOW));
                        return;
                    }
                    if (!player.hasPermission(Claims.ALL_CLAIMS) && !claims.mayOpen(player, target)) {
                        sender.sendMessage(Component.text("You can't open that container (locked, or in someone else's"
                                + " claim), so you can't route from it either.", NamedTextColor.RED));
                        return;
                    }
                    ItemStack item = args.length > 1 ? new ItemStack(routeItem(args[1])) : player.getInventory().getItemInMainHand();
                    if (item.isEmpty()) {
                        sender.sendMessage(Component.text("Hold an item, or name one: /cgc route <item>.", NamedTextColor.YELLOW));
                        return;
                    }
                    routeReport.report(player, target, item, b -> claims.seesInto(player, b));
                }
                case "label" -> {
                    Block at = blockArg(sender, args);
                    if (at != null) {
                        labelAdvisor.report(sender, at);
                        return;
                    }
                    if (!(sender instanceof Player player)) {
                        sender.sendMessage(Component.text("From the console: /cgc label <x> <y> <z> [world]", NamedTextColor.RED));
                        return;
                    }
                    Block target = player.getTargetBlockExact(6);
                    if (target == null || !(target.getState(false) instanceof Container)) {
                        sender.sendMessage(Component.text("Look at a chest to get a label suggestion for it.", NamedTextColor.YELLOW));
                        return;
                    }
                    if (!player.hasPermission(Claims.ALL_CLAIMS) && !claims.mayOpen(player, target)) {
                        sender.sendMessage(Component.text("You can't open that container (locked, or in someone else's"
                                + " claim), so you can't get a label for it either.", NamedTextColor.RED));
                        return;
                    }
                    labelAdvisor.report(player, target);
                }
                case "overflow" -> {
                    Block at = blockArg(sender, args);
                    if (at != null) {
                        reports.overflow(sender, at.getLocation(), state -> true);
                    } else if (sender instanceof Player player) {
                        boolean all = player.hasPermission(Claims.ALL_CLAIMS);
                        reports.overflow(player, player.getLocation(), state -> all || claims.mayOpen(player, state));
                    } else {
                        sender.sendMessage(Component.text("From the console: /cgc overflow <x> <y> <z> [world]", NamedTextColor.RED));
                    }
                }
                case "storage" -> {
                    Block at = blockArg(sender, args);
                    if (at != null) {
                        storageReport.report(sender, at.getLocation(), state -> true);
                    } else if (sender instanceof Player player) {
                        boolean all = player.hasPermission(Claims.ALL_CLAIMS);
                        storageReport.report(player, player.getLocation(), state -> all || claims.mayOpen(player, state));
                    } else {
                        sender.sendMessage(Component.text("From the console: /cgc storage <x> <y> <z> [world]", NamedTextColor.RED));
                    }
                }
                case "version" -> updates.report(sender);
                case "settings" -> settingsReport.report(sender, args.length > 1 ? args[1] : null);
                case "config" -> configCommand.run(sender, args);
                case "groups" -> groupsReport.report(sender, args);
                case "stats" -> stats.report(sender);
                case "getmanual" -> manual.run(sender, args);
                case "golems" -> {
                    RadiusArgs.Golems parsed = RadiusArgs.parseGolems(List.of(args).subList(1, args.length));
                    org.bukkit.Location spot = null;
                    if (parsed.hasPosition()) {
                        World world = parsed.world() != null ? getServer().getWorld(parsed.world())
                                : senderWorld(sender);
                        if (world == null) {
                            throw new IllegalArgumentException("No world named '" + parsed.world() + "'.");
                        }
                        spot = new org.bukkit.Location(world, parsed.x() + 0.5, parsed.y(), parsed.z() + 0.5);
                    } else if (parsed.radius() != null && !(sender instanceof Player)) {
                        throw new IllegalArgumentException("From the console: /cgc golems <x> <y> <z> [world] [radius]");
                    }
                    // not held to find-max-radius: listing golems searches nothing, and players see only their own
                    finder.report(sender, parsed.all(), spot, parsed.radius());
                }
                case "", "help", "?" -> HelpText.send(sender, args.length > 1 ? args[1] : null, s -> mayUse(sender, s));
                default -> {
                    sender.sendMessage(Component.text("Unknown command '" + args[0] + "'.", NamedTextColor.RED));
                    HelpText.send(sender, null, s -> mayUse(sender, s));
                }
            }
        }

        /**
         * /cgc find <item...> [radius] for players (around them), or
         * /cgc find <item> <x> <y> <z> [world] [radius] (also from the console). The item may be
         * several words ("birch log") and may end in a number ("music disc 13").
         */
        private void findCommand(CommandSender sender, String[] args) {
            List<String> words = List.of(args).subList(1, args.length);
            RadiusArgs.Find parsed = RadiusArgs.parseFind(words, text -> {
                ItemGroups.Rule rule = groups.signRule(text);
                return rule != null && (rule.meaning().equals("item") || rule.meaning().equals("item and its dyed versions"));
            });
            org.bukkit.Location around = null;
            if (parsed.hasPosition()) {
                World world = parsed.world() != null ? getServer().getWorld(parsed.world())
                        : senderWorld(sender);
                if (world == null) {
                    throw new IllegalArgumentException("No world named '" + parsed.world() + "'.");
                }
                around = new org.bukkit.Location(world, parsed.x() + 0.5, parsed.y(), parsed.z() + 0.5);
            }
            if (around == null) {
                if (!(sender instanceof Player player)) {
                    throw new IllegalArgumentException("From the console: /cgc find <item> <x> <y> <z> [world] [radius]");
                }
                around = player.getLocation();
            } else if (!sender.hasPermission("coppergolemclerk.admin")) {
                throw new IllegalArgumentException("Only admins can search around another spot.");
            }
            Integer radius = limitRadius(sender, parsed.radius());
            itemFinder.find(sender, parsed.item(), around, radius);
        }

        /** The radius held to find-max-radius for a player who can't see into every claim (they're told); others as asked. */
        private Integer limitRadius(CommandSender sender, Integer asked) {
            boolean unlimited = !(sender instanceof Player) || sender.hasPermission(Claims.ALL_CLAIMS);
            Integer used = RadiusArgs.limit(asked, findMaxRadius, findRadius, unlimited);
            if (used != null && !used.equals(asked)) {
                sender.sendMessage(Component.text("The most you can search is " + used + " blocks (find-max-radius); using "
                        + used + ".", NamedTextColor.YELLOW));
            }
            return used;
        }

        /** The block at "<x> <y> <z> [world]" after the subcommand, or null if not given. */
        /** An item named on the command line (case doesn't matter), or an error saying so. */
        private Material routeItem(String name) {
            Material m = Material.matchMaterial(name);
            if (m == null || m.isLegacy() || !m.isItem() || m.isAir()) {
                throw new IllegalArgumentException("No item named '" + name + "'.");
            }
            return m;
        }

        private World senderWorld(CommandSender sender) {
            return worldOf(sender, getServer());
        }

        private Block blockArg(CommandSender sender, String[] args) {
            if (args.length < 4) {
                return null;
            }
            int x, y, z;
            try {
                x = Integer.parseInt(args[1]);
                y = Integer.parseInt(args[2]);
                z = Integer.parseInt(args[3]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Give whole-number coordinates: <x> <y> <z> [world]");
            }
            World world = args.length > 4 ? getServer().getWorld(args[4])
                    : senderWorld(sender);
            if (world == null) {
                throw new IllegalArgumentException("No world named '" + args[4] + "'.");
            }
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                throw new IllegalArgumentException("That spot isn't loaded (golems only work in loaded chunks).");
            }
            return world.getBlockAt(x, y, z);
        }

        /** find-radius and find-max-radius as radius suggestions, for a word that is empty or digits so far. */
        private List<String> radiusSuggestions(String typed) {
            if (!typed.chars().allMatch(Character::isDigit)) {
                return List.of();
            }
            return List.of(String.valueOf(findRadius), String.valueOf(findMaxRadius)).stream().distinct()
                    .filter(r -> r.startsWith(typed)).toList();
        }

        @Override
        public Collection<String> suggest(CommandSourceStack source, String[] args) {
            CommandSender who = source.getSender();
            boolean admin = who.hasPermission("coppergolemclerk.admin");
            if (args.length <= 1) {
                String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
                return HelpText.names().stream().filter(s -> s.startsWith(prefix)).filter(s -> mayUse(who, s)).toList();
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("find")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String group : groups.groupNames()) {
                    if (group.startsWith(prefix)) {
                        out.add(group);
                    }
                }
                for (Material m : Material.values()) {
                    if (m.isLegacy() || !m.isItem()) {
                        continue; // a legacy material has no key: getKey() throws
                    }
                    String key = m.getKey().getKey();
                    if (key.startsWith(prefix) && out.size() < 100) {
                        out.add(key);
                    }
                }
                for (String enchantment : EnchantmentSearch.suggestions(prefix)) {
                    if (!out.contains(enchantment)) {
                        out.add(enchantment);
                    }
                }
                return out;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("route")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (Material m : Material.values()) {
                    if (!m.isLegacy() && m.isItem() && out.size() < 100 && m.getKey().getKey().startsWith(prefix)) {
                        out.add(m.getKey().getKey());
                    }
                }
                return out;
            }
            if (args.length >= 3 && args[0].equalsIgnoreCase("find")) {
                return radiusSuggestions(args[args.length - 1]);
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("golems")) {
                List<String> out = new ArrayList<>(radiusSuggestions(args[1]));
                if (admin && "all".startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add("all");
                }
                return out;
            }
            if (args.length >= 2 && args[0].equalsIgnoreCase("config") && admin) {
                return configCommand.suggest(args);
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("settings") && admin) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                if ("all".startsWith(prefix)) {
                    out.add("all");
                }
                for (String key : shippedConfig().getKeys(false)) {
                    if (key.startsWith(prefix) && !key.equals("groups") && !key.equals("group-aliases")) {
                        out.add(key);
                    }
                }
                return out;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("groups") && admin) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                if ("item".startsWith(prefix)) {
                    out.add("item");
                }
                for (String group : groups.groupNames()) {
                    if (group.startsWith(prefix)) {
                        out.add(group);
                    }
                }
                return out;
            }
            if (args.length == 3 && args[0].equalsIgnoreCase("groups") && args[1].equalsIgnoreCase("item") && admin) {
                String prefix = args[2].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (Material m : Material.values()) {
                    if (m.isLegacy() || !m.isItem()) {
                        continue; // a legacy material has no key: getKey() throws
                    }
                    String key = m.getKey().getKey();
                    if (key.startsWith(prefix) && out.size() < 100) {
                        out.add(key);
                    }
                }
                return out;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("getmanual") && admin) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                return getServer().getOnlinePlayers().stream().map(Player::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix)).sorted().toList();
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("help")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                return HelpText.names().stream().filter(s -> s.startsWith(prefix)).toList();
            }
            return List.of();
        }

        @Override
        public boolean canUse(CommandSender sender) {
            for (String sub : List.of("find", "check", "route", "label", "overflow", "storage", "stats", "golems", "getmanual")) {
                if (mayUse(sender, sub)) {
                    return true;
                }
            }
            return sender.hasPermission("coppergolemclerk.admin");
        }
    }

    LabelAdvisor labelAdvisor() {
        return labelAdvisor;
    }

    ManualBook manual() {
        return manual;
    }

    ChestReports reports() {
        return reports;
    }
}
