package com.smartbmi.model;

import java.util.Locale;

/**
 * Supported input weight units.
 */
public enum WeightUnit {
    KILOGRAMS("kg", "Kilograms (kg)"),
    GRAMS("g", "Grams (g)"),
    POUNDS("lb", "Pounds (lb)");

    private final String code;
    private final String displayName;

    WeightUnit(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static WeightUnit fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Weight unit is required.");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "kg", "kilogram", "kilograms" -> KILOGRAMS;
            case "g", "gram", "grams" -> GRAMS;
            case "lb", "lbs", "pound", "pounds" -> POUNDS;
            default -> throw new IllegalArgumentException("Unsupported weight unit: " + raw);
        };
    }
}
