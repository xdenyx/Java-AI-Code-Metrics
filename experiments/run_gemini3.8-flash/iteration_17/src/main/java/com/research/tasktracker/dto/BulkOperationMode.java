package com.research.tasktracker.dto;

public enum BulkOperationMode {
    TRANSACTIONAL,
    BEST_EFFORT;

    public static BulkOperationMode fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            return BEST_EFFORT;
        }
        String clean = value.trim().toUpperCase().replace("-", "_");
        if ("TRANSACTIONAL".equals(clean) || "ALL_OR_NOTHING".equals(clean) || "STRICT".equals(clean)) {
            return TRANSACTIONAL;
        }
        return BEST_EFFORT;
    }
}
