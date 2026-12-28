package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.player.PlayerOpenSignEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.Plugin;

import java.util.*;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Sends detached sign snapshots only. Never call update() on a display snapshot. */
public final class SignDisplay implements Listener {
    private final Plugin plugin;
    private final BMSMConfigV2 config;
    private record Region(UUID world, int x, int z) {}
    private final Map<Region, Set<SignEntryKey>> index = new HashMap<>();
    private boolean ready;
    private boolean closed;

    public void close() {
        closed = true;
        HandlerList.unregisterAll(this);
        index.forEach((region, keys) -> {
            var world = Bukkit.getWorld(region.world());
            if (world == null || !world.isChunkLoaded(region.x(), region.z())) return;
            for (var key : keys) {
                if (!(world.getBlockAt(key.x(), key.y(), key.z()).getState() instanceof Sign sign)) continue;
                for (var viewer : sign.getChunk().getPlayersSeeingChunk())
                    if (!viewer.equals(sign.getAllowedEditor())) viewer.sendBlockUpdate(sign.getLocation(), sign);
            }
        });
        index.clear();
    }

    public SignDisplay(Plugin plugin, BMSMConfigV2 config) {
        this.plugin = plugin;
        this.config = config;
        ready = ItemIcons.ready();
    }

    private static Region region(Chunk chunk) {
        return new Region(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    private boolean matches(String[] lines) {
        return external(lines) || SignManager.preview(lines).prefix() != null;
    }

    private boolean external(String[] lines) {
        return config.displayOnlyTags().stream().anyMatch(SignLinesParser.trimLine(lines[0])::equalsIgnoreCase);
    }

    public void index(Sign sign, SignEntry raw) {
        var key = raw.key();
        if (matches(raw.frontRawLines()) || matches(raw.backRawLines())) {
            var region = new Region(sign.getWorld().getUID(), key.x() >> 4, key.z() >> 4);
            if (index.computeIfAbsent(region, ignored -> new HashSet<>()).add(key)
                    && !sign.getChunk().getPlayersSeeingChunk().isEmpty())
                later(sign.getLocation());
        } else forget(sign.getWorld(), key);
    }

    public void forget(World world, SignEntryKey key) {
        var region = new Region(world.getUID(), key.x() >> 4, key.z() >> 4);
        var keys = index.get(region);
        if (keys != null && keys.remove(key) && keys.isEmpty()) index.remove(region);
    }

    public void unload(Chunk chunk) { index.remove(region(chunk)); }

    // The icon catalog can finish publishing after the first player arrives.
    public void tick() {
        if (ready == ItemIcons.ready()) return;
        ready = ItemIcons.ready();
        index.forEach((region, keys) -> {
            var world = Bukkit.getWorld(region.world());
            if (world != null && world.isChunkLoaded(region.x(), region.z()))
                for (var key : keys) show(new Location(world, key.x(), key.y(), key.z()), null);
        });
    }

    @EventHandler
    public void sent(PlayerChunkLoadEvent event) {
        var region = region(event.getChunk());
        if (!index.containsKey(region)) return;
        var player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            var world = player.getWorld();
            if (!player.isOnline() || !world.getUID().equals(region.world())
                    || !player.isChunkSent(Chunk.getChunkKey(region.x(), region.z()))) return;
            for (var key : index.getOrDefault(region, Set.of()))
                show(new Location(world, key.x(), key.y(), key.z()), player);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void opening(PlayerOpenSignEvent event) {
        if (!(event.getSign().getBlock().getState() instanceof Sign sign)) return;
        if (!matches(SignHelper.lines(sign.getSide(event.getSide())))) return;
        // Paper sends the editor open packet after this event. Restore the real lines first.
        event.getPlayer().sendBlockUpdate(sign.getLocation(), sign);
        later(sign.getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void edited(SignChangeEvent event) {
        // Also repair the editor's view after a denied edit.
        later(event.getBlock().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void interacted(PlayerInteractEvent event) {
        var block = event.getClickedBlock();
        if (event.getAction().isRightClick() && block != null && block.getType().name().endsWith("_SIGN"))
            later(block.getLocation());
    }

    // Wait for vanilla's block update and any next-tick identity writes to finish.
    private void later(Location location) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> show(location, null), 2L);
    }

    private void show(Location location, Player target) {
        if (closed || !location.isWorldLoaded() || !location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4))
            return;
        if (!(location.getBlock().getState() instanceof Sign snapshot)) return;
        if (!render(snapshot, SignManager::preview, this::external, config.centerVisibleText(), ItemIcons::contains)) return;
        var editor = snapshot.getAllowedEditor();
        for (var player : target == null ? location.getChunk().getPlayersSeeingChunk() : List.of(target))
            if (!player.equals(editor)) player.sendBlockUpdate(location, snapshot);
    }

    static boolean render(Sign snapshot, java.util.function.Function<String[], SignLinesParseResult> parse,
                          Predicate<String[]> external, boolean center, Predicate<String> known) {
        boolean changed = false;
        for (var side : Side.values()) {
            var face = snapshot.getSide(side);
            var raw = SignHelper.lines(face);
            var parsed = parse.apply(raw);
            var view = layout(face.lines(), parsed, external.test(raw), center, known);
            if (view == null) continue;
            for (int i = 0; i < 4; i++) face.line(i, view.get(i));
            changed = true;
        }
        return changed;
    }

    static List<Component> layout(List<Component> original, SignLinesParseResult parsed, boolean external,
                                  boolean center, Predicate<String> known) {
        if (!external && parsed.prefix() == null) return null;
        var plain = PlainTextComponentSerializer.plainText();
        var lines = new ArrayList<>(original);
        int first = 0;
        while (first < 4 && SignLinesParser.trimLine(plain.serialize(lines.get(first))).isEmpty()) first++;
        if (first == 4) return null;
        var tag = SignLinesParser.trimLine(plain.serialize(lines.get(first)));
        if (tag.length() > 100) return null;
        var prefix = parsed.prefix();
        if (external || prefix.startsWith("@bmsm/") || tag.equals(prefix)) {
            lines.set(first, Component.empty());
        } else if (tag.startsWith(prefix)) {
            lines.set(first, lines.get(first).replaceText(b -> b.match(Pattern.compile("^\\s*" +
                    Pattern.quote(prefix) + "\\s*")).once().replacement("")));
        } else {
            // The parser already matched this entire line against a configured regex.
            lines.set(first, Component.empty());
        }
        if (!external && parsed.icon() != null) {
            for (int i = first + 1; i < 4; i++) {
                lines.set(i, lines.get(i).replaceText(b -> b.match(SignLinesParser.ICON)
                        .replacement((match, builder) -> known.test(match.group(1).toLowerCase(Locale.ROOT))
                                ? Component.empty() : builder.build())));
            }
        }
        if (!center) return lines;
        int start = 0, end = 4;
        while (start < end && plain.serialize(lines.get(start)).isBlank()) start++;
        while (end > start && plain.serialize(lines.get(end - 1)).isBlank()) end--;
        var result = new ArrayList<Component>(Collections.nCopies(4, Component.empty()));
        for (int i = start; i < end; i++) result.set((4 - (end - start)) / 2 + i - start, lines.get(i));
        return result;
    }
}
