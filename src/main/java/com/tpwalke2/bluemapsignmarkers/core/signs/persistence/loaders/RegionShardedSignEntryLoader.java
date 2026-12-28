package com.tpwalke2.bluemapsignmarkers.core.signs.persistence.loaders;

import com.google.gson.Gson;
import com.tpwalke2.bluemapsignmarkers.Constants;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RegionShardedSignEntryLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.MOD_ID);

    private RegionShardedSignEntryLoader() {
    }

    public static boolean hasSignData(Path storageRoot) {
        if (!Files.isDirectory(storageRoot)) return false;

        try (var files = Files.walk(storageRoot)) {
            return files.anyMatch(RegionShardedSignEntryLoader::isRegionFile);
        } catch (IOException | java.io.UncheckedIOException e) {
            LOGGER.error("Failed to inspect marker storage {}", storageRoot, e);
            return true;
        }
    }

    public static List<SignEntry> loadSignEntries(Path storageRoot, MarkerGroup[] markerGroups, Gson gson) {
        return loadSignEntries(storageRoot, markerGroups, gson, ignored -> {});
    }

    public static List<SignEntry> loadSignEntries(Path storageRoot, MarkerGroup[] markerGroups, Gson gson,
                                                  java.util.function.Consumer<Path> failed) {
        var result = new ArrayList<SignEntry>();

        try (var files = Files.walk(storageRoot)) {
            var regionFiles = files.filter(RegionShardedSignEntryLoader::isRegionFile).sorted().toList();
            for (var regionFile : regionFiles) {
                if (!loadRegionFile(regionFile, markerGroups, gson, result)) failed.accept(regionFile);
            }
        } catch (IOException | java.io.UncheckedIOException e) {
            failed.accept(storageRoot);
            LOGGER.error("Failed to walk markers storage directory {}", storageRoot, e);
        }

        return result;
    }

    private static boolean loadRegionFile(Path regionFile, MarkerGroup[] markerGroups, Gson gson, List<SignEntry> result) {
        try {
            var content = Files.readString(regionFile, StandardCharsets.UTF_8);
            var signEntries = VersionedFileSignEntryLoader.loadSignEntries(regionFile.toString(), content, markerGroups, gson);
            if (signEntries != null) {
                // Older converters may skip a malformed record. Never save that subset as complete.
                var envelope = com.google.gson.JsonParser.parseString(content).getAsJsonObject();
                var rows = com.google.gson.JsonParser.parseString(envelope.get("data").getAsString()).getAsJsonArray();
                if (rows.size() != signEntries.length) throw new IOException("Partial region conversion");
                for (var entry : signEntries) {
                    if (entry.key() == null || entry.key().parentMap() == null ||
                            (entry.frontText() == null || entry.backText() == null)
                                    && (entry.frontRawLines() == null || entry.backRawLines() == null))
                        throw new IOException("Invalid region entry");
                }
                result.addAll(Arrays.asList(signEntries));
                return true;
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to read region file {}", regionFile, e);
        }
        return false;
    }

    private static boolean isRegionFile(Path path) {
        if (!Files.isRegularFile(path)) return false;
        var name = path.getFileName().toString();
        return name.startsWith("r.") && name.endsWith(".json");
    }
}
