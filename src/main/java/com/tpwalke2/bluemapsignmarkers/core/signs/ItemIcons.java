package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.google.gson.Gson;
import com.tpwalke2.bluemapsignmarkers.WebSettings;
import com.tpwalke2.bluemapsignmarkers.WebBundle;
import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import de.bluecolored.bluemap.api.BlueMapAPI;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Only advertise icons after their web assets have been published. */
public final class ItemIcons {
    private record Catalog(Set<String> ids, Map<String, String> textures) {}
    private static final Catalog EMPTY = new Catalog(Set.of(), Map.of());
    private static volatile Catalog published = EMPTY;
    private static IconCache cache;
    private static java.util.concurrent.ExecutorService worker;
    private static java.util.concurrent.Future<?> pending;
    private static volatile boolean publicationFailed;
    public static boolean publicationFailed() { return publicationFailed; }
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ItemIcons.class);

    public static synchronized void configure(Path folder, Path blueMap, String version) {
        stop();
        cache = new IconCache(folder, blueMap, version);
        worker = java.util.concurrent.Executors.newSingleThreadExecutor(
                Thread.ofPlatform().daemon().name("BlueMapSignMarkers-icons").factory());
    }

    public static synchronized void cancel() {
        if (pending != null) pending.cancel(true);
        pending = null;
    }

    public static synchronized void stop() {
        cancel();
        if (worker != null) worker.shutdownNow();
        worker = null;
        cache = null;
        publicationFailed = false;
        published = EMPTY;
    }

    public static boolean ready() { return !published.ids().isEmpty(); }
    public static synchronized boolean publishing() { return pending != null && !pending.isDone(); }
    private static volatile WebSettings settings=validateSettings(new org.bukkit.configuration.file.YamlConfiguration());
    public static WebSettings validateSettings(org.bukkit.configuration.ConfigurationSection config) {
        if (config.contains("journey-map", true) && !config.isConfigurationSection("journey-map"))
            throw new IllegalArgumentException("journey-map must be a configuration section");
        for (var key : List.of("journey-map.enabled", "journey-map.visible-by-default"))
            if (config.contains(key) && !config.isBoolean(key)) throw new IllegalArgumentException("Invalid boolean for " + key);
        com.tpwalke2.bluemapsignmarkers.journey.JourneyMapTask.categories(config);
        return WebSettings.read(config,"signmarkers","icons.html","BlueMap Sign Markers Extended","Sign icons");
    }
    public static WebSettings validateReload(org.bukkit.configuration.ConfigurationSection config, Path folder) {
        var next = validateSettings(config);
        if (!next.directory().equals(settings.directory()))
            throw new IllegalArgumentException("Changing web.directory requires a restart.");
        try {
            next.css("", folder);
        } catch (IOException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
        return next;
    }
    public static void settings(org.bukkit.configuration.ConfigurationSection config){settings=validateSettings(config);}
    public static WebSettings webSettings(){return settings;}
    public static String iconPath(String path){
        return path!=null&&path.startsWith("signmarkers/items/")?settings.directory()+path.substring("signmarkers".length()):path;
    }

    private ItemIcons() {}

    public static boolean contains(String id) {
        return id != null && published.ids().contains(id);
    }

    public static String itemTexture(String iconAddress) {
        return iconAddress == null ? null : published.textures().get(iconAddress.replaceFirst("^"+settings.directory()+"/items/","signmarkers/items/"));
    }

    // JourneyMap's item picker looks up a flat vanilla texture by registry ID.
    // A rendered model or custom web image need not have a matching client texture.
    static Map<String, String> itemTextures(IconCache source, Set<String> names) {
        var textures = new HashMap<String, String>();
        try (var client = new ZipFile(source.client().toFile())) {
            for (String id : names) {
                var path = "textures/item/" + id + ".png";
                if (client.getEntry("assets/minecraft/items/" + id + ".json") != null
                        && client.getEntry("assets/minecraft/" + path) != null) {
                    textures.put("signmarkers/items/" + id + ".png", "minecraft:" + path);
                }
            }
        } catch (IOException | RuntimeException unavailable) {
            // A custom web pack works without a cached vanilla client.
            LOG.debug("Vanilla item textures unavailable for JourneyMap", unavailable);
            return Map.of();
        }
        return Map.copyOf(textures);
    }

    static Set<String> validate(Path pack) throws IOException {
        try (var zip = new ZipFile(pack.toFile())) {
            var names = new Gson().fromJson(new String(read(zip, "items.json"), UTF_8), String[].class);
            if (names == null || names.length == 0 || names.length > 10000) throw new IOException("Invalid icon list");
            for (var name : names) {
                if (name == null || !name.matches("[a-z0-9_]{1,100}") || zip.getEntry(name + ".png") == null)
                    throw new IOException("Invalid or missing icon");
            }
            if (zip.getEntry("atlas.png") == null) throw new IOException("Missing atlas");
            return Set.of(names);
        }
    }

    private static byte[] read(ZipFile zip, String name) throws IOException {
        var entry = zip.getEntry(name);
        if (entry == null || entry.getSize() < 0 || entry.getSize() > 8_000_000)
            throw new IOException("Missing or oversized icon resource " + name);
        try (var stream = zip.getInputStream(entry)) {
            return stream.readAllBytes();
        }
    }

    private static void write(Path path, byte[] data) throws IOException {
        if (Files.isRegularFile(path) && Arrays.equals(Files.readAllBytes(path), data)) return;
        var tmp = Files.createTempFile(path.getParent(), ".icons", ".tmp");
        try {
            Files.write(tmp, data);
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static synchronized void publish(BlueMapAPI api) {
        cancel();
        if (worker == null) return;
        publicationFailed = false;
        boolean showButton = showButton();
        try {
            var assets = overlays(bundle);
            var app = api.getWebApp();
            var dir = app.getWebRoot().resolve(settings.directory());
            if (!showButton && Files.isRegularFile(dir.resolve("button.js"))) assets.put("button.js",new byte[0]);
            WebBundle.publish(dir,assets);
            app.registerStyle(settings.directory()+"/tooltips.css?v=" + Integer.toHexString(new String(assets.get("tooltips.css"),UTF_8).hashCode()));
            app.registerScript(settings.directory()+"/labels.js?v=" + Integer.toHexString(Arrays.hashCode(assets.get("labels.js"))));
        } catch (Exception ex) {
            publicationFailed = true;
            LOG.warn("Could not publish sign tooltip styles and labels", ex);
        }
        if (!ConfigManager.get().itemIcons()) {
            published = EMPTY;
            return;
        }
        var app = api.getWebApp();
        var web = app.getWebRoot();
        var source = cache;
        var style=settings;
        pending = worker.submit(() -> {
            try {
                var file = source.prepare();
                var names = validate(file);
                var catalog = new Catalog(names, itemTextures(source, names));
                publish(web, file, names,style,source.folder());
                synchronized (ItemIcons.class) {
                    if (cache != source || Thread.currentThread().isInterrupted()) return;
                    published = catalog;
                }
                if (showButton) {
                    synchronized (ItemIcons.class) {
                        if (cache != source || Thread.currentThread().isInterrupted()) return;
                        app.registerScript(style.directory()+"/button.js");
                    }
                }
                LOG.info("Published {} item icons from {}", names.size(), file);
                SignManager.refreshIcons();
            } catch (Exception e) {
                synchronized (ItemIcons.class) {
                    if (cache != source || Thread.currentThread().isInterrupted()) return;
                    publicationFailed = true;
                    LOG.warn("Cannot publish item icons. Keeping existing pins. {}", e.toString(), e);
                }
            }
        });
    }

    private static void publish(Path web, Path pack, Set<String> ids, WebSettings style, Path folder) throws IOException {
        var dir = web.resolve(style.directory());
        var items = Files.createDirectories(dir.resolve("items"));
        try (var zip = new ZipFile(pack.toFile())) {
            for (String id : ids) {
                if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
                write(items.resolve(id + ".png"), read(zip, id + ".png"));
            }
            write(dir.resolve("atlas.png"), read(zip, "atlas.png"));
            write(dir.resolve("items.json"), new Gson().toJson(idsInOrder(zip, ids)).getBytes(UTF_8));
        }
        synchronized (ItemIcons.class) {
            if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
            Map<String,byte[]> assets = new LinkedHashMap<>();
            page(assets,bundle,style,folder,ids);
            WebBundle.publish(dir,assets);
        }
    }

    private static WebBundle bundle = new WebBundle("reference/", "icons.css", "icons.js", "icons.html",
            "button.js", "labels.js", "tooltips.css");

    private static boolean showButton() {
        return ConfigManager.get().itemIcons() && ConfigManager.get().showIconButton() && settings.showButton();
    }

    private static Map<String,byte[]> overlays(WebBundle source) throws IOException {
        var styles = new StringBuilder(source.text("tooltips.css"));
        // Custom icons can have any Y anchor. Only emit configured integer offsets.
        Arrays.stream(ConfigManager.get().getMarkerGroups())
                .filter(group -> group.icon() != null && !group.icon().isEmpty())
                .mapToInt(group -> group.offsetY()).distinct().sorted()
                .forEach(y -> styles.append(".bmsm-pin.bmsm-anchor-").append(y)
                        .append(" { --bmsm-anchor: ").append(Math.max(0, y)).append("px; }\n"));
        var cssText = styles.toString().replace("signmarkers/items/",settings.directory()+"/items/");
        Map<String,byte[]> assets = new LinkedHashMap<>();
        assets.put("tooltips.css",cssText.getBytes(UTF_8));
        assets.put("labels.js",source.text("labels.js").getBytes(UTF_8));
        return assets;
    }

    private static void page(Map<String,byte[]> assets, WebBundle source, WebSettings style,
                             Path folder, Set<String> ids) throws IOException {
        if (showButton()) assets.put("button.js",style.buttonScript(source.text("button.js"),"signmarkers","Sign icons").getBytes(UTF_8));
        assets.put("icons.css",style.css(source.text("icons.css"),folder).getBytes(UTF_8));
        assets.put("icons.js",source.text("icons.js").getBytes(UTF_8));
        var html = style.html(source.text("icons.html"),"Sign icons");
        if (style.logo().isEmpty()) {
            html = html.replace("<span class=\"gem\"></span>", ids.contains("compass")
                    ? "<span class=\"compass\" aria-hidden=\"true\"></span>" : "");
        }
        if (!ConfigManager.get().dynamicCategories()) html = html.replace("[Pin:Farm]", "[poi]");
        assets.put("icons.html",WebSettings.versionAssets(html,assets,"icons").getBytes(UTF_8));
    }

    public static synchronized void updateWeb(BlueMapAPI api, Path installed, Path updates) throws IOException {
        if (cache == null || publishing() || (ConfigManager.get().itemIcons() && !ready()))
            throw new IOException("Item icons are not ready. Check status and retry.");
        var next = bundle.staged(installed,updates);
        var assets = overlays(next);
        if (ConfigManager.get().itemIcons()) page(assets,next,settings,cache.folder(),published.ids());
        WebBundle.publish(api.getWebApp().getWebRoot().resolve(settings.directory()),assets);
        bundle = next;
    }

    private static String[] idsInOrder(ZipFile zip, Set<String> ids) throws IOException {
        var names = new Gson().fromJson(new String(read(zip, "items.json"), UTF_8), String[].class);
        if (!ids.equals(Set.of(names))) throw new IOException("Icon pack changed. Restart to load it.");
        return names;
    }
}
