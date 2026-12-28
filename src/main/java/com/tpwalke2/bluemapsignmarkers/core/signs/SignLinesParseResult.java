package com.tpwalke2.bluemapsignmarkers.core.signs;

public record SignLinesParseResult(String prefix, String label, String detail, String icon) {
    public SignLinesParseResult(String prefix, String label, String detail) {
        this(prefix, label, detail, null);
    }
}
