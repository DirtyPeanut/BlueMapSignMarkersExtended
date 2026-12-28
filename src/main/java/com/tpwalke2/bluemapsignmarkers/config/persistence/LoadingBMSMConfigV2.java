package com.tpwalke2.bluemapsignmarkers.config.persistence;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;

public final class LoadingBMSMConfigV2 {
    private JsonElement dynamicCategorySorting;
    private JsonElement sortDynamicCategoriesAlphabetically;
    public JsonElement dynamicCategorySorting() { return dynamicCategorySorting; }
    public JsonElement sortDynamicCategoriesAlphabetically() { return sortDynamicCategoriesAlphabetically; }

    private JsonElement maxMarkersPerPlayer;
    public JsonElement maxMarkersPerPlayer() { return maxMarkersPerPlayer; }
    private JsonElement maxDynamicCategories;
    public JsonElement maxDynamicCategories() { return maxDynamicCategories; }
    private JsonElement maxDynamicCategoriesPerPlayer;
    public JsonElement maxDynamicCategoriesPerPlayer() { return maxDynamicCategoriesPerPlayer; }
    private JsonElement maxPointsPerShape;
    public JsonElement maxPointsPerShape() { return maxPointsPerShape; }
    private JsonElement hideMarkerMetadata = new JsonPrimitive(true);
    private JsonElement centerVisibleText;
    private JsonElement displayOnlyTags;
    public boolean hideMarkerMetadata() { return enabled(hideMarkerMetadata); }
    public boolean centerVisibleText() {
        return !(centerVisibleText instanceof JsonPrimitive flag && flag.isBoolean()) || flag.getAsBoolean();
    }
    public java.util.List<String> displayOnlyTags() {
        if (!(displayOnlyTags instanceof com.google.gson.JsonArray tags)) return java.util.List.of();
        return tags.asList().stream().filter(tag -> tag instanceof JsonPrimitive p && p.isString())
                .map(JsonElement::getAsString).map(String::strip).filter(tag -> !tag.isEmpty()).distinct().toList();
    }

    private JsonElement dynamicCategories;
    private JsonElement itemIcons;
    private JsonElement showIconButton = new JsonPrimitive(true);
    private java.util.List<String> reservedCategories = java.util.List.of();

    private static boolean enabled(JsonElement value) {
        return value instanceof JsonPrimitive flag && flag.isBoolean() && flag.getAsBoolean();
    }
    public boolean dynamicCategories() { return enabled(dynamicCategories); }
    public boolean showIconButton() { return enabled(showIconButton); }
    public boolean itemIcons() { return enabled(itemIcons); }
    public java.util.List<String> reservedCategories() { return reservedCategories; }

    public LoadingBMSMConfigV2() {
    }

    public LoadingBMSMConfigV2(LoadingMarkerGroupV2[] markerGroups) {
        this.markerGroups = markerGroups;
    }

    public LoadingBMSMConfigV2(LoadingMarkerGroupV2 markerGroup) {
        this.markerGroups = new LoadingMarkerGroupV2[]{markerGroup};
    }

    private LoadingMarkerGroupV2[] markerGroups = new LoadingMarkerGroupV2[]{defaultGroup()};
    // Read as a raw JsonElement (like sorting/lineWidth/etc. on LoadingMarkerGroupV2) so a malformed value
    // (wrong type, non-positive) degrades to the default with a warning instead of failing GSON.fromJson
    // for the whole config.
    private JsonElement shutdownAwaitSeconds = new JsonPrimitive(BMSMConfigV2.DEFAULT_SHUTDOWN_AWAIT_SECONDS);

    private static LoadingMarkerGroupV2 defaultGroup() {
        var defaultGroup = MarkerGroup.DEFAULT_POI_GROUP;
        return new LoadingMarkerGroupV2(
                defaultGroup.prefix(),
                new JsonPrimitive(defaultGroup.matchType().name()),
                new JsonPrimitive(defaultGroup.type().name()),
                defaultGroup.name(),
                defaultGroup.icon(),
                new JsonPrimitive(defaultGroup.offsetX()),
                new JsonPrimitive(defaultGroup.offsetY()),
                new JsonPrimitive(defaultGroup.defaultHidden()),
                new JsonPrimitive(defaultGroup.minDistance()),
                new JsonPrimitive(defaultGroup.maxDistance()),
                new JsonPrimitive(defaultGroup.lineWidth()),
                defaultGroup.lineColor(),
                defaultGroup.fillColor(),
                new JsonPrimitive(defaultGroup.sorting()),
                defaultGroup.toggleable(),
                defaultGroup.depthTest(),
                defaultGroup.cssClasses(),
                defaultGroup.allowPlayerColors());
    }

    public LoadingMarkerGroupV2[] getMarkerGroups() {
        return markerGroups;
    }

    public JsonElement getShutdownAwaitSeconds() {
        return shutdownAwaitSeconds;
    }
}
