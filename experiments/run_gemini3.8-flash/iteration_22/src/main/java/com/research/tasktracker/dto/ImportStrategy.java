package com.research.tasktracker.dto;

public enum ImportStrategy {
    SKIP,
    OVERWRITE,
    DUPLICATE;

    public static ImportStrategy fromString(String val) {
        if (val == null || val.trim().isEmpty()) {
            return SKIP;
        }
        String clean = val.trim().toUpperCase();
        if ("OVERWRITE".equals(clean)) {
            return OVERWRITE;
        }
        if ("DUPLICATE".equals(clean) || "COPY".equals(clean)) {
            return DUPLICATE;
        }
        return SKIP;
    }
}
