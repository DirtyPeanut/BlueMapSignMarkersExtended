package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.Constants;
import com.tpwalke2.bluemapsignmarkers.common.SafeCall;
import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import com.tpwalke2.bluemapsignmarkers.config.models.BMSMConfigV2;
import com.tpwalke2.bluemapsignmarkers.core.bluemap.BlueMapAPIConnector;
import com.tpwalke2.bluemapsignmarkers.core.bluemap.IResetHandler;
import com.tpwalke2.bluemapsignmarkers.core.bluemap.actions.ActionFactory;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerSetIdentifierCollection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

public class SignManager implements IResetHandler {
    private static volatile SignManager instance;
    private static final java.util.concurrent.atomic.AtomicLong changes = new java.util.concurrent.atomic.AtomicLong();
    public static long revision() { return changes.get(); }
    private static final Object mutex = new Object();

    private static SignManager getInstance() {
        SignManager result = instance;
        if (result == null) {
            synchronized (mutex) {
                result = instance;
                if (result == null) {
                    instance = result = new SignManager();
                }
            }
        }
        return result;
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(Constants.MOD_ID);

    public static void addOrUpdate(SignEntry signEntry) {
        SafeCall.run("SignManager.addOrUpdate", () -> getInstance().addOrUpdateSign(signEntry));
    }

    public static void remove(SignEntryKey key) {
        SafeCall.run("SignManager.remove", () -> getInstance().removeByKey(key));
    }

    public static List<SignEntry> getAll() {
        return getInstance().getAllSigns();
    }

    public record Usage(int signs, int categories, int serverCategories) {}
    public record Listing(SignEntryKey key, String owner, String layer, String category,
                          String label, String kind, String markerId, int points) {}

    public static Usage usage(String owner) {
        var manager = getInstance();
        synchronized (manager) { return manager.rules.usage(owner); }
    }

    public static List<Listing> listings() {
        var manager = getInstance();
        synchronized (manager) {
            var result = new ArrayList<Listing>();
            for (var entry : manager.signCache.values()) {
                var rep = SignTransitionResolver.computeRepresentation(entry, manager.runtimeConfig.prefixGroupMap());
                if (rep == null) continue;
                var key = entry.key();
                var group = rep.group();
                var set = new com.tpwalke2.bluemapsignmarkers.core.markers.MarkerSetIdentifier(key.parentMap(), group);
                var kind = group.type().name().toLowerCase(java.util.Locale.ROOT);
                var id = kind.equals("poi") ? new com.tpwalke2.bluemapsignmarkers.core.markers.MarkerIdentifier(
                        key.x(), key.y(), key.z(), set).getId()
                    : new com.tpwalke2.bluemapsignmarkers.core.markers.MultiPointMarkerIdentifier(kind, rep.label(), set).getId();
                result.add(new Listing(key, entry.playerId(), group.layerId(), group.name(), rep.label(), kind, id, manager.rules.points(key)));
            }
            return List.copyOf(result);
        }
    }

    public record Pin(SignEntryKey key, String layer, String group, String label, String detail) {}

    public static boolean publicationsSettled() {
        return getInstance().blueMapAPIConnector.publicationsSettled();
    }

    public static List<Pin> pins() {
        var manager = getInstance();
        synchronized (manager) {
            var groups = manager.runtimeConfig.prefixGroupMap();
            var pins = new ArrayList<Pin>();
            for (var entry : manager.signCache.values()) {
                var rep = SignTransitionResolver.computeRepresentation(entry, groups);
                if (rep != null && rep.group().type() == com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroupType.POI)
                    pins.add(new Pin(entry.key(), rep.group().layerId(), rep.group().name(), rep.label(), rep.detail()));
            }
            return pins;
        }
    }

    public static void start() {
        getInstance();
    }

    public static SignLinesParseResult preview(String[] lines) {
        return getInstance().runtimeConfig.parser().parse(lines);
    }

    public static SignEntry find(SignEntryKey key) {
        return getInstance().signCache.get(key);
    }

    // Re-evaluate pins loaded before the background icon publication completed.
    // Read each live entry under the normal edit lock so a removed sign cannot be resurrected.
    static void refreshIcons() {
        var current = instance;
        if (current == null) return;
        for (var key : current.signCache.keySet()) {
            if (Thread.currentThread().isInterrupted() || instance != current) return;
            current.refreshIcon(key);
        }
        changes.incrementAndGet();
    }

    private synchronized void refreshIcon(SignEntryKey key) {
        var entry = signCache.get(key);
        if (entry == null) return;
        var side = entry.frontText().prefix() != null ? entry.frontText() : entry.backText();
        if (side.icon() == null) return;
        var config = runtimeConfig;
        var rep = SignTransitionResolver.computeRepresentation(entry, config.prefixGroupMap());
        if (rep != null) dispatchTransition(this::getAllSigns, key, rep, rep, config.actionFactory(),
                true, config.prefixGroupMap());
    }

    public static void stop() {
        var current = instance;
        if (current != null) current.shutdown();
        instance = null;
    }

    public static List<SignEntryKey> getKeysInChunk(String parentMap, int chunkX, int chunkZ) {
        return getInstance().chunkIndex.keysInChunk(parentMap, chunkX, chunkZ);
    }

    private record RuntimeConfig(
            Map<String, MarkerGroup> prefixGroupMap, ActionFactory actionFactory, SignLinesParser parser, BMSMConfigV2 settings) {
    }

    private final BlueMapAPIConnector blueMapAPIConnector;
    private final ConcurrentMap<SignEntryKey, SignEntry> signCache = new ConcurrentHashMap<>();
    private final SignChunkIndex chunkIndex = new SignChunkIndex();
    private volatile RuntimeConfig runtimeConfig;
    private MarkerRules rules = new MarkerRules();

    public static void reloadGroups() {
        getInstance().reset();
    }

    public static BMSMConfigV2 activeConfig() { return getInstance().runtimeConfig.settings(); }

    public static String authorize(SignEntry candidate, String actor, java.util.function.Predicate<String> allowed) {
        return getInstance().reserve(candidate, actor, allowed);
    }

    private synchronized String reserve(SignEntry candidate, String actor, java.util.function.Predicate<String> allowed) {
        var config = runtimeConfig;
        var parser = config.parser();
        var front = parser.parse(candidate.frontRawLines());
        var back = parser.parse(candidate.backRawLines());
        if (front.prefix() != null && back.prefix() != null && !front.prefix().equals(back.prefix()))
            return "Use the same marker tag on both sides or put the second marker on a different sign.";
        if ((front.prefix() != null || back.prefix() != null)
                && (parser.reserved(candidate.frontRawLines()) || parser.reserved(candidate.backRawLines())))
            return "Keep reserved tags and map markers on separate signs.";
        var proposed = reparseFromRawLines(candidate, parser);
        return rules.reserve(candidate.key(), actor, MarkerRules.slot(proposed, config.prefixGroupMap()), allowed, config.settings());
    }

    public static void releaseReservation(SignEntryKey key) {
        var current = getInstance();
        synchronized (current) {
            current.rules.put(key, MarkerRules.slot(current.signCache.get(key), current.runtimeConfig.prefixGroupMap()));
        }
    }

    private SignManager() {
        runtimeConfig = buildRuntimeConfig();
        blueMapAPIConnector = new BlueMapAPIConnector();
        blueMapAPIConnector.addResetHandler(this);
    }

    private static RuntimeConfig buildRuntimeConfig() {
        var config = ConfigManager.get();
        var groups = config.getMarkerGroups();
        return new RuntimeConfig(
                buildPrefixGroupMap(groups),
                new ActionFactory(new MarkerSetIdentifierCollection()),
                new SignLinesParser(Arrays.asList(groups), config.dynamicCategories(), config.itemIcons(), config.reservedCategories()), config);
    }

    private static Map<String, MarkerGroup> buildPrefixGroupMap(MarkerGroup[] groups) {
        Map<String, MarkerGroup> result = new TreeMap<>();
        for (var group : groups) {
            if (result.containsKey(group.prefix())) {
                LOGGER.warn("Duplicate marker group prefix found: {}", group.prefix());
                continue;
            }

            result.put(group.prefix(), group);
        }
        return result;
    }

    private List<SignEntry> getAllSigns() {
        return new ArrayList<>(signCache.values());
    }

    private void shutdown() {
        blueMapAPIConnector.shutdown();
    }

    private synchronized void addOrUpdateSign(SignEntry signEntry) {
        var config = runtimeConfig;
        var prefixGroupMap = config.prefixGroupMap();
        var actionFactory = config.actionFactory();

        // Reparse against the currently-loaded config before computing newRep. This matters most at
        // startup: SignProvider.loadSigns replays every persisted V5 entry through this same method, and
        // its cached parsed text reflects whatever config was active when it was last saved, not the
        // config active on this boot. Without reparsing here, an entry whose prefix was edited while the
        // server was stopped would compute newRep as null from the stale cached parse and get discarded
        // before its raw text is ever checked against the new config - orphaning its marker on restart
        // instead of self-healing. See agent-context/plans/stale-prefix-orphaned-signs-fix.md.
        var key = signEntry.key();
        var existing = signCache.get(key);
        if (existing != null && signEntry.instanceId() == null && existing.instanceId() == null) {
            var actor = PlayerIds.UNKNOWN.equals(signEntry.playerId()) ? existing.playerId() : signEntry.playerId();
            signEntry = signEntry.identity(actor, existing.createdAtMillis(), null);
        }
        var mergedEntry = safeReparseFromRawLines(signEntry, config.parser());
        var oldRep = SignTransitionResolver.computeRepresentation(existing, prefixGroupMap);
        var newRep = SignTransitionResolver.computeRepresentation(mergedEntry, prefixGroupMap);

        // Reconciliation must retain unchanged raw text even while a group is disabled.
        // A later BlueMap reload may bring that group back without any sign edit.
        rules.put(key, MarkerRules.slot(mergedEntry, prefixGroupMap));
        if (mergedEntry.equals(existing)) return;

        if (newRep == null) {
            if (existing != null) {
                signCache.remove(key);
                chunkIndex.remove(key);
            }
        } else {
            signCache.put(key, mergedEntry);
            if (existing == null) {
                chunkIndex.add(key);
            }
        }

        changes.incrementAndGet();
        dispatchTransition(this::getAllSigns, key, oldRep, newRep, actionFactory, false, prefixGroupMap);
    }

    private synchronized void removeByKey(SignEntryKey key) {
        rules.put(key, null);
        var removed = signCache.remove(key);
        if (removed != null) changes.incrementAndGet();

        if (removed == null) {
            LOGGER.debug("No sign found for key: {}", key);
            return;
        }

        chunkIndex.remove(key);

        var config = runtimeConfig;
        var oldRep = SignTransitionResolver.computeRepresentation(removed, config.prefixGroupMap());
        dispatchTransition(this::getAllSigns, key, oldRep, null, config.actionFactory(), false, config.prefixGroupMap());
    }

    // Both call sites (live sign edits/removals from the mixins, and the reload loop below) run on their
    // own thread with no caller-side try/catch: a mixin injection or the CHUNK_LOAD handler propagating an
    // uncaught exception straight into live Minecraft server code would violate this mod's "never crash the
    // server" rule (AGENTS.md), so failures computing/dispatching a single sign's transition are caught,
    // logged, and skipped rather than allowed to escape.
    private void dispatchTransition(
            Supplier<List<SignEntry>> allSignsSupplier,
            SignEntryKey key,
            SignTransitionResolver.Representation oldRep,
            SignTransitionResolver.Representation newRep,
            ActionFactory actionFactory,
            boolean isReload,
            Map<String, MarkerGroup> currentPrefixGroupMap) {
        try {
            var action = SignTransitionResolver.computeTransitionAction(allSignsSupplier, key, oldRep, newRep, actionFactory, isReload, currentPrefixGroupMap);
            if (action != null) {
                LOGGER.debug("Dispatching marker action for {}: {}", key, action);
                blueMapAPIConnector.dispatch(action);
            }
        } catch (Exception e) {
            LOGGER.error("Failed to compute/dispatch marker transition for {}; skipping.", key, e);
        }
    }

    @Override
    public void reset() {
        reloadConfig();
    }

    // Reparse as a batch, then read and enqueue each transition under the edit lock.
    // Serial dispatch alone cannot order a stale snapshot taken before a concurrent removal.
    private void reloadConfig() {
        LOGGER.info("Reloading marker group configuration...");

        RuntimeConfig newConfig;
        HashMap<SignEntryKey, SignTransitionResolver.Representation> oldReps;

        synchronized (this) {
            var oldPrefixGroupMap = runtimeConfig.prefixGroupMap();

            newConfig = buildRuntimeConfig();
            runtimeConfig = newConfig;
            blueMapAPIConnector.clearMarkerSetsCache();

            var allSigns = getAllSigns();

            // Phase 1: reparse every entry against the new config and land it in signCache before
            // dispatching anything. LINE transitions look up a line's current membership via the
            // allSignsSupplier passed to dispatchTransition below; if reparsing and dispatching were
            // interleaved in one pass, that supplier would see a different, partially-reparsed membership
            // set on each iteration, so two signs joining the same line under a prefix change could
            // enqueue conflicting intermediate transitions for the same line id - and since ReactiveQueue
            // gives no ordering guarantee between them, BlueMap could apply them out of order and leave
            // the line absent. Finishing every reparse first means every dispatch in phase 2 sees the
            // final, fully-reparsed membership set.
            rules = new MarkerRules();
            oldReps = new HashMap<>();
            for (SignEntry entry : allSigns) {
                oldReps.put(entry.key(), SignTransitionResolver.computeRepresentation(entry, oldPrefixGroupMap));

                // Self-heal a sign whose representation drifted from its cached parse (e.g. a REGEX
                // group's prefix text was edited) by reparsing from the raw sign text under the new
                // config, rather than trusting the stale cached SignLinesParseResult as an identity key -
                // see agent-context/plans/stale-prefix-orphaned-signs-fix.md. Entries with no raw text
                // (migrated pre-V5) fall back to today's behavior: diff the cached parse as-is.
                var reparsed = safeReparseFromRawLines(entry, newConfig.parser());
                rules.put(entry.key(), MarkerRules.slot(reparsed, newConfig.prefixGroupMap()));
                if (reparsed != entry) {
                    signCache.put(reparsed.key(), reparsed);
                }
            }
        }

        for (var keyAndOldRep : oldReps.entrySet()) {
            synchronized (this) {
                if (runtimeConfig != newConfig) return;
                var key = keyAndOldRep.getKey();
                var current = signCache.get(key);
                var newRep = SignTransitionResolver.computeRepresentation(current, newConfig.prefixGroupMap());
                dispatchTransition(this::getAllSigns, key, keyAndOldRep.getValue(), newRep,
                        newConfig.actionFactory(), true, newConfig.prefixGroupMap());
            }
        }
    }

    // A malformed persisted entry (e.g. a V5 raw-lines array with a null element - Gson accepts it,
    // SignLinesParser.trimLine() doesn't) must not abort reloadConfig()'s loop or addOrUpdateSign() for
    // every other sign. reparseFromRawLines runs outside dispatchTransition's per-entry try/catch (it has
    // to, since it mutates signCache ahead of dispatch), so it needs its own: log and keep the cached
    // parse rather than let one bad entry take down the whole reload/startup-load pass.
    private static SignEntry safeReparseFromRawLines(SignEntry entry, SignLinesParser parser) {
        try {
            return reparseFromRawLines(entry, parser);
        } catch (Exception e) {
            LOGGER.error("Failed to reparse sign {} from raw lines; keeping previous parse.", entry.key(), e);
            return entry;
        }
    }

    // Extracted as a static, game-type-free method so it's directly unit testable (SignManager itself
    // can't be - its constructor touches live BlueMapAPI static state, see AGENTS.md). Returns entry
    // unchanged (same reference) when raw text isn't available, so callers can cheaply detect a no-op.
    static SignEntry reparseFromRawLines(SignEntry entry, SignLinesParser parser) {
        if (entry.frontRawLines() == null || entry.backRawLines() == null) {
            return entry;
        }

        var freshFront = parser.parse(entry.frontRawLines());
        var freshBack = parser.parse(entry.backRawLines());
        if (parser.reserved(entry.frontRawLines()) || parser.reserved(entry.backRawLines())) {
            var empty = new SignLinesParseResult(null, "", "");
            return entry.withParsedText(empty, empty);
        }
        // Unknown editors cannot safely share a route. Keep each point isolated until claimed.
        String owner = entry.playerId();
        if (owner == null || !owner.matches("[0-9a-f-]{36}")) {
            owner = java.util.UUID.nameUUIDFromBytes(("unclaimed:" + entry.key())
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        }
        return entry.withParsedText(DynamicCategories.owned(freshFront, owner),
                DynamicCategories.owned(freshBack, owner));
    }
}
