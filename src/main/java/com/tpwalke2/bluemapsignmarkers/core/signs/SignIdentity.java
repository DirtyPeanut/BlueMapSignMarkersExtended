package com.tpwalke2.bluemapsignmarkers.core.signs;

import java.util.UUID;

/** Private block metadata travels with the saved chunk, independently of plugin shutdown. */
public final class SignIdentity {
    private SignIdentity() {}

    public static String encode(SignEntry entry) {
        return entry.instanceId() + ":" + entry.createdAtMillis() + ":" + entry.playerId();
    }

    // A reserved tag on the other side or a disabled category can hide a valid marker.
    // Keep its metadata while the original tag remains on the block.
    public static boolean hasDynamicTag(SignEntry raw) {
        return tagged(raw.frontRawLines()) || tagged(raw.backRawLines());
    }

    private static final DynamicCategories ALL = new DynamicCategories(java.util.List.of());

    private static boolean tagged(String[] lines) {
        if (lines != null) for (String line : lines) {
            if (line != null && !line.isBlank()) return ALL.prefix(line.strip()) != null;
        }
        return false;
    }

    public static SignEntry resolve(SignEntry raw, SignEntry previous, String saved, boolean placed) {
        if (!placed && saved != null) {
            String[] fields = saved.split(":", -1);
            if (fields.length == 3) {
                try {
                    String id = UUID.fromString(fields[0]).toString();
                    long time = Long.parseLong(fields[1]);
                    String owner = fields[2].equals(PlayerIds.UNKNOWN) ? fields[2] : UUID.fromString(fields[2]).toString();
                    if (time >= 0) {
                        // Editing an unmarked reverse side must not reassign a dormant route.
                        var author = !PlayerIds.UNKNOWN.equals(owner)
                                ? owner : actor(raw, owner);
                        return raw.identity(author, time, id);
                    }
                } catch (IllegalArgumentException ignored) {
                    // Unreadable metadata cannot establish ownership.
                }
            }
        }
        if (!placed && saved == null && previous != null && previous.instanceId() == null) {
            String author = PlayerIds.UNKNOWN.equals(previous.playerId()) ? actor(raw, previous.playerId()) : previous.playerId();
            return raw.identity(author, previous.createdAtMillis(), UUID.randomUUID().toString());
        }
        // A missing token on a previously tagged block denotes a different sign at this position.
        return raw.identity(raw.playerId(), raw.createdAtMillis(), UUID.randomUUID().toString());
    }

    private static String actor(SignEntry raw, String fallback) {
        return PlayerIds.UNKNOWN.equals(raw.playerId()) ? fallback : raw.playerId();
    }
}
