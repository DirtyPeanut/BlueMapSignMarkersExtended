package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.google.gson.Gson;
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
        published = EMPTY;
    }

    public static boolean ready() { return !published.ids().isEmpty(); }
    public static synchronized boolean publishing() { return pending != null && !pending.isDone(); }
    private static volatile String siteName = "BlueMap Sign Markers";

    public static void setSiteName(String name) {
        siteName = name == null || name.isBlank() ? "BlueMap Sign Markers" : name.strip()
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private ItemIcons() {}

    public static boolean contains(String id) {
        return id != null && published.ids().contains(id);
    }

    public static String itemTexture(String iconAddress) {
        return iconAddress == null ? null : published.textures().get(iconAddress);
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
        // Sign tooltips also need their stylesheet on servers without item icons.
        try (var css = ItemIcons.class.getResourceAsStream("/reference/tooltips.css")) {
            if (css == null) throw new IOException("Missing tooltips.css");
            var app = api.getWebApp();
            var path = app.getWebRoot().resolve("signmarkers/tooltips.css");
            Files.createDirectories(path.getParent());
            var styles = new StringBuilder(new String(css.readAllBytes(), UTF_8));
            // Custom icons can have any Y anchor. Only emit configured integer offsets.
            Arrays.stream(ConfigManager.get().getMarkerGroups())
                    .filter(group -> group.icon() != null && !group.icon().isEmpty())
                    .mapToInt(group -> group.offsetY()).distinct().sorted()
                    .forEach(y -> styles.append(".bmsm-pin.bmsm-anchor-").append(y)
                            .append(" { --bmsm-anchor: ").append(Math.max(0, y)).append("px; }\n"));
            var cssText = styles.toString();
            write(path, cssText.getBytes(UTF_8));
            app.registerStyle("signmarkers/tooltips.css?v=" + Integer.toHexString(cssText.hashCode()));
        } catch (Exception ex) {
            LOG.warn("Could not register sign tooltip styles", ex);
        }
        try (var script = ItemIcons.class.getResourceAsStream("/reference/labels.js")) {
            if (script == null) throw new IOException("Missing labels.js");
            var app = api.getWebApp();
            var bytes = script.readAllBytes();
            write(app.getWebRoot().resolve("signmarkers/labels.js"), bytes);
            app.registerScript("signmarkers/labels.js?v=" + Integer.toHexString(Arrays.hashCode(bytes)));
        } catch (Exception ex) {
            LOG.warn("Could not register sign marker list labels", ex);
        }
        if (!ConfigManager.get().itemIcons()) {
            published = EMPTY;
            return;
        }
        var app = api.getWebApp();
        var web = app.getWebRoot();
        boolean showButton = ConfigManager.get().showIconButton();
        var source = cache;
        if (source != null) {
            var file = source.folder().resolve("config.yml").toFile();
            setSiteName(file.isFile() ? org.bukkit.configuration.file.YamlConfiguration
                    .loadConfiguration(file).getString("reference-site-name") : null);
        }
        pending = worker.submit(() -> {
            try {
                var file = source.prepare();
                var names = validate(file);
                var catalog = new Catalog(names, itemTextures(source, names));
                publish(web, file, names);
                synchronized (ItemIcons.class) {
                    if (cache != source || Thread.currentThread().isInterrupted()) return;
                    published = catalog;
                }
                if (showButton) {
                    try (var script = ItemIcons.class.getResourceAsStream("/reference/button.js")) {
                        if (script == null) throw new IOException("Missing button.js");
                        write(web.resolve("signmarkers/button.js"), script.readAllBytes());
                        synchronized (ItemIcons.class) {
                            if (cache != source || Thread.currentThread().isInterrupted()) return;
                            app.registerScript("signmarkers/button.js");
                        }
                    } catch (Exception e) {
                        LOG.warn("Could not register the BlueMap sign icons button", e);
                    }
                }
                LOG.info("Published {} item icons from {}", names.size(), file);
                SignManager.refreshIcons();
            } catch (Exception e) {
                if (!Thread.currentThread().isInterrupted())
                    LOG.warn("Cannot publish item icons. Keeping existing pins. {}", e.toString(), e);
            }
        });
    }

    private static void publish(Path web, Path pack, Set<String> ids) throws IOException {
        var dir = web.resolve("signmarkers");
        var items = Files.createDirectories(dir.resolve("items"));
        try (var zip = new ZipFile(pack.toFile())) {
            for (String id : ids) {
                if (Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
                write(items.resolve(id + ".png"), read(zip, id + ".png"));
            }
            write(dir.resolve("atlas.png"), read(zip, "atlas.png"));
            write(dir.resolve("items.json"), new Gson().toJson(idsInOrder(zip, ids)).getBytes(UTF_8));
        }
        for (String file : List.of("icons.html", "icons.css", "icons.js")) {
            try (var stream = ItemIcons.class.getResourceAsStream("/reference/" + file)) {
                if (stream == null) throw new IOException("Missing page resource " + file);
                var bytes = stream.readAllBytes();
                if (file.equals("icons.html")) {
                    var html = new String(bytes, UTF_8).replace("BlueMap Sign Markers", siteName);
                    if (!ConfigManager.get().dynamicCategories()) html = html.replace("[Pin:Farm]", "[poi]");
                    bytes = html.getBytes(UTF_8);
                }
                write(dir.resolve(file), bytes);
            }
        }
    }

    private static String[] idsInOrder(ZipFile zip, Set<String> ids) throws IOException {
        var names = new Gson().fromJson(new String(read(zip, "items.json"), UTF_8), String[].class);
        if (!ids.equals(Set.of(names))) throw new IOException("Icon pack changed. Restart to load it.");
        return names;
    }
}
