package com.exigentsol.coppergolemclerk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * /cgc find <item>: which containers near you hold an item (or a group, pattern or tag, as
 * on a sign label), nearest first, counting items inside shulker boxes too. An enchantment
 * finds the books and gear that have it (see EnchantmentSearch). The containers
 * glow for you (only you) for find-highlight-seconds.
 *
 * Players only see containers in GriefPrevention claims they own (find-outside-own-claims
 * also allows unclaimed ones and claims where they have container trust), never locked
 * ones. Nothing hints at the containers they can't see. Only coppergolemclerk.allclaims
 * (and the console) see into every claim.
 */
final class ItemFinder implements Listener {

    private static final int LIST_MAX = 10;
    /** How many kinds of enchanted item a container's line names. */
    private static final int DETAILS_MAX = 4;
    /** A player can search again after this long. */
    private static final long COOLDOWN_MILLIS = 2_000;

    /** One container (both halves of a double chest) holding the item. */
    private record Hit(List<Block> blocks, Block first, String what, Found found, double distance) {
        int count() {
            return found.direct + found.nested;
        }

        int inShulkers() {
            return found.nested;
        }
    }

    /** What one container holds of what was searched for. */
    private static final class Found {
        private int direct;
        private int nested;
        /** Enchanted books among them (enchantment search only). */
        private int books;
        /** "book (Looting III)" and how many, books first (enchantment search only). */
        private final Map<String, Integer> details = new java.util.LinkedHashMap<>();

        private boolean isEmpty() {
            return direct + nested == 0;
        }
    }

    /** Make a highlight invisible to everyone but the player it's shown to. Unit tests swap this out. */
    static java.util.function.Consumer<BlockDisplay> hideFromOthers = d -> d.setVisibleByDefault(false);

    private final CopperGolemClerk plugin;
    private final Map<UUID, List<BlockDisplay>> highlights = new HashMap<>();
    private final Map<UUID, Long> lastSearch = new HashMap<>();

    ItemFinder(CopperGolemClerk plugin) {
        this.plugin = plugin;
    }

    /** Run /cgc find for this item text around a spot, within find-radius. */
    void find(CommandSender sender, String text, Location around) {
        find(sender, text, around, null);
    }

