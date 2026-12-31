package com.tpwalke2.bluemapsignmarkers;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import com.tpwalke2.bluemapsignmarkers.common.SafeCall;
import com.tpwalke2.bluemapsignmarkers.config.ConfigProvider;
import com.tpwalke2.bluemapsignmarkers.core.bluemap.BlueMapAPIConnector;
import com.tpwalke2.bluemapsignmarkers.core.signs.*;
import com.tpwalke2.bluemapsignmarkers.core.signs.persistence.SignProvider;
import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import de.bluecolored.bluemap.api.BlueMapAPI;
import org.bukkit.command.CommandSender;
import org.bukkit.command.Command;
import java.util.function.Predicate;
import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;
import java.util.*;

public final class BlueMapSignMarkersPlugin extends JavaPlugin implements Listener {
    private SignDisplay display;
    private com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2 applied;
    private final Deque<Chunk> rescan = new ArrayDeque<>();
    private Path storage;
    private org.bukkit.NamespacedKey identityKey;
    private final Set<SignEntryKey> placed = new HashSet<>();
    private final Object saveLock = new Object();
    private boolean stopping;
    private final Map<org.bukkit.event.Event, SignEntryKey> accepted = new IdentityHashMap<>();
    private final Map<SignEntryKey, String> pending = new LinkedHashMap<>();
    private Iterator<SignEntry> sweep = Collections.emptyIterator();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ItemIcons.settings(readSettings());
        var folder = getDataFolder().toPath();
        ConfigProvider.setDataFolder(folder);
        com.tpwalke2.bluemapsignmarkers.config.ConfigManager.start();
        identityKey = new org.bukkit.NamespacedKey(this, "marker_identity");
        stopping = false;
        var plugins = getServer().getPluginManager();
        var blueMap = Objects.requireNonNull(plugins.getPlugin("BlueMap"));
        BlueMapAPIConnector.setMapsConfigDir(blueMap.getDataFolder().toPath().resolve("maps"));
        getServer().getWorlds().forEach(this::register);
        try {
            ItemIcons.configure(folder, blueMap.getDataFolder().toPath(), getServer().getMinecraftVersion());
        } catch (Exception ex) {
            getLogger().warning("Could not apply icon settings: " + ex);
        }
        SignManager.start();
        storage = folder.resolve("signs");
        SignProvider.loadSigns(storage, folder.resolve("signs.json").toString());
        plugins.registerEvents(this, this);
        applySettings();
        for (var world : getServer().getWorlds()) {
            for (var chunk : world.getLoadedChunks()) SafeCall.run("scan loaded chunk", () -> scan(chunk));
        }
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1);
        var waypoints = new com.tpwalke2.bluemapsignmarkers.journey.JourneyMapTask(this);
        getServer().getScheduler().runTaskTimer(this, () -> {
            if (rescan.isEmpty()) waypoints.run();
        }, 60, 40);
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            synchronized (saveLock) {
                if (!stopping) SignProvider.checkpoint(storage);
            }
        }, 1200, 1200);
    }

    @Override
    public void onDisable() {
        synchronized (saveLock) { stopping = true; }
        if (display != null) display.close();
        display = null;
        rescan.clear();
        ItemIcons.stop();
        if (storage == null) return;
        try {
            flush();
            SignProvider.saveSigns(storage);
        } finally {
            SignManager.stop();
        }
    }

    private org.bukkit.configuration.file.YamlConfiguration readSettings() {
        var candidate = new org.bukkit.configuration.file.YamlConfiguration();
        try {
            candidate.load(new java.io.File(getDataFolder(), "config.yml"));
        } catch (java.io.IOException | org.bukkit.configuration.InvalidConfigurationException ex) {
            throw new IllegalStateException("Cannot read config.yml", ex);
        }
        return candidate;
    }

    private void reloadSettings(CommandSender sender) {
        try {
            var candidate = readSettings();
            ItemIcons.validateReload(candidate, getDataFolder().toPath());
            if (!ConfigManager.tryReload()) {
                sender.sendMessage("Cannot read BMSM-Core.json. Kept the previous settings.");
                return;
            }
            reloadConfig();
            ItemIcons.settings(candidate);
            SignManager.reloadGroups();
            refreshLoadedChunks();
            BlueMapAPI.getInstance().ifPresent(ItemIcons::publish);
            sender.sendMessage("Sign settings reloaded. Rechecking loaded chunks.");
            if (ItemIcons.publicationFailed()) sender.sendMessage("Web update failed. Check the server log.");
            else if (ItemIcons.publishing()) sender.sendMessage("Updating the icon page."
                    + (permitted("status", sender::hasPermission) ? " Check /bmsignmarkers status." : ""));
        } catch (Exception ex) {
            sender.sendMessage("Could not reload sign markers. " + ex.getMessage());
        }
    }

    private void status(CommandSender sender) {
        var journey = !getConfig().getBoolean("journey-map.enabled", false) ? "disabled"
                : getServer().getPluginManager().isPluginEnabled("journeymap") ? "enabled" : "unavailable";
        var icons = !ConfigManager.get().itemIcons() ? "disabled" : ItemIcons.publishing() ? "preparing"
                : ItemIcons.publicationFailed() ? "update failed"
                : ItemIcons.ready() ? "ready" : "unavailable";
        sender.sendMessage("BlueMap " + (BlueMapAPI.getInstance().isPresent() ? "connected" : "waiting")
                + " | JourneyMap " + journey);
        sender.sendMessage("Tracked signs " + SignManager.getAll().size() + ". Icons " + icons
                + ". Chunks awaiting recheck " + rescan.size() + ".");
        if (ItemIcons.publicationFailed())
            sender.sendMessage("Last web update failed. Check the server log."
                    + (permitted("reload", sender::hasPermission) ? " Run /bmsignmarkers reload." : ""));
        if (ConfigManager.get().itemIcons()) sender.sendMessage(ItemIcons.webSettings().page("icons.html"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("reload")
                && permitted("reload", sender::hasPermission)
                && "web".startsWith(args[1].toLowerCase(Locale.ROOT))) return List.of("web");
        if (args.length != 1) return List.of();
        return suggestions(args[0], ConfigManager.get().itemIcons(), permissions(sender));
    }

    private static Predicate<String> permissions(CommandSender sender) {
        return node -> (sender instanceof org.bukkit.entity.Player || !node.equals("bluemapsignmarkers.list"))
                && sender.hasPermission(node);
    }

    private final MarkerChat markerChat = new MarkerChat();
    private static final List<String> ACTIONS = List.of("help", "search", "list", "icons", "status", "reload");

    private static boolean permitted(String action, Predicate<String> allowed) {
        return switch (action) {
            case "help" -> true;
            case "search", "list" -> allowed.test("bluemapsignmarkers." + action);
            case "icons" -> allowed.test("bluemapsignmarkers.icons");
            case "status" -> allowed.test("bluemapsignmarkers.status");
            case "reload", "reload web" -> allowed.test("bluemapsignmarkers.reload");
            default -> false;
        };
    }

    static List<String> suggestions(String prefix, boolean icons, Predicate<String> allowed) {
        return ACTIONS.stream()
                .filter(action -> icons || !action.equals("icons"))
                .filter(action -> action.startsWith(prefix.toLowerCase(Locale.ROOT)))
                .filter(action -> permitted(action, allowed))
                .toList();
    }

    static Map<String, String> help(boolean icons, Predicate<String> allowed) {
        var lines = new LinkedHashMap<String, String>();
        for (String option : suggestions("", icons, allowed)) {
            switch (option) {
                case "search" -> lines.put("search <term>", "Find published markers");
                case "list" -> lines.put("list [category]", "Your signs and limits");
                case "icons" -> lines.put("icons", "Open the sign icon directory");
                case "status" -> lines.put("status", "Check BlueMap, JourneyMap and sign icons");
                case "reload" -> {
                    lines.put("reload", "Reload sign settings");
                    lines.put("reload web", "Update the map and icon pages from a staged JAR");
                }
            }
        }
        return lines;
    }

    static String action(String... args) {
        if (args.length == 0) return "icons";
        if (args.length == 2 && args[0].equalsIgnoreCase("reload") && args[1].equalsIgnoreCase("web")) return "reload web";
        if (args[0].equalsIgnoreCase("search") || args[0].equalsIgnoreCase("list"))
            return args[0].toLowerCase(Locale.ROOT);
        if (args.length != 1) return "";
        String action = args[0].toLowerCase(Locale.ROOT);
        return ACTIONS.contains(action) ? action : "";
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {
        String action = action(args);
        if (action.isEmpty() || action.equals("help")) {
            var lines = help(ConfigManager.get().itemIcons(), permissions(sender));
            sender.sendMessage(text("/bmsignmarkers", GOLD));
            if (lines.isEmpty()) sender.sendMessage("No other sign commands are available to you.");
            lines.forEach((name, description) ->
                    sender.sendMessage(text(name + "  ", AQUA).append(text(description, WHITE))));
            return true;
        }
        if (!permitted(action, sender::hasPermission)) {
            sender.sendMessage("You don't have permission to run this command.");
            return true;
        }
        if (action.equals("list") || action.equals("search")) {
            markerChat.show(sender, action, args);
            return true;
        }
        if (!action.equals("icons")) {
            if (action.equals("status")) status(sender);
            else if (action.equals("reload web")) {
                try {
                    var api = BlueMapAPI.getInstance().orElseThrow(() -> new IllegalStateException("BlueMap is not ready."));
                    ItemIcons.updateWeb(api, getDataFolder().toPath().resolveSibling(getFile().getName()), getServer().getUpdateFolderFile().toPath());
                    sender.sendMessage("Web assets published. Refresh the browser. Leave the staged JAR for the next restart.");
                } catch (Exception ex) { sender.sendMessage("Web update failed. " + ex.getMessage()); }
            } else reloadSettings(sender);
            return true;
        }
        var page = ItemIcons.webSettings();
        var url = page.url();
        if (!ConfigManager.get().itemIcons()) {
            sender.sendMessage("Item icons are disabled.");
        } else if (!url.isEmpty()) {
            sender.sendMessage(net.kyori.adventure.text.Component.text(page.title() + " - " + url)
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(url)));
        } else {
            sender.sendMessage("Open " + page.page("icons.html") + " on the server's BlueMap site.");
        }
        return true;
    }

    private void register(World world) {
        BlueMapAPIConnector.registerWorld(world.getKey().toString(), world.getName());
    }

    @EventHandler
    public void load(WorldInitEvent event) {
        register(event.getWorld());
    }

    @EventHandler
    public void load(ChunkLoadEvent event) {
        SafeCall.run("scan chunk", () -> scan(event.getChunk()));
    }

    private void scan(Chunk chunk) {
        var world = chunk.getWorld();
        var missing = new HashSet<>(SignManager.getKeysInChunk(
                world.getKey().toString(), chunk.getX(), chunk.getZ()));
        for (var state : chunk.getTileEntities(BlueMapSignMarkersPlugin::isSign, true)) {
            if (state instanceof Sign sign) {
                var entry = SignHelper.createSignEntry(sign, PlayerIds.UNKNOWN);
                missing.remove(entry.key());
                reconcile(sign, entry, false);
            }
        }
        missing.forEach(SignManager::remove);
    }

    private void reconcile(Sign sign, SignEntry raw, boolean replacement) {
        if (display != null) display.index(sign, raw);
        var previous = SignManager.find(raw.key());
        var pdc = sign.getPersistentDataContainer();
        var type = org.bukkit.persistence.PersistentDataType.STRING;
        var saved = pdc.get(identityKey, type);
        if (saved == null && previous == null && SignManager.preview(raw.frontRawLines()).prefix() == null
                && SignManager.preview(raw.backRawLines()).prefix() == null) return;
        var identified = SignIdentity.resolve(raw, previous, saved, replacement);
        SignManager.addOrUpdate(identified);
        var current = SignManager.find(raw.key());
        if (current == null) {
            if (saved == null || (!replacement && SignIdentity.hasDynamicTag(raw))) return;
            pdc.remove(identityKey);
        } else {
            var encoded = SignIdentity.encode(current);
            if (encoded.equals(saved)) return;
            pdc.set(identityKey, type, encoded);
        }
        if (!sign.update(false, false)) getLogger().warning("Could not save sign identity at " + raw.key());
    }

    private static boolean isSign(Block block) {
        return block.getType().name().endsWith("_SIGN");
    }

    // Events fire before the world changes. Coalesce updates, keeping the last known editor.
    private void schedule(Block block, String editor) {
        if (!isSign(block)) return;
        var key = new SignEntryKey(block.getX(), block.getY(), block.getZ(), block.getWorld().getKey().toString());
        pending.merge(key, editor, (old, next) -> PlayerIds.UNKNOWN.equals(next) ? old : next);
    }

    private String check(Sign sign, org.bukkit.entity.Player player, SignEntry raw, boolean replacement) {
        var key = raw.key();
        var actor = player.getUniqueId().toString();
        var token = sign.getPersistentDataContainer().get(identityKey, org.bukkit.persistence.PersistentDataType.STRING);
        var proposed = SignIdentity.resolve(raw, SignManager.find(key), token, replacement || placed.contains(key));
        // Reconcile even cancelled edits. Another listener can cancel after our reservation.
        schedule(sign.getBlock(), PlayerIds.UNKNOWN);
        return SignManager.authorize(proposed, actor, node -> player.hasPermission("bluemapsignmarkers." + node));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protect(SignChangeEvent event) {
        if (!(event.getBlock().getState() instanceof Sign sign)) return;
        var player = event.getPlayer();
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        var raw = SignHelper.proposal(sign, player.getUniqueId().toString(), event.getSide(),
                event.lines().stream().map(plain::serialize).toArray(String[]::new));
        String denied = check(sign, player, raw, false);
        if (denied != null) {
            event.setCancelled(true);
            player.sendMessage(denied);
        } else accepted.put(event, raw.key());
    }

    // A sign placed with text already attached need not open the editor.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void prefilled(BlockPlaceEvent event) {
        var block = event.getBlockPlaced();
        if (!isSign(block) || !(block.getState() instanceof Sign sign)) return;
        var player = event.getPlayer();
        var raw = SignHelper.createSignEntry(sign, player.getUniqueId().toString());
        if (SignManager.preview(raw.frontRawLines()).prefix() == null
                && SignManager.preview(raw.backRawLines()).prefix() == null) return;
        String denied = check(sign, player, raw, true);
        if (denied != null) {
            event.setCancelled(true);
            player.sendMessage(denied);
        } else accepted.put(event, raw.key());
    }

    // A later protection listener can veto an otherwise valid edit. Don't let the temporary
    // reservation grant permission to join a category that was never created.
    private void finish(org.bukkit.event.Event event, boolean cancelled) {
        var key = accepted.remove(event);
        if (cancelled && key != null) SignManager.releaseReservation(key);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void edit(SignChangeEvent event) {
        finish(event, event.isCancelled());
        if (event.isCancelled()) return;
        schedule(event.getBlock(), event.getPlayer().getUniqueId().toString());
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        var parsed = SignManager.preview(event.lines().stream().map(plain::serialize).toArray(String[]::new));
        if (parsed.icon() != null && ConfigManager.get().itemIcons() && ItemIcons.ready() && !ItemIcons.contains(parsed.icon())) {
            event.getPlayer().sendMessage("Unknown icon :" + parsed.icon() + ":. Using the default pin."
                    + (permitted("icons", event.getPlayer()::hasPermission) ? " Try /bmsignmarkers icons." : ""));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void interact(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null)
            schedule(event.getClickedBlock(), PlayerIds.UNKNOWN);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void place(BlockPlaceEvent event) {
        finish(event, event.isCancelled() || !event.canBuild());
        if (event.isCancelled() || !event.canBuild()) return;
        var block = event.getBlockPlaced();
        if (!isSign(block)) return;
        placed.add(new SignEntryKey(block.getX(), block.getY(), block.getZ(), block.getWorld().getKey().toString()));
        schedule(block, event.getPlayer().getUniqueId().toString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broken(BlockBreakEvent event) {
        schedule(event.getBlock(), PlayerIds.UNKNOWN);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void destroyed(BlockDestroyEvent event) {
        schedule(event.getBlock(), PlayerIds.UNKNOWN);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void unload(ChunkUnloadEvent event) {
        var chunk = event.getChunk();
        var dimension = chunk.getWorld().getKey().toString();
        var keys = pending.keySet().stream().filter(key -> key.parentMap().equals(dimension)
                && (key.x() >> 4) == chunk.getX() && (key.z() >> 4) == chunk.getZ()).toList();
        for (var key : keys) refresh(key, pending.remove(key));
        if (display != null) display.unload(chunk);
    }

    private void flush() {
        if (pending.isEmpty()) return;
        var batch = new LinkedHashMap<>(pending);
        pending.clear();
        batch.forEach(this::refresh);
    }

    private void applySettings() {
        applied = SignManager.activeConfig();
        if (display != null) display.close();
        display = applied.hideMarkerMetadata() ? new SignDisplay(this, applied) : null;
        if (display != null) getServer().getPluginManager().registerEvents(display, this);
    }

    private void refreshLoadedChunks() {
        applySettings();
        rescan.clear();
        for (var world : getServer().getWorlds()) Collections.addAll(rescan, world.getLoadedChunks());
    }

    private void tick() {
        // BlueMap can reload off-thread. Only touch Bukkit listeners and chunks here.
        if (applied != SignManager.activeConfig()) {
            try {
                var candidate = readSettings();
                ItemIcons.validateReload(candidate, getDataFolder().toPath());
                reloadConfig();
                var previous = ItemIcons.webSettings();
                ItemIcons.settings(candidate);
                if (!previous.equals(ItemIcons.webSettings()))
                    BlueMapAPI.getInstance().ifPresent(ItemIcons::publish);
            } catch (RuntimeException ex) {
                getLogger().warning("Keeping previous YAML settings. " + ex.getMessage());
            }
            refreshLoadedChunks();
            getLogger().info("Applied sign settings. Rechecking " + rescan.size() + " loaded chunks.");
        }
        accepted.clear();
        flush();
        for (int i = 0; i < 8 && !rescan.isEmpty(); i++) {
            var chunk = rescan.removeFirst();
            if (chunk.isLoaded()) SafeCall.run("rescan chunk", () -> scan(chunk));
        }
        if (display != null) display.tick();
        // Catch indirect removals, explosions and edits made outside normal player events.
        if (!sweep.hasNext()) {
            if (getServer().getCurrentTick() % 100 != 0) return;
            sweep = SignManager.getAll().iterator();
        }
        for (int i = 0; i < 32 && sweep.hasNext(); i++)
            refresh(sweep.next().key(), PlayerIds.UNKNOWN);
    }

    private void refresh(SignEntryKey key, String editor) {
        SafeCall.run("refresh sign", () -> {
            SignManager.releaseReservation(key);
            boolean replacement = placed.remove(key);
            var world = getServer().getWorld(org.bukkit.NamespacedKey.fromString(key.parentMap()));
            if (world == null || !world.isChunkLoaded(key.x() >> 4, key.z() >> 4)) return;
            if (world.getBlockAt(key.x(), key.y(), key.z()).getState() instanceof Sign sign) {
                reconcile(sign, SignHelper.createSignEntry(sign, editor), replacement);
            } else {
                if (display != null) display.forget(world, key);
                if (SignManager.find(key) != null) SignManager.remove(key);
            }
        });
    }
}
