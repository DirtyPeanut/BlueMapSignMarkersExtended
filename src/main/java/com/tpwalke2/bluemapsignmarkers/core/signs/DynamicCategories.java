package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.core.markers.*;
import java.util.*;
import java.util.regex.Pattern;

final class DynamicCategories {
    private static final Pattern TAG = Pattern.compile(
            "(?i)\\[(pin|line|area|volume): *([a-z0-9][a-z0-9 -]{0,31})\\]");
    private static final Pattern KEY = Pattern.compile("@bmsm/(pin|line|area|volume)/(?:(?:[0-9a-f-]{36}|unknown)/)?([a-z0-9][a-z0-9 -]{0,31})");
    private final Set<String> reserved = new HashSet<>();

    DynamicCategories(List<String> reserved) {
        reserved.forEach(s -> this.reserved.add(normalize(s)));
    }

    private static String normalize(String value) {
        return value.strip().replaceAll(" +", " ").toLowerCase(Locale.ROOT);
    }

    boolean reserved(String line) {
        return line.startsWith("[") && line.endsWith("]") && line.length() > 2
                && reserved.contains(normalize(line.substring(1, line.length() - 1)));
    }

    String prefix(String text) {
        var match = TAG.matcher(text);
        if (!match.matches()) return null;
        var category = normalize(match.group(2));
        if (reserved.contains(category)) return null;
        return "@bmsm/" + normalize(match.group(1)) + "/" + category;
    }

    static SignLinesParseResult owned(SignLinesParseResult parsed, String playerId) {
        String prefix = parsed.prefix();
        if (prefix == null || !prefix.startsWith("@bmsm/") || prefix.startsWith("@bmsm/pin/")) return parsed;
        var owner = playerId != null && playerId.matches("[0-9a-f-]{36}") ? playerId : PlayerIds.UNKNOWN;
        int boundary = prefix.lastIndexOf('/') + 1;
        return new SignLinesParseResult(prefix.substring(0, boundary) + owner + "/" + prefix.substring(boundary),
                parsed.label(), parsed.detail(), parsed.icon());
    }

    static MarkerGroup resolve(String key) {
        if (key == null || !key.startsWith("@bmsm/")) return null;
        var match = KEY.matcher(key);
        if (!match.matches()) return null;
        var type = switch (match.group(1)) {
            case "line" -> MarkerGroupType.LINE;
            case "area" -> MarkerGroupType.SHAPE;
            case "volume" -> MarkerGroupType.EXTRUDE;
            default -> MarkerGroupType.POI;
        };
        var name = match.group(2);
        name = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        return new MarkerGroup(key, MarkerGroupMatchType.STARTS_WITH, type, name, null,
                0, 0, false, 0, 10000000, 3, "#2DACEAFF", "#2DACEA44", 0, true, true,
                List.of(), type != MarkerGroupType.POI);
    }
}