    /** Run /cgc find for this item text around a spot, within this radius (null: find-radius). */
    void find(CommandSender sender, String text, Location around, Integer askedRadius) {
        if (sender instanceof Player p && !p.hasPermission("coppergolemclerk.admin")) {
            long now = System.currentTimeMillis();
            Long last = lastSearch.get(p.getUniqueId());
            if (last != null && now - last < COOLDOWN_MILLIS) {
                throw new IllegalArgumentException("Wait a moment before searching again.");
            }
        }
        EnchantmentSearch enchanted = EnchantmentSearch.parse(text, plugin.groups());
        ItemGroups.Rule rule = enchanted != null ? enchanted.rule() : plugin.groups().signRule(text);
        if (rule == null) {
            throw new IllegalArgumentException("'" + text + "' isn't an item, group, pattern, tag or enchantment.");
        }
        if (sender instanceof Player p && !p.hasPermission("coppergolemclerk.admin")) {
            lastSearch.put(p.getUniqueId(), System.currentTimeMillis()); // only real searches count: a typo can be retyped at once
        }
        Predicate<Material> wanted = rule.test();
        Predicate<Material> related = enchanted != null ? null : relatedTo(text, rule);
        Map<Material, Integer> relatedCounts = new java.util.EnumMap<>(Material.class);
        boolean seesAll = !(sender instanceof Player) || sender.hasPermission(Claims.ALL_CLAIMS);
        Player player = sender instanceof Player p ? p : null;
        int radius = askedRadius != null ? askedRadius : plugin.findRadius();

        List<Hit> hits = new ArrayList<>();
        Set<Block> seen = new HashSet<>();
        World world = around.getWorld();
        Block at = around.getBlock();
        // Only chunks that are already loaded are looked at, never loaded for the search. A big radius
        // would make a lot of chunk spots to ask about, so then the loaded chunks are walked instead.
        long spots = ((2L * radius >> 4) + 2) * ((2L * radius >> 4) + 2);
        List<Chunk> chunks = new ArrayList<>();
        Chunk[] loadedChunks = world.getLoadedChunks();
        if (spots > loadedChunks.length) {
            for (Chunk chunk : loadedChunks) {
                if (Math.abs(((long) chunk.getX() << 4) + 8 - at.getX()) <= radius + 8
                        && Math.abs(((long) chunk.getZ() << 4) + 8 - at.getZ()) <= radius + 8) {
                    chunks.add(chunk);
                }
            }
        } else {
            for (int cx = (at.getX() - radius) >> 4; cx <= (at.getX() + radius) >> 4; cx++) {
                for (int cz = (at.getZ() - radius) >> 4; cz <= (at.getZ() + radius) >> 4; cz++) {
                    if (world.isChunkLoaded(cx, cz)) {
                        chunks.add(world.getChunkAt(cx, cz));
                    }
                }
            }
        }
        for (Chunk chunk : chunks) {
            for (BlockState state : ContainerIndex.blockEntities.apply(chunk)) {
                if (!(state instanceof Container container) || seen.contains(state.getBlock())) {
                    continue;
                }
                Block block = state.getBlock();
                if (Math.abs(block.getX() - at.getX()) > radius || Math.abs(block.getZ() - at.getZ()) > radius
                        || Math.abs(block.getY() - at.getY()) > radius) {
                    continue;
                }
                Inventory inventory = container.getInventory();
                List<Block> blocks = ChestLabels.blocksOf(inventory);
                if (blocks.isEmpty()) {
                    blocks = List.of(block);
                }
                seen.addAll(blocks);
                Found found = enchanted != null ? count(inventory, enchanted) : count(inventory, wanted);
                Map<Material, Integer> others = related == null ? Map.of() : countByType(inventory, related);
                if (found.isEmpty() && others.isEmpty()) {
                    continue;
                }
                if (!seesAll && !visible(player, state)) {
                    continue; // not theirs to look into: not even counted
                }
                others.forEach((type, n) -> relatedCounts.merge(type, n, Integer::sum));
                if (found.isEmpty()) {
                    continue;
                }
                hits.add(new Hit(blocks, block, describe(state, inventory), found,
                        block.getLocation().clone().add(0.5, 0.5, 0.5).distance(around)));
            }
        }
        hits.sort((a, b) -> Double.compare(a.distance(), b.distance()));
        report(sender, text, rule, enchanted, hits, radius, around);
        unloadedNote(sender, at, radius, chunks);
        hint(sender, text, relatedCounts);
        String level = enchanted == null ? null : enchanted.levelHint(askedRadius);
        if (level != null) {
            sender.sendMessage(Component.text(level, NamedTextColor.GRAY));
        }
        if (player != null) {
            highlight(player, hits);
        }
    }

    /**
     * Other items with the search words in their name, for a search that took the text as one
     * item or a group: "torch" is the torch item, so copper, soul and redstone torches are left
     * out. Null when the search already matched by name (or was a pattern, tag or @kind).
     */
    static Predicate<Material> relatedTo(String text, ItemGroups.Rule rule) {
        String trimmed = text.trim();
        if (trimmed.contains("*") || trimmed.startsWith("#") || trimmed.startsWith("@")
                || rule.meaning().startsWith("items with")) {
            return null;
        }
        String[] words = ItemGroups.words(trimmed);
        Predicate<Material> wanted = rule.test();
        return m -> m.isItem() && !wanted.test(m) && ItemGroups.containsWords(m.name(), words);
    }

