package com.tpwalke2.bluemapsignmarkers.core.signs.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import com.tpwalke2.bluemapsignmarkers.Constants;
import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignEntry;
import com.tpwalke2.bluemapsignmarkers.core.signs.SignManager;
import com.tpwalke2.bluemapsignmarkers.core.signs.persistence.loaders.RegionShardedSignEntryLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

public class SignProvider {
    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.MOD_ID);
    private static final Gson GSON = new GsonBuilder()
            .setStrictness(Strictness.LENIENT)
            .create();

    // A failed load must never grant permission to replace or quarantine the source.
    private static final java.util.Set<Path> protectedFiles = new java.util.HashSet<>();
    private static long savedRevision = -1;

    private static void protect(Path path, Path root) {
        protectedFiles.add(path);
        LOGGER.error("Protecting {} from writes until a successful reload on restart", path);
        if (path.equals(root)) return;
        try {
            Files.copy(path, path.resolveSibling(path.getFileName() + "." + java.util.UUID.randomUUID() + ".recovery"));
        } catch (Exception ex) {
            LOGGER.error("Recovery copy failed. Original remains protected: {}", path, ex);
        }
    }

    private SignProvider() {
    }

    public static synchronized void loadSigns(Path storageRoot, String legacyPath) {
        protectedFiles.clear();
        savedRevision = -1;
        LOGGER.info("Loading markers from {}...", storageRoot);

        try {
            var groups = ConfigManager.get().getMarkerGroups();

            // The legacy file's continued presence (not yet renamed to its ".migrated" backup) is what
            // signals an incomplete migration - not just "no region files exist yet". A crash partway
            // through a first migration can leave some region files written and others missing; re-running
            // migrate() in that case re-derives every region file from the still-present legacy source
            // (the actual source of truth) instead of loading the partial region-sharded state as if it
            // were complete, which would permanently lose every sign not yet written at crash time.
            var signEntries = Files.exists(Path.of(legacyPath)) || Files.notExists(storageRoot)
                    ? LegacySignFileMigrator.migrate(legacyPath, storageRoot, groups, GSON)
                    : RegionShardedSignEntryLoader.loadSignEntries(storageRoot, groups, GSON,
                            path -> protect(path, storageRoot));
            if (Files.exists(Path.of(legacyPath))) protect(storageRoot, storageRoot);

            for (SignEntry signEntry : signEntries) {
                try {
                    SignManager.addOrUpdate(signEntry);
                } catch (Exception entryException) {
                    LOGGER.error("Failed to load sign entry {}", signEntry.key(), entryException);
                }
            }
        } catch (Exception e) {
            protect(storageRoot, storageRoot);
            LOGGER.error("Failed to load markers", e);
        }
    }

    public static synchronized void checkpoint(Path storageRoot) {
        if (savedRevision != SignManager.revision()) saveSigns(storageRoot);
    }

    public static synchronized void saveSigns(Path storageRoot) {
        long revision = SignManager.revision();
        LOGGER.info("Saving markers to {}...", storageRoot);

        if (!RegionShardedSignEntryWriter.write(storageRoot, SignManager.getAll(), GSON, protectedFiles)) {
            LOGGER.error("One or more region files failed to save under {}; some signs may not survive a restart", storageRoot);
        } else {
            savedRevision = revision;
        }
    }
}
