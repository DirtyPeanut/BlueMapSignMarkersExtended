package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroupType;

import java.util.*;
import java.util.function.Predicate;

/** Updated under the sign manager lock. Each block occupies at most one slot. */
final class MarkerRules {
    record Shape(String world, String prefix, String label) {}
    record Slot(String owner, String category, Shape shape, MarkerGroupType type, boolean icon) {}
    private final Map<SignEntryKey, Slot> slots = new HashMap<>();
    private final Map<String, Integer> markers = new HashMap<>();
    private final Map<String, Integer> layers = new HashMap<>();
    private final Map<String, Map<String, Integer>> memberships = new HashMap<>();
    private final Map<Shape, Integer> shapes = new HashMap<>();

    static Slot slot(SignEntry entry, Map<String, MarkerGroup> groups) {
        if (entry == null || entry.frontText() == null || entry.backText() == null) return null;
        var prefix = SignEntryHelper.getPrefix(entry);
        if (prefix == null) return null;
        var group = groups.get(prefix);
        if (group == null) group = DynamicCategories.resolve(prefix);
        if (group == null) return null;
        var shape = group.type() == MarkerGroupType.POI ? null :
                new Shape(entry.key().parentMap(), prefix, SignEntryHelper.getLabel(entry));
        return new Slot(entry.playerId(), group.dynamic() ? group.layerId() : null, shape, group.type(),
                entry.frontText().icon() != null || entry.backText().icon() != null);
    }

    private static <K> void adjust(Map<K, Integer> counts, K key, int delta) {
        if (key == null) return;
        if (counts.merge(key, delta, Integer::sum) == 0) counts.remove(key);
    }

    private void count(Slot slot, int delta) {
        if (slot == null) return;
        adjust(markers, slot.owner, delta);
        adjust(shapes, slot.shape, delta);
        if (slot.category == null) return;
        adjust(layers, slot.category, delta);
        var used = memberships.computeIfAbsent(slot.owner, ignored -> new HashMap<>());
        adjust(used, slot.category, delta);
        if (used.isEmpty()) memberships.remove(slot.owner);
    }

    void put(SignEntryKey key, Slot next) {
        var old = next == null ? slots.remove(key) : slots.put(key, next);
        if (Objects.equals(old, next)) return;
        count(old, -1);
        count(next, 1);
    }

    SignManager.Usage usage(String owner) {
        return new SignManager.Usage(markers.getOrDefault(owner,0), memberships.getOrDefault(owner,Map.of()).size(), layers.size());
    }

    int points(SignEntryKey key) {
        var slot = slots.get(key);
        return slot == null || slot.shape == null ? 0 : shapes.getOrDefault(slot.shape,0);
    }

    private static boolean full(int current, int limit) { return limit > 0 && current >= limit; }

    // Reserve successful edits until Paper commits them. Otherwise a burst in one tick can exceed a cap.
    String reserve(SignEntryKey key, String actor, Slot next, Predicate<String> allowed, BMSMConfigV2 config) {
        var old = slots.get(key);
        String owner = old != null ? old.owner : next == null ? null : next.owner;
        if (owner != null && !PlayerIds.UNKNOWN.equals(owner) && !actor.equals(owner)
                && !allowed.test("edit.others")) return "Only the creator can edit this map sign.";
        if (next == null) return null; // Release capacity only after the removal commits.
        String kind = switch (next.type) {
            case POI -> "pin";
            case LINE -> "line";
            case SHAPE -> "area";
            case EXTRUDE -> "volume";
        };
        if (!allowed.test("create") || !allowed.test("create." + kind))
            return "You can't create or change this kind of map marker.";
        if (next.icon && !allowed.test("icons")) return "You can't use item icons on map signs.";
        if (next.category != null && !layers.containsKey(next.category) && !allowed.test("create.category"))
            return "You can use an existing map category, but you can't start a new one.";
        if (!allowed.test("bypass.limits")) {
            if ((old == null || !next.owner.equals(old.owner))
                    && full(markers.getOrDefault(next.owner, 0), config.maxMarkersPerPlayer()))
                return "You've reached the map sign limit. Remove a marker first.";
            if (next.category != null) {
                var used = memberships.getOrDefault(next.owner, Map.of());
                String replaced = old == null ? null : old.category;
                if (!layers.containsKey(next.category)
                        && full(layers.size() - last(layers, replaced), config.maxDynamicCategories()))
                    return "The server has reached its map category limit. Use an existing category.";
                if (!used.containsKey(next.category)
                        && full(used.size() - (old != null && next.owner.equals(old.owner) ? last(used, replaced) : 0), config.maxDynamicCategoriesPerPlayer()))
                    return "You've reached your category limit. Use a category you already have a sign in.";
            }
            if (next.shape != null && (old == null || !next.shape.equals(old.shape))
                    && full(shapes.getOrDefault(next.shape, 0), config.maxPointsPerShape()))
                return "This route or boundary has reached its point limit.";
        }
        put(key, next);
        return null;
    }

    private static int last(Map<String, Integer> counts, String category) {
        return category != null && counts.getOrDefault(category, 0) == 1 ? 1 : 0;
    }
}