    /** How many of each item this predicate takes are in the inventory, shulker boxes included. */
    private static Map<Material, Integer> countByType(Inventory inventory, Predicate<Material> which) {
        Map<Material, Integer> found = new java.util.EnumMap<>(Material.class);
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            if (which.test(stack.getType())) {
                found.merge(stack.getType(), stack.getAmount(), Integer::sum);
            }
            if (stack.getItemMeta() instanceof BlockStateMeta meta && meta.hasBlockState()
                    && meta.getBlockState() instanceof ShulkerBox box) {
                for (ItemStack inner : box.getInventory().getContents()) {
                    if (inner != null && !inner.isEmpty() && which.test(inner.getType())) {
                        found.merge(inner.getType(), inner.getAmount(), Integer::sum);
                    }
                }
            }
        }
        return found;
    }

    /** "Also nearby: 264 copper torch, 24 redstone torch. /cgc find *torch* finds every kind." */
    static String hintText(String text, Map<Material, Integer> related) {
        if (related.isEmpty()) {
            return null;
        }
        List<Map.Entry<Material, Integer>> entries = new ArrayList<>(related.entrySet());
        entries.sort((a, b) -> b.getValue() != a.getValue().intValue() ? b.getValue() - a.getValue()
                : a.getKey().name().compareTo(b.getKey().name()));
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < Math.min(5, entries.size()); i++) {
            parts.add(entries.get(i).getValue() + " " + name(entries.get(i).getKey()));
        }
        String more = entries.size() > 5 ? " and " + (entries.size() - 5) + " more kinds" : "";
        String pattern = "*" + String.join("_", ItemGroups.words(text)) + "*";
        return "Also nearby: " + String.join(", ", parts) + more + ". /cgc find " + pattern
                + " finds everything with \"" + text.trim() + "\" in its name.";
    }

    private static String name(Material type) {
        return type.getKey().getKey().replace('_', ' ');
    }

    private void hint(CommandSender sender, String text, Map<Material, Integer> related) {
        String line = hintText(text, related);
        if (line != null) {
            sender.sendMessage(Component.text(line, NamedTextColor.GRAY));
        }
    }

    /** The books and gear with the enchantment in this inventory, shulker boxes included. */
    private static Found count(Inventory inventory, EnchantmentSearch wanted) {
        Found found = new Found();
        Map<String, Integer> gear = new java.util.LinkedHashMap<>();
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            found.direct += add(stack, wanted, found, gear);
            if (stack.getItemMeta() instanceof BlockStateMeta meta && meta.hasBlockState()
                    && meta.getBlockState() instanceof ShulkerBox box) {
                for (ItemStack inner : box.getInventory().getContents()) {
                    if (inner != null && !inner.isEmpty()) {
                        found.nested += add(inner, wanted, found, gear);
                    }
                }
            }
        }
        found.details.putAll(gear); // after the books
        return found;
    }

    /** Note this stack if it has the enchantment; how many items that is. */
    private static int add(ItemStack stack, EnchantmentSearch wanted, Found found, Map<String, Integer> gear) {
        Map<org.bukkit.enchantments.Enchantment, Integer> has = wanted.on(stack);
        if (has.isEmpty()) {
            return 0;
        }
        boolean book = EnchantmentSearch.isBook(stack);
        if (book) {
            found.books += stack.getAmount();
        }
        (book ? found.details : gear).merge(EnchantmentSearch.describe(stack, has), stack.getAmount(), Integer::sum);
        return stack.getAmount();
    }

    /** ": 2 book (Looting III), diamond sword (Looting I)", or nothing for a search by item. */
    private static String details(Found found) {
        if (found.details.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        found.details.forEach((what, n) -> parts.add((n > 1 ? n + " " : "") + what));
        int more = parts.size() - DETAILS_MAX;
        return ": " + String.join(", ", parts.subList(0, Math.min(DETAILS_MAX, parts.size())))
                + (more > 0 ? " and " + more + " more" + (more == 1 ? " kind" : " kinds") : "");
    }

    /** "2 books and 1 other item with Looting". */
    private static String enchantedTotal(EnchantmentSearch search, List<Hit> hits, int total) {
        int books = hits.stream().mapToInt(h -> h.found().books).sum();
        int gear = total - books;
        String bookText = books + (books == 1 ? " book" : " books");
        String gearText = gear + (books > 0 ? " other" : "") + (gear == 1 ? " item" : " items");
        return (gear == 0 ? bookText : books == 0 ? gearText : bookText + " and " + gearText) + " with " + search.what();
    }

    /** The items matching in this inventory, shulker boxes included. */
    private static Found count(Inventory inventory, Predicate<Material> wanted) {
        Found found = new Found();
        for (ItemStack stack : inventory.getStorageContents()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            if (wanted.test(stack.getType())) {
                found.direct += stack.getAmount();
            }
            if (stack.getItemMeta() instanceof BlockStateMeta meta && meta.hasBlockState()
                    && meta.getBlockState() instanceof ShulkerBox box) {
                for (ItemStack inner : box.getInventory().getContents()) {
                    if (inner != null && !inner.isEmpty() && wanted.test(inner.getType())) {
                        found.nested += inner.getAmount();
                    }
                }
            }
        }
        return found;
    }

    private String describe(BlockState state, Inventory inventory) {
        String type = state.getType().getKey().getKey().replace('_', ' ');
        ChestLabels.Labels labels = ChestLabels.of(inventory, plugin.groups(), plugin.itemFrameLabels(), plugin.signLabels());
        return labels.names().isEmpty() ? type : type + " " + String.join("", labels.names());
    }

    /** Say so when some chunks in range weren't loaded: they weren't searched, so "no X" may be wrong. */
    private static void unloadedNote(CommandSender sender, Block at, int radius, List<Chunk> searched) {
        int minX = (at.getX() - radius) >> 4, maxX = (at.getX() + radius) >> 4;
        int minZ = (at.getZ() - radius) >> 4, maxZ = (at.getZ() + radius) >> 4;
        long inRange = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
        long loaded = searched.stream().filter(c -> c.getX() >= minX && c.getX() <= maxX
                && c.getZ() >= minZ && c.getZ() <= maxZ).count();
        long unloaded = inRange - loaded;
        if (unloaded <= 0) {
            return;
        }
        String note = inRange <= 100_000
                ? unloaded + " of the " + inRange + " chunks in range " + (unloaded == 1 ? "isn't" : "aren't")
                        + " loaded, so " + (unloaded == 1 ? "it wasn't" : "they weren't") + " searched."
                : "Only loaded chunks were searched; most of this area isn't loaded.";
        sender.sendMessage(Component.text(note, NamedTextColor.GRAY));
    }

    private void report(CommandSender sender, String text, ItemGroups.Rule rule, EnchantmentSearch enchanted, List<Hit> hits,
                        int radius, Location around) {
        String what = enchanted != null ? (enchanted.booksOnly() ? "books" : "books or gear") + " with " + enchanted.what()
                : rule.meaning().equals("item") ? text.trim().toLowerCase().replace('_', ' ')
                : text.trim() + " (" + rule.meaning() + ")";
        if (hits.isEmpty()) {
            String where = !(sender instanceof Player) || sender.hasPermission(Claims.ALL_CLAIMS) ? "."
                    : plugin.findOutsideOwnClaims() ? " that you can open." : " in your claims.";
            sender.sendMessage(Component.text("No " + what + " in containers within " + radius + " blocks" + where,
                    NamedTextColor.YELLOW));
            if (sender instanceof Player && !sender.hasPermission(Claims.ALL_CLAIMS) && !plugin.findOutsideOwnClaims()
                    && !plugin.claims().present()) {
                sender.sendMessage(Component.text("/cgc find only looks in your own claims, and this server has no"
                        + " GriefPrevention claims (an admin can set find-outside-own-claims: true).", NamedTextColor.GRAY));
            }
            return;
        }
        int total = hits.stream().mapToInt(Hit::count).sum();
        sender.sendMessage(Component.text((enchanted != null ? enchantedTotal(enchanted, hits, total) : total + " " + what) + " in " + hits.size()
                + (hits.size() == 1 ? " container" : " containers") + " within " + radius + " blocks"
                + (sender instanceof Player && plugin.findHighlightSeconds() > 0 && plugin.findHighlightCount() > 0
                        ? glowNote(hits.size()) : ":"),
                NamedTextColor.GOLD));
        for (int i = 0; i < Math.min(LIST_MAX, hits.size()); i++) {
            Hit hit = hits.get(i);
            Block b = hit.first();
            String line = "  " + hit.count() + (hit.inShulkers() > 0 ? " (" + hit.inShulkers() + " in shulker boxes)" : "")
                    + " in " + hit.what() + " at " + b.getX() + ", " + b.getY() + ", " + b.getZ()
                    + " (" + GolemFinder.away(Math.round(hit.distance()), around, b.getX(), b.getY(), b.getZ()) + ")"
                    + details(hit.found());
            sender.sendMessage(Component.text(line, NamedTextColor.WHITE)
                    .hoverEvent(HoverEvent.showText(Component.text(b.getX() + " " + b.getY() + " " + b.getZ()))));
        }
        if (hits.size() > LIST_MAX) {
            sender.sendMessage(Component.text("  ...and " + (hits.size() - LIST_MAX) + " more, farther away.", NamedTextColor.GRAY));
        }
    }

    /** " (glowing for 10s):" or " (the nearest 5 glowing for 10s):" */
    private String glowNote(int found) {
        int glowing = Math.min(found, plugin.findHighlightCount());
        return " (" + (glowing < found ? "the nearest " + glowing + " " : "") + "glowing for "
                + plugin.findHighlightSeconds() + "s):";
    }

    /** Make the nearest find-highlight-count containers glow for this player only, for find-highlight-seconds. */
    private void highlight(Player player, List<Hit> hits) {
        clear(player.getUniqueId());
        int seconds = plugin.findHighlightSeconds();
        if (seconds <= 0 || plugin.findHighlightCount() <= 0 || hits.isEmpty()) {
            return;
        }
        List<BlockDisplay> shown = new ArrayList<>();
        for (Hit hit : hits.subList(0, Math.min(plugin.findHighlightCount(), hits.size()))) { // nearest first
            for (Block block : hit.blocks()) {
                BlockDisplay display = block.getWorld().spawn(block.getLocation(), BlockDisplay.class, d -> {
                    d.setPersistent(false);
                    hideFromOthers.accept(d);
                    d.setBlock(block.getBlockData());
                    d.setGlowing(true);
                    d.setGlowColorOverride(Color.LIME);
                    d.setBrightness(new Display.Brightness(15, 15));
                    // A hair bigger than the block, so the outline isn't hidden inside it.
                    d.setTransformation(new Transformation(new Vector3f(-0.005f), new AxisAngle4f(),
                            new Vector3f(1.01f), new AxisAngle4f()));
                });
                player.showEntity(plugin, display);
                shown.add(display);
            }
        }
        UUID id = player.getUniqueId();
        highlights.put(id, shown);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (highlights.get(id) == shown) {
                clear(id);
            }
        }, seconds * 20L);
    }

    private void clear(UUID player) {
        List<BlockDisplay> old = highlights.remove(player);
        if (old != null) {
            old.forEach(BlockDisplay::remove);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        clear(event.getPlayer().getUniqueId());
        lastSearch.remove(event.getPlayer().getUniqueId());
    }

    /** Remove every highlight (plugin disabled). */
    void removeAll() {
        for (UUID id : new ArrayList<>(highlights.keySet())) {
            clear(id);
        }
    }

    /**
     * May this player see this container through /cgc find: not locked (or locked and they have
     * its key, as Claims.hasKey tells), and in a claim they own, or (with find-outside-own-claims)
     * unclaimed or in a claim where they have container trust.
     */
    private boolean visible(Player player, BlockState state) {
        Claims claims = plugin.claims();
        if (HomeFinder.isLocked(state) && !claims.hasKey(player, state)) {
            return false;
        }
        if (claims.ownsClaimAt(player, state.getLocation())) {
            return true;
        }
        return plugin.findOutsideOwnClaims() && claims.mayOpen(player, state);
    }
}
