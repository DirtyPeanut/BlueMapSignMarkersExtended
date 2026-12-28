package com.tpwalke2.bluemapsignmarkers.core.signs;

import java.util.Arrays;
import java.util.Objects;

// frontRawLines/backRawLines are null (not empty arrays) when raw text isn't available - either a
// pre-V5 entry migrated without it, or (rarely) a sign side with zero messages. null is the sentinel
// SignManager.reloadConfig checks before attempting a reparse-from-source.
//
// frontDye/backDye hold the sign side's DyeColor enum name (e.g. "RED"), never null - "BLACK" is both
// vanilla's actual default for an undyed sign and the V6 migration backfill value, so ColorResolver can
// treat it as a plain string equality check for "no player color chosen" with no null-handling.
public record SignEntry(
        SignEntryKey key,
        String playerId,
        SignLinesParseResult frontText,
        SignLinesParseResult backText,
        long createdAtMillis,
        String[] frontRawLines,
        String[] backRawLines,
        String frontDye,
        String backDye,
        String instanceId) {

    // Pre-token region files and Fabric imports have no instance ID.
    public SignEntry(SignEntryKey key, String playerId, SignLinesParseResult frontText,
                     SignLinesParseResult backText, long createdAtMillis, String[] frontRawLines,
                     String[] backRawLines, String frontDye, String backDye) {
        this(key, playerId, frontText, backText, createdAtMillis, frontRawLines, backRawLines,
                frontDye, backDye, null);
    }

    public SignEntry identity(String actor, long created, String token) {
        return new SignEntry(key, actor, frontText, backText, created, frontRawLines, backRawLines,
                frontDye, backDye, token);
    }

    public SignEntry withKey(SignEntryKey key) {
        return new SignEntry(key, playerId, frontText, backText, createdAtMillis, frontRawLines, backRawLines, frontDye, backDye, instanceId);
    }

    public SignEntry withParsedText(SignLinesParseResult frontText, SignLinesParseResult backText) {
        return new SignEntry(key, playerId, frontText, backText, createdAtMillis, frontRawLines, backRawLines, frontDye, backDye, instanceId);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SignEntry signEntry)) return false;

        return Objects.equals(key, signEntry.key)
                && Objects.equals(playerId, signEntry.playerId)
                && Objects.equals(instanceId, signEntry.instanceId)
                && Objects.equals(frontText, signEntry.frontText)
                && Objects.equals(backText, signEntry.backText)
                && createdAtMillis == signEntry.createdAtMillis
                && Arrays.equals(frontRawLines, signEntry.frontRawLines)
                && Arrays.equals(backRawLines, signEntry.backRawLines)
                && Objects.equals(frontDye, signEntry.frontDye)
                && Objects.equals(backDye, signEntry.backDye);
    }

    @Override
    public int hashCode() {
        var result = Objects.hash(key, instanceId, playerId, frontText, backText, createdAtMillis, frontDye, backDye);
        result = 31 * result + Arrays.hashCode(frontRawLines);
        result = 31 * result + Arrays.hashCode(backRawLines);
        return result;
    }

    @Override
    public String toString() {
        return "SignEntry{" +
                "key=" + key +
                ", playerId='" + playerId + "'" +
                ", frontText=" + frontText +
                ", backText=" + backText +
                ", createdAtMillis=" + createdAtMillis +
                ", frontRawLines=" + Arrays.toString(frontRawLines) +
                ", backRawLines=" + Arrays.toString(backRawLines) +
                ", frontDye='" + frontDye + "'" +
                ", backDye='" + backDye + "'" +
                '}';
    }
}
