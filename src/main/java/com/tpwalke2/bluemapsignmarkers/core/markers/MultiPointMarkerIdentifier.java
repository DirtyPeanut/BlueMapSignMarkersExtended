package com.tpwalke2.bluemapsignmarkers.core.markers;

// Unifies what used to be three near-identical records (LineMarkerIdentifier, ShapeMarkerIdentifier,
// ExtrudeMarkerIdentifier), differing only by a hardcoded id-prefix string in getId().
public record MultiPointMarkerIdentifier(String kind, String label, MarkerSetIdentifier parentSet) implements DispatchedMarkerIdentifier {
    public String getId() {
        var group = parentSet.markerGroup();
        if (!group.dynamic()) return kind + ":" + label;
        // An owner is part of private group identity, never part of the public map key.
        try {
            var input = (group.prefix() + ":" + label).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            var digest = java.security.MessageDigest.getInstance("SHA-256").digest(input);
            return kind + ":" + java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
