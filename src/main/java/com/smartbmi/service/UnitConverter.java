package com.smartbmi.service;

import com.smartbmi.model.HeightUnit;
import com.smartbmi.model.WeightUnit;

/**
 * Pure unit conversion utility that normalizes user weight and height inputs
 * into SI units (kilograms and metres) prior to BMI computation.
 */
public final class UnitConverter {
    public static final double GRAMS_PER_KILOGRAM = 1000.0;
    public static final double KILOGRAMS_PER_POUND = 0.45359237;
    public static final double CENTIMETRES_PER_METRE = 100.0;
    public static final double METRES_PER_INCH = 0.0254;
    public static final double INCHES_PER_FOOT = 12.0;
    public static final double METRES_PER_FOOT = METRES_PER_INCH * INCHES_PER_FOOT;

    private UnitConverter() {
        // Utility class
    }

    /**
     * Converts a weight value in the given unit to kilograms.
     */
    public static double toKilograms(double value, WeightUnit unit) {
        if (unit == null) {
            throw new IllegalArgumentException("Weight unit must not be null.");
        }
        return switch (unit) {
            case KILOGRAMS -> value;
            case GRAMS -> value / GRAMS_PER_KILOGRAM;
            case POUNDS -> value * KILOGRAMS_PER_POUND;
        };
    }

    /**
     * Converts a height value (plus optional inches for ft/in mode) into metres.
     */
    public static double toMetres(double primaryValue, Double inchesValue, HeightUnit unit) {
        if (unit == null) {
            throw new IllegalArgumentException("Height unit must not be null.");
        }
        return switch (unit) {
            case METRES -> primaryValue;
            case CENTIMETRES -> primaryValue / CENTIMETRES_PER_METRE;
            case FEET -> primaryValue * METRES_PER_FOOT;
            case INCHES -> primaryValue * METRES_PER_INCH;
            case FEET_INCHES -> {
                double extraInches = inchesValue == null ? 0.0 : inchesValue;
                double totalInches = (primaryValue * INCHES_PER_FOOT) + extraInches;
                yield totalInches * METRES_PER_INCH;
            }
        };
    }

    /**
     * Converts kilograms into the target weight unit.
     */
    public static double fromKilograms(double kg, WeightUnit targetUnit) {
        if (targetUnit == null) {
            throw new IllegalArgumentException("Weight unit must not be null.");
        }
        return switch (targetUnit) {
            case KILOGRAMS -> kg;
            case GRAMS -> kg * GRAMS_PER_KILOGRAM;
            case POUNDS -> kg / KILOGRAMS_PER_POUND;
        };
    }

    /**
     * Converts metres into the target height unit (primary + optional inches for ft/in).
     */
    public static double[] fromMetres(double metres, HeightUnit targetUnit) {
        if (targetUnit == null) {
            throw new IllegalArgumentException("Height unit must not be null.");
        }
        return switch (targetUnit) {
            case METRES -> new double[]{round(metres, 2), 0.0};
            case CENTIMETRES -> new double[]{round(metres * CENTIMETRES_PER_METRE, 1), 0.0};
            case FEET -> new double[]{round(metres / METRES_PER_FOOT, 2), 0.0};
            case INCHES -> new double[]{round(metres / METRES_PER_INCH, 1), 0.0};
            case FEET_INCHES -> {
                double totalInches = metres / METRES_PER_INCH;
                int feet = (int) Math.floor(totalInches / INCHES_PER_FOOT);
                double inches = round(totalInches - (feet * INCHES_PER_FOOT), 1);
                if (inches >= INCHES_PER_FOOT) {
                    feet += 1;
                    inches = 0.0;
                }
                yield new double[]{feet, inches};
            }
        };
    }

    /**
     * Rounds a floating-point value to the specified number of decimal places.
     */
    public static double round(double value, int decimals) {
        double factor = Math.pow(10.0, decimals);
        return Math.round(value * factor) / factor;
    }
}
