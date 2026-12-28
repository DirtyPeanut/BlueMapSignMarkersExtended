package com.tpwalke2.bluemapsignmarkers.config.models;

import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;

public final class BMSMConfigV2 {
    public static final int DEFAULT_SHUTDOWN_AWAIT_SECONDS = 5;

    public static final int DEFAULT_DYNAMIC_SORTING = 100;
    private int dynamicCategorySorting = DEFAULT_DYNAMIC_SORTING;
    private boolean sortDynamicCategoriesAlphabetically = true;
    public int dynamicCategorySorting() { return dynamicCategorySorting; }
    public boolean sortDynamicCategoriesAlphabetically() { return sortDynamicCategoriesAlphabetically; }

    private int maxMarkersPerPlayer;
    public int maxMarkersPerPlayer() { return maxMarkersPerPlayer; }
    private int maxDynamicCategories;
    public int maxDynamicCategories() { return maxDynamicCategories; }
    private int maxDynamicCategoriesPerPlayer;
    public int maxDynamicCategoriesPerPlayer() { return maxDynamicCategoriesPerPlayer; }
    private int maxPointsPerShape;
    public int maxPointsPerShape() { return maxPointsPerShape; }

    public BMSMConfigV2 withLimits(int markers, int categories, int perPlayer, int points) {
        var copy = new BMSMConfigV2(markerGroups, shutdownAwaitSeconds, dynamicCategories, itemIcons,
                showIconButton, reservedCategories, dynamicCategorySorting, sortDynamicCategoriesAlphabetically,
                hideMarkerMetadata, centerVisibleText, displayOnlyTags);
        copy.maxMarkersPerPlayer = markers;
        copy.maxDynamicCategories = categories;
        copy.maxDynamicCategoriesPerPlayer = perPlayer;
        copy.maxPointsPerShape = points;
        return copy;
    }

    private boolean hideMarkerMetadata = true;
    private boolean centerVisibleText = true;
    private java.util.List<String> displayOnlyTags = java.util.List.of();
    public boolean hideMarkerMetadata() { return hideMarkerMetadata; }
    public boolean centerVisibleText() { return centerVisibleText; }
    public java.util.List<String> displayOnlyTags() { return displayOnlyTags; }

    private boolean dynamicCategories;
    private boolean itemIcons;
    private boolean showIconButton = true;
    private java.util.List<String> reservedCategories = java.util.List.of();

    public boolean dynamicCategories() { return dynamicCategories; }
    public boolean showIconButton() { return showIconButton; }
    public boolean itemIcons() { return itemIcons; }
    public java.util.List<String> reservedCategories() { return reservedCategories; }

    public BMSMConfigV2(MarkerGroup[] groups, int timeout, boolean dynamic, boolean icons, boolean button,
                        java.util.List<String> reserved) {
        this(groups, timeout, dynamic, icons, button, reserved, DEFAULT_DYNAMIC_SORTING, true);
    }

    public BMSMConfigV2(MarkerGroup[] groups, int timeout, boolean dynamic, boolean icons, boolean button,
                        java.util.List<String> reserved, int sorting, boolean alphabetical) {
        this(groups, timeout, dynamic, icons, button, reserved, sorting, alphabetical, true, true, java.util.List.of());
    }

    public BMSMConfigV2(MarkerGroup[] groups, int timeout, boolean dynamic, boolean icons, boolean button,
                        java.util.List<String> reserved, int sorting, boolean alphabetical,
                        boolean hide, boolean center, java.util.List<String> tags) {
        this(groups, timeout);
        hideMarkerMetadata = hide;
        centerVisibleText = center;
        displayOnlyTags = java.util.List.copyOf(tags);
        dynamicCategorySorting = sorting;
        sortDynamicCategoriesAlphabetically = alphabetical;
        dynamicCategories = dynamic;
        itemIcons = icons;
        showIconButton = button;
        reservedCategories = java.util.List.copyOf(reserved);
    }

    public BMSMConfigV2() {}

    public BMSMConfigV2(MarkerGroup[] markerGroups) {
        this.markerGroups = markerGroups.clone();
    }

    public BMSMConfigV2(MarkerGroup markerGroup) {
        this.markerGroups = new MarkerGroup[]{markerGroup};
    }

    public BMSMConfigV2(MarkerGroup[] markerGroups, int shutdownAwaitSeconds) {
        this.markerGroups = markerGroups.clone();
        this.shutdownAwaitSeconds = shutdownAwaitSeconds;
    }

    private MarkerGroup[] markerGroups = new MarkerGroup[]{MarkerGroup.DEFAULT_POI_GROUP};
    // How long ReactiveQueue.shutdown() (used for the BlueMap marker-action queue) waits for in-flight
    // tasks to finish before forcing a shutdownNow(); see AGENTS.md / ReactiveQueue for why this matters.
    private int shutdownAwaitSeconds = DEFAULT_SHUTDOWN_AWAIT_SECONDS;

    // Clones both at construction (so a caller mutating the array it passed in can't reach into this
    // singleton) and here (so a caller mutating the returned array can't either).
    public MarkerGroup[] getMarkerGroups() {
        return markerGroups.clone();
    }

    public int getShutdownAwaitSeconds() {
        return shutdownAwaitSeconds;
    }
}
