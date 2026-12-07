package com.smartbmi.service;

import com.smartbmi.model.BmiRequest;
import com.smartbmi.model.HeightUnit;
import com.smartbmi.model.Sex;
import com.smartbmi.model.ValidationException;
import com.smartbmi.model.WeightUnit;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Validates raw BMI requests against domain, clinical plausibility, and WHO input rules.
 */
public final class InputValidator {
    public static final int MIN_AGE_YEARS = 0;
    public static final int MAX_AGE_YEARS = 120;
    public static final int ADULT_AGE_THRESHOLD_YEARS = 20;

    public static final double MIN_WEIGHT_KG = 1.0;
    public static final double MAX_WEIGHT_KG = 500.0;
    public static final double MIN_HEIGHT_M = 0.30;
    public static final double MAX_HEIGHT_M = 2.75;

    /**
     * Immutable normalized values produced after validation succeeds.
     */
    public record ValidatedInput(
            int ageYears,
            int ageMonths,
            int totalAgeMonths,
            Sex sex,
            double weightKg,
            double heightM
    ) {}

    public ValidatedInput validateAndNormalize(BmiRequest request) {
        if (request == null) {
            throw new ValidationException("Request body must not be empty.", Map.of("request", "Please enter your measurements."));
        }

        Map<String, String> errors = new LinkedHashMap<>();

        Integer ageYearsRaw = request.getAgeYears();
        Integer ageMonthsRaw = request.getAgeMonths() == null ? 0 : request.getAgeMonths();

        int ageYears = 0;
        int ageMonths = 0;
        boolean ageValid = true;

        if (ageYearsRaw == null) {
            errors.put("ageYears", "Please enter age in years (0 to 120).");
            ageValid = false;
        } else if (ageYearsRaw < MIN_AGE_YEARS || ageYearsRaw > MAX_AGE_YEARS) {
            errors.put("ageYears", "Age in years must be between 0 and 120.");
            ageValid = false;
        } else {
            ageYears = ageYearsRaw;
        }

        if (ageMonthsRaw < 0 || ageMonthsRaw > 11) {
            errors.put("ageMonths", "Additional months must be between 0 and 11.");
            ageValid = false;
        } else {
            ageMonths = ageMonthsRaw;
        }

        if (ageValid && ageYears == MAX_AGE_YEARS && ageMonths > 0) {
            errors.put("ageMonths", "Maximum supported age is 120 years 0 months.");
            ageValid = false;
        }

        Sex sex = request.getSex() == null ? Sex.NOT_SPECIFIED : request.getSex();
        if (ageValid && ageYears < ADULT_AGE_THRESHOLD_YEARS && !sex.isBinaryWhoSex()) {
            errors.put("sex", "Biological sex (Female or Male) is required for users under 20 so WHO age-and-sex BMI standards can be applied accurately.");
        }

        double weightKg = Double.NaN;
        WeightUnit weightUnit = request.getWeightUnit();
        Double weightRaw = request.getWeightValue();
        if (weightUnit == null) {
            errors.put("weightUnit", "Please choose a valid weight unit (kg, g, or lb).");
        } else if (weightRaw == null || !Double.isFinite(weightRaw)) {
            errors.put("weightValue", "Please enter a valid numeric weight.");
        } else if (weightRaw <= 0.0) {
            errors.put("weightValue", "Weight must be greater than zero.");
        } else {
            weightKg = UnitConverter.toKilograms(weightRaw, weightUnit);
            if (weightKg < MIN_WEIGHT_KG || weightKg > MAX_WEIGHT_KG) {
                errors.put("weightValue", String.format(
                        "Weight converts to %.2f kg, which is outside the realistic human range (1.0 kg – 500.0 kg).",
                        weightKg
                ));
            }
        }

        double heightM = Double.NaN;
        HeightUnit heightUnit = request.getHeightUnit();
        Double heightPrimary = request.getHeightPrimary();
        Double heightInches = request.getHeightInches();
        if (heightUnit == null) {
            errors.put("heightUnit", "Please choose a valid height unit (cm, m, ft/in, ft, or in).");
        } else if (heightUnit == HeightUnit.FEET_INCHES) {
            boolean primaryMissing = heightPrimary == null || !Double.isFinite(heightPrimary);
            double inchesVal = heightInches == null ? 0.0 : heightInches;
            if (primaryMissing) {
                errors.put("heightPrimary", "Please enter feet (e.g., 5 ft).");
            } else if (heightPrimary < 0.0) {
                errors.put("heightPrimary", "Feet cannot be negative.");
            } else if (!Double.isFinite(inchesVal) || inchesVal < 0.0 || inchesVal >= 12.0) {
                errors.put("heightInches", "Inches must be between 0 and 11.99.");
            } else if (heightPrimary == 0.0 && inchesVal == 0.0) {
                errors.put("heightPrimary", "Height must be greater than zero.");
            } else {
                heightM = UnitConverter.toMetres(heightPrimary, inchesVal, heightUnit);
                if (heightM < MIN_HEIGHT_M || heightM > MAX_HEIGHT_M) {
                    errors.put("heightPrimary", String.format(
                            "Height converts to %.2f m, which is outside the realistic human range (0.30 m – 2.75 m / 30 cm – 275 cm).",
                            heightM
                    ));
                }
            }
        } else {
            if (heightPrimary == null || !Double.isFinite(heightPrimary)) {
                errors.put("heightPrimary", "Please enter a valid numeric height.");
            } else if (heightPrimary <= 0.0) {
                errors.put("heightPrimary", "Height must be greater than zero.");
            } else {
                heightM = UnitConverter.toMetres(heightPrimary, null, heightUnit);
                if (heightM < MIN_HEIGHT_M || heightM > MAX_HEIGHT_M) {
                    errors.put("heightPrimary", String.format(
                            "Height converts to %.2f m, which is outside the realistic human range (0.30 m – 2.75 m / 30 cm – 275 cm).",
                            heightM
                    ));
                }
            }
        }

        if (!errors.isEmpty()) {
            String firstMessage = errors.values().iterator().next();
            throw new ValidationException(firstMessage, errors);
        }

        int totalAgeMonths = (ageYears * 12) + ageMonths;
        return new ValidatedInput(ageYears, ageMonths, totalAgeMonths, sex, weightKg, heightM);
    }
}
