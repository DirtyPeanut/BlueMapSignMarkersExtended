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
        final List<String> styles = new java.util.concurrent.CopyOnWriteArrayList<>();
        final List<String> scripts = new java.util.concurrent.CopyOnWriteArrayList<>();
        void checkScripts(boolean withButton) {
            assertTrue(scripts.getFirst().startsWith("signmarkers/labels.js?v="));
            assertTrue(Files.isRegularFile(web.resolve("signmarkers/labels.js")));
            assertEquals(withButton ? List.of("signmarkers/button.js") : List.of(),
                    scripts.subList(1, scripts.size()));
        }

        public WebApp getWebApp() {
            if (web == null) throw new UnsupportedOperationException();
            return (WebApp) Proxy.newProxyInstance(WebApp.class.getClassLoader(), new Class<?>[]{WebApp.class},
                    (obj, method, args) -> switch (method.getName()) {
                        case "getWebRoot" -> web;
                        case "registerStyle" -> {
                            styles.add((String) args[0]);
                            yield null;
                        }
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
            var html = Files.readString(api.web.resolve("signmarkers/icons.html"));
            assertTrue(html.contains("[poi]"));
            assertFalse(html.contains("class=\"gem\""));
            assertEquals(ItemIcons.contains("compass"), html.contains("class=\"compass\""));
            assertTrue(Files.isRegularFile(api.web.resolve("signmarkers/items/carrot.png")));
            assertFalse(Files.exists(dir.resolve("item-icons.zip")));
            api.checkScripts(true);
            assertTrue(Files.readString(api.web.resolve("signmarkers/button.js")).contains("signmarkers/icons.html"));
        } finally {
            ItemIcons.stop();
            SignManager.stop();
            api.disable();
        }
    }

    @Test
    void customWebDirectoryOwnsAllAssets(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        Files.writeString(dir.resolve("BMSM-Core.json"),"{\"itemIcons\":true,\"showIconButton\":true}");
        var candidate = new org.bukkit.configuration.file.YamlConfiguration();
        candidate.set("web.directory","pins");
        ItemIcons.settings(candidate);
        ConfigManager.reload();
        IconCacheTest.client(dir);
        var api = new Maps();
        api.web = dir.resolve("web");
        ItemIcons.configure(dir, dir, "26.3");
        try {
            ItemIcons.publish(api);
            await(() -> api.scripts.contains("pins/button.js"));
            assertTrue(api.scripts.getFirst().startsWith("pins/labels.js?v="));
            assertTrue(api.styles.getFirst().startsWith("pins/tooltips.css?v="));
            assertTrue(Files.readString(api.web.resolve("pins/button.js")).contains("pins/icons.html"));
            assertTrue(Files.isRegularFile(api.web.resolve("pins/items/carrot.png")));
            assertFalse(Files.exists(api.web.resolve("signmarkers")));
            assertEquals("pins/items/carrot.png",ItemIcons.iconPath("signmarkers/items/carrot.png"));
            await(() -> !ItemIcons.publishing());
            Files.writeString(dir.resolve("config.yml"),"web:\n  directory: moved\n");
            candidate.set("web.directory","moved");
            assertThrows(IllegalArgumentException.class, () -> ItemIcons.validateReload(candidate,dir));
            candidate.set("web.directory","pins");
            var custom = dir.resolve("custom.css");
            Files.write(custom,new byte[]{(byte)0xff});
            assertThrows(IllegalArgumentException.class, () -> ItemIcons.validateReload(candidate,dir));
            ItemIcons.publish(api);
            await(() -> !ItemIcons.publishing());
            assertTrue(ItemIcons.publicationFailed());
            assertFalse(Files.exists(api.web.resolve("moved")));
            assertTrue(ItemIcons.ready());
            Files.delete(custom);
            ItemIcons.publish(api);
            await(() -> !ItemIcons.publishing());
            assertFalse(ItemIcons.publicationFailed());
        } finally {
            ItemIcons.stop();
            ItemIcons.settings(new org.bukkit.configuration.file.YamlConfiguration());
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
            api.checkScripts(false);
            assertFalse(Files.exists(api.web.resolve("signmarkers/button.js")));
            assertTrue(Files.isRegularFile(api.web.resolve("signmarkers/icons.html")));
            assertTrue(ItemIcons.contains("carrot"));
        } finally {
            ItemIcons.stop();
        }
    }

    private static SignEntry point(int x, String tag, String owner) {
        return new SignEntry(new SignEntryKey(x,65,x*x,"example:custom"), owner, null, null, 1000+x,
                new String[]{tag,"Local"}, new String[]{""}, "BLACK","BLACK");
    }

    @Test
    void orderedRemovalAndRetainedMapReload(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        var settings = dir.resolve("BMSM-Core.json");
        var initial = """
            {"markerGroups":[{"prefix":"[poi]","name":"Old"}],"dynamicCategories":true,"reservedCategories":[]}
            """;
        Files.writeString(settings, initial);
        ConfigManager.reload();
        BlueMapAPIConnector.setMapsConfigDir(dir);
        BlueMapAPIConnector.registerWorld("example:custom","custom_world");
        var api = new Maps();
        String owner = UUID.randomUUID().toString();
        api.enable();
        try {
            for (int i=0; i<100; i++) {
                var p = point(i,"[Pin:Shop]",owner);
                SignManager.addOrUpdate(p);
                SignManager.remove(p.key());
            }
            for (int x=1;x<=2;x++) SignManager.addOrUpdate(point(x,"[Line:Rail]",owner));
            SignManager.addOrUpdate(point(3,"[poi]",owner));
            await(() -> api.roof.containsKey("Old") && !api.roof.get("Old").getMarkers().isEmpty());
            for (var sets : List.of(api.sets,api.roof)) {
                assertFalse(sets.containsKey("bmsm-category-shop"));
                var ids = sets.get("bmsm-category-rail").getMarkers().keySet();
                assertEquals(1, ids.size());
                assertFalse(ids.iterator().next().contains(owner));
            }
            api.disable();
            Files.writeString(settings, initial.replace("Old","New").replace("[]","[\"Rail\"]"));
            api.enable();
            await(() -> api.roof.containsKey("New") && !api.roof.get("New").getMarkers().isEmpty()
                    && !api.roof.containsKey("bmsm-category-rail"));
            for (var sets : List.of(api.sets,api.roof)) {
                assertTrue(sets.get("Old").getMarkers().isEmpty());
                assertFalse(sets.containsKey("bmsm-category-rail"));
                assertEquals(1,sets.get("New").getMarkers().size());
            }
        } finally {
            SignManager.stop();
            api.disable();
        }
    }

    @Test
    void identitySurvivesMissingRegistryButNotBlockReplacement() {
        String owner = UUID.randomUUID().toString();
        var placed = SignIdentity.resolve(point(1,"[Line:Rail]",owner),null,null,true);
        var scan = point(1,"[Line:Rail]",PlayerIds.UNKNOWN).identity(PlayerIds.UNKNOWN,98765,null);
        var recovered = SignIdentity.resolve(scan,null,SignIdentity.encode(placed),false);
        assertEquals(placed,recovered);
        var dormant = new SignEntry(scan.key(),UUID.randomUUID().toString(),null,null,12345,
                scan.frontRawLines(),new String[]{"[Home]"},"BLACK","BLACK");
        assertTrue(SignIdentity.hasDynamicTag(dormant));
        assertEquals(owner,SignIdentity.resolve(dormant,null,SignIdentity.encode(placed),false).playerId());
        var replaced = SignIdentity.resolve(scan,placed,null,false);
        assertNotEquals(placed.instanceId(),replaced.instanceId());
        assertEquals(PlayerIds.UNKNOWN,replaced.playerId());
        assertEquals(98765,replaced.createdAtMillis());
        var parser = new SignLinesParser(List.of(),true,true,List.of());
        var other = point(2,"[Line:Rail]",PlayerIds.UNKNOWN);
        assertNotEquals(SignManager.reparseFromRawLines(scan,parser).frontText().prefix(),
                SignManager.reparseFromRawLines(other,parser).frontText().prefix());
        var second = point(1,"[Line:Rail]",UUID.randomUUID().toString());
        assertEquals(second.playerId(),SignIdentity.resolve(second,placed,SignIdentity.encode(placed),true).playerId());
    }

    @Test
    void failedRegionRemainsRecoverableDuringCheckpoint(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        Files.writeString(dir.resolve("BMSM-Core.json"),"{\"dynamicCategories\":true}");
        ConfigManager.reload();
        var store = dir.resolve("signs");
        var legacy = dir.resolve("signs.json").toString();
        String owner = UUID.randomUUID().toString();
        try {
            SignProvider.loadSigns(store,legacy);
            for (int x=1;x<=2;x++) SignManager.addOrUpdate(point(x,"[Line:Rail]",owner));
            SignProvider.checkpoint(store);
            SignManager.stop();
            Path source;
            try (var files=Files.walk(store)) {
                source=files.filter(Files::isRegularFile).findFirst().orElseThrow();
            }
            String whole=Files.readString(source);
            String damaged=whole.substring(0,whole.length()-1);
            Files.writeString(source,damaged);
            SignProvider.loadSigns(store,legacy);
            SignManager.addOrUpdate(point(1,"[Line:Rail]",PlayerIds.UNKNOWN));
            SignManager.addOrUpdate(point(30,"[Pin:Town]",owner));
            SignProvider.checkpoint(store);
            SignProvider.saveSigns(store);
            assertEquals(damaged,Files.readString(source));
            try (var files=Files.list(source.getParent())) {
                assertEquals(damaged,Files.readString(files.filter(p->p.toString().endsWith(".recovery"))
                        .findFirst().orElseThrow()));
            }
            SignManager.stop();
            Files.writeString(source,whole);
            SignProvider.loadSigns(store,legacy);
            assertEquals(3,SignManager.getAll().size());
            assertTrue(SignManager.getAll().stream().allMatch(s -> owner.equals(s.playerId())));
        } finally {
            SignManager.stop();
        }
    }

    @Test
    void signTooltipStylesWithoutIcons(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        Files.writeString(dir.resolve("BMSM-Core.json"), """
                {"itemIcons":false,"markerGroups":[
                    {"prefix":"[store]","name":"Stores","icon":"assets/store.png","offsetY":37}
                ]}
                """);
        ConfigManager.reload();
        var api = new Maps();
        api.web = dir.resolve("web");
        ItemIcons.configure(dir, dir, "26.3");
        try {
            ItemIcons.publish(api);
            var css = Files.readString(api.web.resolve("signmarkers/tooltips.css"));
            assertEquals(List.of("signmarkers/tooltips.css?v=" + Integer.toHexString(css.hashCode())), api.styles);
            assertTrue(css.contains(".bm-marker-html.bmsm-pin:has("));
            assertTrue(css.contains(".bm-marker-highlight > .bm-marker-poi-label"));
            assertTrue(css.contains("translate(-50%, calc(-100% - 6px))"));
            assertTrue(css.contains(":has(.bmsm-detail)"));
            assertTrue(css.contains("white-space: nowrap"));
            assertTrue(css.contains("max-width: none"));
            assertTrue(css.contains("top: calc(-4px - var(--bmsm-anchor))"));
            assertTrue(css.contains(".bmsm-anchor-16 { --bmsm-anchor: 16px; }"));
            assertTrue(css.contains(".bmsm-anchor-37 { --bmsm-anchor: 37px; }"));
            api.checkScripts(false);
        } finally {
            ItemIcons.stop();
        }
    }

    @Test
    void categoryOrderSettings(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        var file = dir.resolve("BMSM-Core.json");
        ConfigManager.reload();
        assertTrue(Files.readString(file).contains("dynamicCategorySorting"));
        assertTrue(Files.readString(file).contains("sortDynamicCategoriesAlphabetically"));
        for (String json : List.of("{}", """
                {"dynamicCategorySorting":1.5,"sortDynamicCategoriesAlphabetically":"false"}
                """, """
                {"dynamicCategorySorting":2147483648,"sortDynamicCategoriesAlphabetically":1}
                """)) {
            Files.writeString(file, json);
            ConfigManager.reload();
            assertEquals(100, ConfigManager.get().dynamicCategorySorting());
            assertTrue(ConfigManager.get().sortDynamicCategoriesAlphabetically());
        }
    }

    @Test
    void limitsReloadAtomicallyAndKeepExistingSigns(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        var file = dir.resolve("BMSM-Core.json");
        ConfigManager.reload();
        assertEquals(0,ConfigManager.get().maxMarkersPerPlayer());
        assertFalse(Files.readString(file).contains("lineWidth"));
        assertTrue(Files.readString(file).contains("maxPointsPerShape"));
        var api = new Maps();
        BlueMapAPIConnector.setMapsConfigDir(dir);
        BlueMapAPIConnector.registerWorld("example:custom","custom_world");
        api.enable();
        String actor = "00000000-0000-0000-0000-000000000001";
        java.util.function.Predicate<String> user = n -> !n.equals("status") && !n.equals("bypass.limits");
        try {
            SignManager.start();
            var base = new SignEntry(new SignEntryKey(44,65,1,"example:custom"),actor,null,null,1,
                    new String[]{"[poi]","First"},new String[]{""},"BLACK","BLACK");
            SignManager.addOrUpdate(base);
            var second = new SignEntry(new SignEntryKey(45,65,1,"example:custom"),actor,null,null,2,
                    new String[]{""},new String[]{"[poi]","Second"},"BLACK","BLACK");
            assertNull(SignManager.authorize(second,actor,user));
            SignManager.releaseReservation(second.key());
            api.disable();
            Files.writeString(file, """
                {"maxMarkersPerPlayer":1,"maxPointsPerShape":3,"maxDynamicCategories":4,
                 "maxDynamicCategoriesPerPlayer":2,"hideMarkerMetadata":false,"centerVisibleText":false,
                 "displayOnlyTags":["[Base]"],"dynamicCategories":true}
                """);
            api.enable();
            var current = SignManager.activeConfig();
            assertFalse(current.hideMarkerMetadata());
            assertFalse(current.centerVisibleText());
            assertEquals(List.of("[Base]"), current.displayOnlyTags());
            assertEquals(2,current.maxDynamicCategoriesPerPlayer());
            assertEquals(4,current.maxDynamicCategories());
            assertEquals(3,current.maxPointsPerShape());
            assertNotNull(SignManager.authorize(second,actor,user));
            var other = "00000000-0000-0000-0000-000000000002";
            var hidden = new SignEntry(second.key(),actor,null,null,1,new String[]{"[Pin:Dock]"},
                    new String[]{""},"BLACK","BLACK");
            assertNotNull(SignManager.authorize(hidden,other,n -> !n.equals("edit.others")));
            var mixed = new SignEntry(second.key(),actor,null,null,1,new String[]{"[Pin:Dock]"},
                    new String[]{"[poi]"},"BLACK","BLACK");
            assertNotNull(SignManager.authorize(mixed,actor,n -> true));
            assertNull(SignManager.authorize(base,actor,user));
            for (String value : List.of("-1","1.5","2147483648","true","null","\"1\"")) {
                Files.writeString(file,"{\"maxMarkersPerPlayer\":"+value+"}");
                ConfigManager.reload();
                assertSame(current,ConfigManager.get());
                assertThrows(IllegalStateException.class, ConfigManager::start);
            }
            SignManager.remove(base.key());
            assertNull(SignManager.authorize(second,actor,user));
            assertNotNull(SignManager.authorize(base,actor,user));
            SignManager.releaseReservation(second.key());
            assertNull(SignManager.authorize(base,actor,user));
            api.disable();
            Files.writeString(file,"{}");
            api.enable();
            assertTrue(SignManager.activeConfig().hideMarkerMetadata());
            assertEquals(0,SignManager.activeConfig().maxMarkersPerPlayer());
        } finally {
            SignManager.stop();
            api.disable();
            Files.writeString(file,"{}");
            ConfigManager.reload();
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
        await(() -> api.scripts.contains("signmarkers/button.js"));
        api.checkScripts(true);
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
            var other = new SignEntry(new SignEntryKey(2, 65, 1, "example:custom"), PlayerIds.UNKNOWN,
                    null, null, 2, new String[]{"[Pin:Art]", "Studio"}, new String[]{""}, "BLACK", "BLACK");
            String art = "bmsm-category-art";
            assertEquals(100, api.sets.get(id).getSorting());
            SignManager.addOrUpdate(other);
            await(() -> api.sets.get(id).getSorting() == 101);
            assertEquals(100, api.sets.get(art).getSorting());
            SignManager.remove(other.key());
            await(() -> api.sets.get(id).getSorting() == 100 && !api.sets.containsKey(art));
            SignManager.addOrUpdate(other);
            await(() -> api.sets.get(id).getSorting() == 101);
            api.disable();
            Files.writeString(settings, """
                {"markerGroups":[],"dynamicCategories":true,"itemIcons":true,"reservedCategories":["Home"],
                 "dynamicCategorySorting":-27,"sortDynamicCategoriesAlphabetically":false}
                """);
            api.sets.clear();
            api.enable();
            await(() -> api.sets.containsKey(art) && api.sets.containsKey(id)
                    && api.sets.get(art).getSorting() == -27 && api.sets.get(id).getSorting() == -27);
            SignManager.remove(other.key());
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
