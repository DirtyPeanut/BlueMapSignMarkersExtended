package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.google.gson.Gson;
import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import de.bluecolored.bluemap.api.BlueMapAPI;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Local, administrator-supplied assets. No remote lookups or client assets in the plugin JAR. */
public final class ItemIcons {
    private static volatile Set<String> ids = Set.of();
    private static Path pack;
    private static String siteName = "BlueMap Sign Markers";

    public static void setSiteName(String name) {
        if (name != null && !name.isBlank()) siteName = name.strip()
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private ItemIcons() {}

    public static boolean contains(String id) {
        return id != null && ids.contains(id);
    }

    public static void load(Path folder) throws IOException {
        pack = folder.resolve("item-icons.zip");
        ids = Set.of();
        if (!Files.exists(pack) && !ConfigManager.get().itemIcons()) return;
        try (var zip = new ZipFile(pack.toFile())) {
            var names = new Gson().fromJson(new String(read(zip, "items.json"), UTF_8), String[].class);
            if (names == null || names.length == 0 || names.length > 10000) throw new IOException("Invalid icon list");
            for (var name : names) {
                if (name == null || !name.matches("[a-z0-9_]{1,100}") || zip.getEntry(name + ".png") == null)
                    throw new IOException("Invalid or missing icon");
            }
            if (zip.getEntry("atlas.png") == null) throw new IOException("Missing atlas");
            ids = Set.of(names);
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

    public static void publish(BlueMapAPI api) throws IOException {
        if (ids.isEmpty() || !ConfigManager.get().itemIcons()) return;
        publish(api.getWebApp().getWebRoot());
    }

    static void publish(Path web) throws IOException {
        var dir = web.resolve("signmarkers");
        var items = Files.createDirectories(dir.resolve("items"));
        try (var zip = new ZipFile(pack.toFile())) {
            for (String id : ids) write(items.resolve(id + ".png"), read(zip, id + ".png"));
            write(dir.resolve("atlas.png"), read(zip, "atlas.png"));
            write(dir.resolve("items.json"), new Gson().toJson(idsInOrder(zip)).getBytes(UTF_8));
        }
        for (String file : List.of("icons.html", "icons.css", "icons.js")) {
            try (var stream = ItemIcons.class.getResourceAsStream("/reference/" + file)) {
                if (stream == null) throw new IOException("Missing page resource " + file);
                var bytes = stream.readAllBytes();
                if (file.equals("icons.html"))
                    bytes = new String(bytes, UTF_8).replace("BlueMap Sign Markers", siteName).getBytes(UTF_8);
                write(dir.resolve(file), bytes);
            }
        }
    }

    private static String[] idsInOrder(ZipFile zip) throws IOException {
        var names = new Gson().fromJson(new String(read(zip, "items.json"), UTF_8), String[].class);
        if (!ids.equals(Set.of(names))) throw new IOException("Icon pack changed. Restart to load it.");
        return names;
    }
}
