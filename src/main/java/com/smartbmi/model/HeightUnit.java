package com.smartbmi.model;

import java.util.Locale;

/**
 * Supported input height units.
 */
public enum HeightUnit {
    CENTIMETRES("cm", "Centimetres (cm)"),
    METRES("m", "Metres (m)"),
    FEET_INCHES("ft_in", "Feet & Inches (ft/in)"),
    FEET("ft", "Feet (ft)"),
    INCHES("in", "Inches (in)");

    private final String code;
    private final String displayName;

    HeightUnit(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static HeightUnit fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Height unit is required.");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "cm", "centimetre", "centimetres", "centimeter", "centimeters" -> CENTIMETRES;
            case "m", "metre", "metres", "meter", "meters" -> METRES;
            case "ft_in", "ftin", "feet_inches" -> FEET_INCHES;
            case "ft", "foot", "feet" -> FEET;
            case "in", "inch", "inches" -> INCHES;
            default -> throw new IllegalArgumentException("Unsupported height unit: " + raw);
        };
    }
}
