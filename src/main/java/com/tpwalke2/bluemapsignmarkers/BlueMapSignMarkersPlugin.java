package com.tpwalke2.bluemapsignmarkers;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import com.tpwalke2.bluemapsignmarkers.common.SafeCall;
import com.tpwalke2.bluemapsignmarkers.config.ConfigProvider;
import com.tpwalke2.bluemapsignmarkers.core.bluemap.BlueMapAPIConnector;
import com.tpwalke2.bluemapsignmarkers.core.signs.*;
import com.tpwalke2.bluemapsignmarkers.core.signs.persistence.SignProvider;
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
    private Path storage;
    private final Map<SignEntryKey, String> pending = new LinkedHashMap<>();
    private Iterator<SignEntry> sweep = Collections.emptyIterator();

    @Override
    public void onEnable() {
        var folder = getDataFolder().toPath();
        ConfigProvider.setDataFolder(folder);
        var plugins = getServer().getPluginManager();
        var blueMap = Objects.requireNonNull(plugins.getPlugin("BlueMap"));
        BlueMapAPIConnector.setMapsConfigDir(blueMap.getDataFolder().toPath().resolve("maps"));
        getServer().getWorlds().forEach(this::register);
        try {
            ItemIcons.setSiteName(getConfig().getString("reference-site-name"));
            ItemIcons.configure(folder, blueMap.getDataFolder().toPath(), getServer().getMinecraftVersion());
        } catch (Exception ex) {
            getLogger().warning("Item icons unavailable, using default pins: " + ex);
        }
        SignManager.start();
        storage = folder.resolve("signs");
        SignProvider.loadSigns(storage, folder.resolve("signs.json").toString());
        plugins.registerEvents(this, this);
        for (var world : getServer().getWorlds()) {
            for (var chunk : world.getLoadedChunks()) SafeCall.run("scan loaded chunk", () -> scan(chunk));
        }
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1);
    }

    @Override
    public void onDisable() {
        ItemIcons.stop();
        if (storage == null) return;
        try {
            flush();
            SignProvider.saveSigns(storage);
        } finally {
            SignManager.stop();
        }
    }

    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command,
                             String label, String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("icons")) return false;
        var url = getConfig().getString("icon-reference-url", "");
        if (!com.tpwalke2.bluemapsignmarkers.config.ConfigManager.get().itemIcons()) {
            sender.sendMessage("Item icons are disabled.");
        } else if (url.matches("https?://[^ ]+")) {
            sender.sendMessage(net.kyori.adventure.text.Component.text("Browse sign icons: " + url)
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(url)));
        } else {
            sender.sendMessage("Open /signmarkers/icons.html on this server's BlueMap site.");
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
        for (var state : chunk.getTileEntities(BlueMapSignMarkersPlugin::isSign, false)) {
            if (state instanceof Sign sign) {
                var entry = SignHelper.createSignEntry(sign, PlayerIds.UNKNOWN);
                missing.remove(entry.key());
                SignManager.addOrUpdate(entry);
            }
        }
        missing.forEach(SignManager::remove);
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

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectDynamic(SignChangeEvent event) {
        var block = event.getBlock();
        var key = new SignEntryKey(block.getX(), block.getY(), block.getZ(), block.getWorld().getKey().toString());
        var entry = SignManager.find(key);
        if (entry == null || PlayerIds.UNKNOWN.equals(entry.playerId())) return;
        String prefix = SignEntryHelper.getPrefix(entry);
        if (prefix != null && prefix.startsWith("@bmsm/") && !event.getPlayer().getUniqueId().toString().equals(entry.playerId())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("Only the creator can edit this map sign.");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void edit(SignChangeEvent event) {
        schedule(event.getBlock(), event.getPlayer().getUniqueId().toString());
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        var parsed = SignManager.preview(event.lines().stream().map(plain::serialize).toArray(String[]::new));
        if (parsed.icon() != null && ItemIcons.ready() && !ItemIcons.contains(parsed.icon())) {
            event.getPlayer().sendMessage("Unknown icon :" + parsed.icon() + ":. Using the default pin. Try /signmarkers icons.");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void interact(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null)
            schedule(event.getClickedBlock(), PlayerIds.UNKNOWN);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void place(BlockPlaceEvent event) {
        schedule(event.getBlockPlaced(), event.getPlayer().getUniqueId().toString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broken(BlockBreakEvent event) {
        schedule(event.getBlock(), PlayerIds.UNKNOWN);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void destroyed(BlockDestroyEvent event) {
        schedule(event.getBlock(), PlayerIds.UNKNOWN);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void unload(ChunkUnloadEvent event) {
        if (pending.isEmpty()) return;
        var chunk = event.getChunk();
        var dimension = chunk.getWorld().getKey().toString();
        var keys = pending.keySet().stream().filter(key -> key.parentMap().equals(dimension)
                && (key.x() >> 4) == chunk.getX() && (key.z() >> 4) == chunk.getZ()).toList();
        for (var key : keys) refresh(key, pending.remove(key));
    }

    private void flush() {
        if (pending.isEmpty()) return;
        var batch = new LinkedHashMap<>(pending);
        pending.clear();
        batch.forEach(this::refresh);
    }

    private void tick() {
        flush();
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
            var world = getServer().getWorld(org.bukkit.NamespacedKey.fromString(key.parentMap()));
            if (world == null || !world.isChunkLoaded(key.x() >> 4, key.z() >> 4)) return;
            if (world.getBlockAt(key.x(), key.y(), key.z()).getState(false) instanceof Sign sign) {
                SignManager.addOrUpdate(SignHelper.createSignEntry(sign, editor));
            } else if (SignManager.find(key) != null) {
                SignManager.remove(key);
            }
        });
    }
}
