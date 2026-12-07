package com.smartbmi.model;

import java.util.Locale;

/**
 * Biological sex options. Required for WHO BMI-for-age reference standards under age 20;
 * optional for adults aged 20 years and older.
 */
public enum Sex {
    FEMALE("female", "Female", 2),
    MALE("male", "Male", 1),
    NOT_SPECIFIED("unspecified", "Prefer not to say", 0);

    private final String code;
    private final String displayName;
    private final int whoSexCode;

    Sex(String code, String displayName, int whoSexCode) {
        this.code = code;
        this.displayName = displayName;
        this.whoSexCode = whoSexCode;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns the numeric sex code used in official WHO LMS tables (1 = male, 2 = female, 0 = unspecified).
     */
    public int getWhoSexCode() {
        return whoSexCode;
    }

    public boolean isBinaryWhoSex() {
        return whoSexCode == 1 || whoSexCode == 2;
    }

    public static Sex fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            return NOT_SPECIFIED;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "f", "female", "2" -> FEMALE;
            case "m", "male", "1" -> MALE;
            case "unspecified", "prefer_not_to_say", "none", "other", "0" -> NOT_SPECIFIED;
            default -> throw new IllegalArgumentException("Unsupported sex value: " + raw);
        };
    }
}
