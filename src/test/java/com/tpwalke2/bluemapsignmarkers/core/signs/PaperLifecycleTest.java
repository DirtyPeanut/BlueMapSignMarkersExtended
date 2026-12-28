package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import com.tpwalke2.bluemapsignmarkers.config.ConfigProvider;
import com.tpwalke2.bluemapsignmarkers.core.bluemap.BlueMapAPIConnector;
import com.tpwalke2.bluemapsignmarkers.core.signs.persistence.SignProvider;
import de.bluecolored.bluemap.api.*;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.block.sign.SignSide;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class PaperLifecycleTest {
    private static <T> T proxy(Class<T> type, Function<String, Object> lookup) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (obj, method, args) -> lookup.apply(method.getName())));
    }

    private static SignSide side(String tag, DyeColor dye) {
        return proxy(SignSide.class, method -> switch (method) {
            case "lines" -> List.of(Component.empty(), Component.text(tag), Component.text("Bridge"), Component.empty());
            case "getColor" -> dye;
            default -> throw new AssertionError(method);
        });
    }

    private static class Maps extends BlueMapAPI {
        final Map<String, MarkerSet> sets = new ConcurrentHashMap<>();
        final Map<String, MarkerSet> roof = new ConcurrentHashMap<>();
        BlueMapMap map(String id, Map<String, MarkerSet> layers) {
            return proxy(BlueMapMap.class, method -> switch (method) {
                case "getMarkerSets" -> layers;
                case "getId" -> id;
                default -> throw new AssertionError(method);
            });
        }
        public Collection<BlueMapMap> getMaps() { return List.of(map("base", sets), map("roof", roof)); }
        public Optional<BlueMapWorld> getWorld(Object name) {
            if (!"custom_world".equals(name)) return Optional.empty();
            return Optional.of(proxy(BlueMapWorld.class, method -> getMaps()));
        }
        public RenderManager getRenderManager() { throw new UnsupportedOperationException(); }
        Path web;
        final List<String> scripts = new java.util.concurrent.CopyOnWriteArrayList<>();
        public WebApp getWebApp() {
            if (web == null) throw new UnsupportedOperationException();
            return (WebApp) Proxy.newProxyInstance(WebApp.class.getClassLoader(), new Class<?>[]{WebApp.class},
                    (obj, method, args) -> switch (method.getName()) {
                        case "getWebRoot" -> web;
                        case "registerScript" -> {
                            scripts.add((String) args[0]);
                            yield null;
                        }
                        default -> throw new AssertionError(method);
                    });
        }
        public de.bluecolored.bluemap.api.plugin.Plugin getPlugin() { throw new UnsupportedOperationException(); }
        public Collection<BlueMapWorld> getWorlds() { throw new UnsupportedOperationException(); }
        public Optional<BlueMapMap> getMap(String id) { throw new UnsupportedOperationException(); }
        public String getBlueMapVersion() { return "5.31"; }
        void enable() throws Exception { registerInstance(this); }
        void disable() throws Exception { unregisterInstance(this); }
        boolean present() {
            var layer = sets.get("Points of Interest");
            return layer != null && layer.getMarkers().size() == 1;
        }
    }

    private static void await(BooleanSupplier ready) throws InterruptedException {
        long start = System.nanoTime();
        while (!ready.getAsBoolean() && System.nanoTime() - start < 5_000_000_000L) Thread.sleep(10);
        assertTrue(ready.getAsBoolean());
    }

    private static SignEntry pin(String icon) {
        return new SignEntry(new SignEntryKey(1, 65, 1, "example:custom"), PlayerIds.UNKNOWN, null, null, 1,
                new String[]{"[Pin:Market]", icon, "Fresh"}, new String[]{""}, "BLACK", "BLACK");
    }

    @Test
    void freshInstallGeneratesAndRefreshesExistingPin(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        ConfigManager.reload();
        assertTrue(ConfigManager.get().itemIcons());
        ConfigManager.reload();
        assertTrue(ConfigManager.get().itemIcons());
        IconCacheTest.client(dir);
        BlueMapAPIConnector.setMapsConfigDir(dir);
        BlueMapAPIConnector.registerWorld("example:custom", "custom_world");
        var api = new Maps();
        api.web = dir.resolve("web");
        ItemIcons.configure(dir, dir, "26.3");
        try {
            SignManager.start();
            SignManager.addOrUpdate(new SignEntry(pin("").key(), PlayerIds.UNKNOWN, null, null, 1,
                    new String[]{"[poi]", ":carrot:", "Fresh"}, new String[]{""}, "BLACK", "BLACK"));
            assertFalse(ItemIcons.ready());
            api.enable();
            await(() -> {
                var layer = api.sets.get("Points of Interest");
                if (layer == null) return false;
                var marker = layer.getMarkers().get("x1_y65_z1");
                return marker instanceof de.bluecolored.bluemap.api.markers.POIMarker poi
                        && "signmarkers/items/carrot.png".equals(poi.getIconAddress());
            });
            assertTrue(Files.readString(api.web.resolve("signmarkers/icons.html")).contains("[poi]"));
            assertTrue(Files.isRegularFile(api.web.resolve("signmarkers/items/carrot.png")));
            assertFalse(Files.exists(dir.resolve("item-icons.zip")));
            assertEquals(List.of("signmarkers/button.js"), api.scripts);
            assertTrue(Files.readString(api.web.resolve(api.scripts.getFirst())).contains("signmarkers/icons.html"));
        } finally {
            ItemIcons.stop();
            SignManager.stop();
            api.disable();
        }
    }

    @Test
    void hiddenButtonStillPublishesReference(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        Files.writeString(dir.resolve("BMSM-Core.json"), """
                {"itemIcons":true, "showIconButton":false}
                """);
        ConfigManager.reload();
        assertFalse(ConfigManager.get().showIconButton());
        IconCacheTest.client(dir);
        var api = new Maps();
        api.web = dir.resolve("web");
        ItemIcons.configure(dir, dir, "26.3");
        try {
            ItemIcons.publish(api);
            await(ItemIcons::ready);
            assertTrue(api.scripts.isEmpty());
            assertFalse(Files.exists(api.web.resolve("signmarkers/button.js")));
            assertTrue(Files.isRegularFile(api.web.resolve("signmarkers/icons.html")));
            assertTrue(ItemIcons.contains("carrot"));
        } finally {
            ItemIcons.stop();
        }
    }

    @Test
    void dynamicLifecycle(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        var settings = dir.resolve("BMSM-Core.json");
        Files.writeString(settings, """
            {"markerGroups":[],"dynamicCategories":true,"itemIcons":true,"reservedCategories":["Home"]}
            """);
        ConfigManager.reload();
        try (var zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(dir.resolve("item-icons.zip")))) {
            for (String name : List.of("items.json", "atlas.png", "carrot.png", "bread.png")) {
                zip.putNextEntry(new java.util.zip.ZipEntry(name));
                zip.write(name.endsWith("json") ? "[\"bread\",\"carrot\"]".getBytes() : new byte[]{1});
                zip.closeEntry();
            }
        }
        ItemIcons.configure(dir, dir, "26.3");
        var api = new Maps();
        api.web = dir.resolve("web");
        ItemIcons.publish(api);
        await(() -> !api.scripts.isEmpty());
        assertEquals(List.of("signmarkers/button.js"), api.scripts);
        assertTrue(Files.exists(dir.resolve("web/signmarkers/icons.html")));
        assertTrue(Files.exists(dir.resolve("web/signmarkers/items/carrot.png")));
        assertFalse(ItemIcons.contains("pick"));
        BlueMapAPIConnector.setMapsConfigDir(dir);
        BlueMapAPIConnector.registerWorld("example:custom", "custom_world");
        api.enable();
        try {
            String id = "bmsm-category-market";
            for (String item : List.of("carrot", "bread", "pick", "bread")) {
                SignManager.addOrUpdate(pin(":" + item + ":"));
                await(() -> {
                    var layer = api.sets.get(id);
                    if (layer == null) return false;
                    var marker = layer.getMarkers().get("x1_y65_z1");
                    if (!(marker instanceof de.bluecolored.bluemap.api.markers.POIMarker poi)) return false;
                    return item.equals("pick") ? !String.valueOf(poi.getIconAddress()).contains("signmarkers/")
                            : ("signmarkers/items/" + item + ".png").equals(poi.getIconAddress());
                });
            }
            api.disable();
            api.sets.clear();
            api.enable();
            await(() -> api.sets.containsKey(id) && !api.sets.get(id).getMarkers().isEmpty());
            SignManager.remove(pin("").key());
            await(() -> !api.sets.containsKey(id));
            for (String type : List.of("Line", "Area", "Volume")) {
                var keys = new ArrayList<SignEntryKey>();
                for (int i = 0; i < 3; i++) {
                    var key = new SignEntryKey(i, 75 + i, i*i, "example:custom");
                    keys.add(key);
                    SignManager.addOrUpdate(new SignEntry(key, "00000000-0000-0000-0000-000000000001", null, null, i,
                            new String[]{"[" + type + ":Market]", "Main"}, new String[]{""}, "RED", "BLACK"));
                }
                await(() -> api.sets.containsKey(id) && !api.sets.get(id).getMarkers().isEmpty());
                keys.forEach(SignManager::remove);
                await(() -> !api.sets.containsKey(id));
            }
        } finally {
            SignManager.stop();
            api.disable();
            ItemIcons.stop();
            Files.delete(dir.resolve("item-icons.zip"));
            Files.writeString(settings, "{}");
            ConfigManager.reload();
        }
    }

    @Test
    void backSideDyeReloadAndRestart(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        ConfigManager.reload();
        BlueMapAPIConnector.setMapsConfigDir(dir);
        Files.writeString(dir.resolve("roof.conf"), "render-mask: [{ min-y: 127 }]");
        var key = new SignEntryKey(-10, 70, 20, "example:custom");
        BlueMapAPIConnector.registerWorld(key.parentMap(), "custom_world");
        var api = new Maps();
        api.enable();
        try {
            SignManager.start();
            SignManager.addOrUpdate(SignHelper.capture(key, "user", side("", DyeColor.BLACK), side("[poi]", DyeColor.RED)));
            await(api::present);
            assertTrue(api.roof.get("Points of Interest").getMarkers().isEmpty());
            var first = SignManager.find(key);
            assertEquals("RED", SignEntryHelper.getDye(first));
            assertEquals("Bridge", SignEntryHelper.getLabel(first));
            SignManager.addOrUpdate(SignHelper.capture(key, PlayerIds.UNKNOWN, side("", DyeColor.BLACK), side("[poi]", DyeColor.BLUE)));
            assertEquals("user", SignManager.find(key).playerId());
            assertEquals(first.createdAtMillis(), SignManager.find(key).createdAtMillis());
            var config = dir.resolve("BMSM-Core.json");
            var original = Files.readString(config);
            api.disable();
            Files.writeString(config, original.replace("[poi]", "[other]"));
            api.enable();
            await(() -> !api.present());
            SignManager.addOrUpdate(SignHelper.capture(key, PlayerIds.UNKNOWN, side("", DyeColor.BLACK), side("[poi]", DyeColor.BLUE)));
            assertNotNull(SignManager.find(key));
            api.disable();
            Files.writeString(config, original);
            api.sets.clear();
            api.enable();
            await(api::present);
            SignProvider.saveSigns(dir.resolve("signs"));
            SignManager.stop();
            api.sets.clear();
            SignProvider.loadSigns(dir.resolve("signs"), dir.resolve("signs.json").toString());
            await(api::present);
            assertEquals("BLUE", SignEntryHelper.getDye(SignManager.find(key)));
            SignManager.remove(key);
            await(() -> !api.present());
            assertTrue(SignManager.getKeysInChunk(key.parentMap(), -1, 1).isEmpty());
        } finally {
            SignManager.stop();
            api.disable();
        }
    }
}
