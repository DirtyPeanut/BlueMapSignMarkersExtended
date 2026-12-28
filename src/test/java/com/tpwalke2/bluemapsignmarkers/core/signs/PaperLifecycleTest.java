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
        public WebApp getWebApp() { throw new UnsupportedOperationException(); }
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
