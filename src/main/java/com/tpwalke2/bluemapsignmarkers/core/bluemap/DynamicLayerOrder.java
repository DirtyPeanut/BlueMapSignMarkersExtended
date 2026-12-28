package com.tpwalke2.bluemapsignmarkers.core.bluemap;

import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import de.bluecolored.bluemap.api.markers.MarkerSet;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

final class DynamicLayerOrder {
    private final Map<String, TreeMap<String, MarkerSet>> maps = new HashMap<>();

    synchronized void clear() {
        maps.clear();
    }

    synchronized void sync(String mapId, MarkerSet layer, BMSMConfigV2 config) {
        int base = config.dynamicCategorySorting();
        if (!config.sortDynamicCategoriesAlphabetically()) {
            layer.setSorting(base);
            return;
        }

        var layers = maps.computeIfAbsent(mapId, ignored -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
        String label = layer.getLabel();
        // Ordinary sign edits do not require renumbering the map.
        if (layer.getMarkers().isEmpty()) {
            if (!layers.remove(label, layer)) return;
        } else if (layers.put(label, layer) == layer) {
            return;
        }
        long rank = (long) base + layers.headMap(label).size();
        for (var affected : layers.tailMap(label).values()) {
            affected.setSorting((int) Math.min(Integer.MAX_VALUE, rank++));
        }
    }
}
