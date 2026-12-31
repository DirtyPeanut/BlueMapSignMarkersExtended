package com.tpwalke2.bluemapsignmarkers.journey;

import com.tpwalke2.bluemapsignmarkers.core.signs.ItemIcons;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager;
import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.POIMarker;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Read published pins on the server thread. Never send unfiltered raw sign data. */
public final class JourneyMapTask implements Runnable {
    private final Plugin owner;
    private final WaypointSync sync = new WaypointSync();
    private Plugin provider;
    private JourneyMapAdapter store;
    private final WaypointVisibility visibility;
    private boolean warned, initialized, active;
    private long revision;
    private Object settings;
    private int audit;
    private java.util.Set<String> selected;

    // Missing means all categories. An explicitly empty list shares none.
    public static java.util.Set<String> categories(org.bukkit.configuration.ConfigurationSection config) {
        String path = "journey-map.categories";
        if (!config.contains(path, true)) return null;
        var values = config.getList(path);
        if (values == null) throw new IllegalArgumentException(path + " must be a list of BlueMap category names");
        var names = new java.util.HashSet<String>();
        for (var value : values) {
            if (!(value instanceof String name) || name.isBlank())
                throw new IllegalArgumentException(path + " must contain nonempty category names");
            names.add(name.strip().toLowerCase(java.util.Locale.ROOT));
        }
        return java.util.Set.copyOf(names);
    }

    static boolean included(java.util.Set<String> selection, String name) {
        return selection == null || selection.contains(name.strip().toLowerCase(java.util.Locale.ROOT));
    }

    public JourneyMapTask(Plugin owner) {
        this.owner = owner;
        visibility = new WaypointVisibility(owner);
        owner.getServer().getPluginManager().registerEvents(visibility, owner);
    }

    @Override
    public void run() {
        boolean enabled = owner.getConfig().getBoolean("journey-map.enabled", false);
        try {
            var plugin = owner.getServer().getPluginManager().getPlugin("journeymap");
            if (plugin == null || !plugin.isEnabled()) {
                store = null;
                initialized = false;
                if (enabled) warn("JourneyMap for Paper is missing or disabled.");
                return;
            }
            if (provider != plugin || store == null) {
                store = new JourneyMapAdapter(plugin);
                provider = plugin;
                initialized = false;
            }
            long now = SignManager.revision();
            var config = SignManager.activeConfig();
            var selection = categories(owner.getConfig());
            if (initialized && enabled == active && settings == config && Objects.equals(selection,selected)
                    && (!enabled || (revision == now && --audit > 0))) return;
            var api = BlueMapAPI.getInstance();
            // Never reconcile a half-applied BlueMap batch as deleted waypoints.
            if (enabled && (api.isEmpty() || ItemIcons.publishing() || !SignManager.publicationsSettled())) return;
            var desired = enabled ? published(api.orElseThrow(), selection) : List.<WaypointStore.Point>of();
            if (enabled && (ItemIcons.publishing() || !SignManager.publicationsSettled() || config != SignManager.activeConfig()
                    || now != SignManager.revision() || api.get() != BlueMapAPI.getInstance().orElse(null))) return;
            boolean changed = sync.apply(store, desired, () -> visibility.online(store));
            if (changed || !initialized || active != enabled)
                owner.getLogger().info("JourneyMap sign waypoints: " + (enabled ? desired.size() + " synced" : "disabled"));
            active = enabled;
            initialized = true;
            warned = false;
            revision = now;
            selected = selection;
            settings = config;
            audit = 10;
        } catch (Exception | LinkageError ex) {
            initialized = false;
            warn("Cannot sync JourneyMap sign waypoints: " + (ex.getCause() == null ? ex : ex.getCause()));
        }
    }

    private void warn(String message) {
        if (!warned) owner.getLogger().warning(message);
        warned = true;
    }

    private List<WaypointStore.Point> published(BlueMapAPI api, java.util.Set<String> selection) {
        var result = new ArrayList<WaypointStore.Point>();
        for (var pin : SignManager.pins()) {
            if (!included(selection, pin.group())) continue;
            var key = pin.key();
            var dimension = NamespacedKey.fromString(key.parentMap());
            if (dimension == null) continue;
            var world = owner.getServer().getWorld(dimension);
            if (world == null) continue;
            var mapped = api.getWorld(world.getName());
            if (mapped.isEmpty()) continue;
            String id = "x" + key.x() + "_y" + key.y() + "_z" + key.z();
            for (var map : mapped.get().getMaps()) {
                var layer = map.getMarkerSets().get(pin.layer());
                if (layer == null || !(layer.getMarkers().get(id) instanceof POIMarker poi)
                        || !poi.getStyleClasses().contains("bmsm-pin")
                        || !matchesLabel(poi, pin.label())) continue;
                result.add(waypoint(pin, id, ItemIcons.itemTexture(poi.getIconAddress())));
                break;
            }
        }
        return result;
    }

    static boolean matchesLabel(POIMarker marker, String raw) {
        // Marker.setLabel escapes only these three characters. Keep the waypoint name raw.
        return marker.getLabel().equals(raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"));
    }

    static WaypointStore.Point waypoint(SignManager.Pin pin, String id, String icon) {
        var key = pin.key();
        var label = singleLine(pin.label());
        var detail = singleLine(pin.detail());
        // BlueMap's detail normally includes the label and all remaining sign lines.
        // JourneyMap draws its name and description as two separate single-line fields.
        if (label.isEmpty()) label = singleLine(pin.group());
        if (detail.equals(label) || detail.startsWith(label + " ")) {
            label = detail;
            detail = "";
        }
        var category = singleLine(pin.group());
        if (category.equals("Points of Interest")) category = "POI";
        return new WaypointStore.Point(key.parentMap() + ":" + id, label, detail,
                key.parentMap(), key.x(), key.y(), key.z(), icon, "G-" + category, pin.layer());
    }

    private static String singleLine(String text) {
        return Objects.toString(text, "").replaceAll("(?U)\\s+", " ").strip();
    }
}
