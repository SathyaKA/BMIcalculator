package com.smartbmi.service;

import com.smartbmi.model.AgeGroup;
import com.smartbmi.model.BmiCategory;
import com.smartbmi.model.BmiRequest;
import com.smartbmi.model.BmiResult;
import com.smartbmi.model.WeightUnit;
import com.smartbmi.service.InputValidator.ValidatedInput;
import com.smartbmi.service.WhoBmiForAgeService.WhoAssessment;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Core domain service coordinating validation, SI normalization, adult BMI classification,
 * and WHO BMI-for-age evaluation for users under 20.
 */
public final class BmiCalculator {
    public static final double ADULT_UNDERWEIGHT_MAX = 18.5;
    public static final double ADULT_NORMAL_MAX = 25.0;
    public static final double ADULT_OVERWEIGHT_MAX = 30.0;

    public static final double ADULT_HEALTHY_BMI_MIN = 18.5;
    public static final double ADULT_HEALTHY_BMI_MAX = 24.9;

    public static final String EDUCATIONAL_DISCLAIMER =
            "BMI is a population-level screening measure, not a medical diagnosis. "
            + "It does not directly measure body fat percentage, muscle mass, bone density, or fat distribution. "
            + "Consult a qualified healthcare professional for individualized clinical assessment.";

    private final InputValidator validator;
    private final WhoBmiForAgeService whoService;

    public BmiCalculator(InputValidator validator, WhoBmiForAgeService whoService) {
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.whoService = Objects.requireNonNull(whoService, "whoService must not be null");
    }

    /**
     * Validates input, converts units to kg and m, computes BMI = weightKg / (heightM * heightM),
     * and applies either adult thresholds (20+) or WHO BMI-for-age standards (&lt; 20).
     */
    public BmiResult calculate(BmiRequest request) {
        ValidatedInput input = validator.validateAndNormalize(request);

        double weightKg = input.weightKg();
        double heightM = input.heightM();
        double bmiPrecise = weightKg / (heightM * heightM);
        double bmiRounded = UnitConverter.round(bmiPrecise, 1);

        String timestamp = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        if (input.ageYears() >= InputValidator.ADULT_AGE_THRESHOLD_YEARS) {
            return buildAdultResult(input, request.getWeightUnit(), weightKg, heightM, bmiPrecise, bmiRounded, timestamp);
        }
        return buildMinorResult(input, request.getWeightUnit(), weightKg, heightM, bmiPrecise, bmiRounded, timestamp);
    }

    private BmiResult buildAdultResult(
            ValidatedInput input,
            WeightUnit preferredUnit,
            double weightKg,
            double heightM,
            double bmiPrecise,
            double bmiRounded,
            String timestamp
    ) {
        BmiCategory category = classifyAdultBmi(bmiPrecise);
        double healthyMinKg = UnitConverter.round(ADULT_HEALTHY_BMI_MIN * heightM * heightM, 1);
        double healthyMaxKg = UnitConverter.round(ADULT_HEALTHY_BMI_MAX * heightM * heightM, 1);
        WeightUnit outUnit = preferredUnit == WeightUnit.POUNDS ? WeightUnit.POUNDS : WeightUnit.KILOGRAMS;
        double healthyMinPref = UnitConverter.round(UnitConverter.fromKilograms(healthyMinKg, outUnit), 1);
        double healthyMaxPref = UnitConverter.round(UnitConverter.fromKilograms(healthyMaxKg, outUnit), 1);
        double gaugeAngleDeg = computeGaugeAngleDeg(bmiRounded, 12.0, 40.0);

        String summary = String.format(
                "An adult BMI of %.1f kg/m² falls in the %s category. %s",
                bmiRounded,
                category.getLabel(),
                category.getDescription()
        );

        String methodology = "Adult classification (age 20+): Underweight (< 18.5), Normal (18.5 to < 25.0), "
                + "Overweight (25.0 to < 30.0), Obesity (≥ 30.0). Healthy reference BMI range: 18.5–24.9 kg/m².";

        return BmiResult.builder()
                .bmi(bmiRounded)
                .bmiPrecise(UnitConverter.round(bmiPrecise, 4))
                .normalizedWeightKg(UnitConverter.round(weightKg, 2))
                .normalizedHeightM(UnitConverter.round(heightM, 4))
                .normalizedHeightCm(UnitConverter.round(heightM * UnitConverter.CENTIMETRES_PER_METRE, 1))
                .ageYears(input.ageYears())
                .ageMonths(input.ageMonths())
                .totalAgeMonths(input.totalAgeMonths())
                .sex(input.sex())
                .ageGroup(AgeGroup.ADULT)
                .category(category)
                .summaryText(summary)
                .methodologyNote(methodology)
                .healthyBmiMin(ADULT_HEALTHY_BMI_MIN)
                .healthyBmiMax(ADULT_HEALTHY_BMI_MAX)
                .healthyWeightMinKg(healthyMinKg)
                .healthyWeightMaxKg(healthyMaxKg)
                .healthyWeightMinPreferred(healthyMinPref)
                .healthyWeightMaxPreferred(healthyMaxPref)
                .preferredWeightUnit(outUnit.getCode())
                .healthyRangeLabel("Healthy adult BMI range: 18.5–24.9 kg/m²")
                .gaugeAngleDeg(gaugeAngleDeg)
                .whoDataAvailable(false)
                .whoZScore(null)
                .whoPercentile(null)
                .whoStandardName(null)
                .whoCutoffsExplanation(null)
                .disclaimer(EDUCATIONAL_DISCLAIMER)
                .calculatedAt(timestamp)
                .build();
    }

    private BmiResult buildMinorResult(
            ValidatedInput input,
            WeightUnit preferredUnit,
            double weightKg,
            double heightM,
            double bmiPrecise,
            double bmiRounded,
            String timestamp
    ) {
        WhoAssessment who = whoService.assess(bmiPrecise, input.totalAgeMonths(), input.sex());

        Double healthyMinKg = null;
        Double healthyMaxKg = null;
        Double healthyMinPref = null;
        Double healthyMaxPref = null;
        WeightUnit outUnit = preferredUnit == WeightUnit.POUNDS ? WeightUnit.POUNDS : WeightUnit.KILOGRAMS;
        String healthyRangeLabel;
        if (who.dataAvailable() && who.healthyBmiMin() != null && who.healthyBmiMax() != null) {
            healthyMinKg = UnitConverter.round(who.healthyBmiMin() * heightM * heightM, 1);
            healthyMaxKg = UnitConverter.round(who.healthyBmiMax() * heightM * heightM, 1);
            healthyMinPref = UnitConverter.round(UnitConverter.fromKilograms(healthyMinKg, outUnit), 1);
            healthyMaxPref = UnitConverter.round(UnitConverter.fromKilograms(healthyMaxKg, outUnit), 1);
            healthyRangeLabel = String.format(
                    "WHO normal reference range (-2 SD to +1 SD) for this age & sex: %.1f–%.1f kg/m²",
                    who.healthyBmiMin(),
                    who.healthyBmiMax()
            );
        } else {
            healthyRangeLabel = "WHO BMI-for-age reference tables end at 19 years 0 months (228 months); adult cutoffs do not apply under age 20.";
        }
        double gaugeAngleDeg = (who.dataAvailable() && who.zScore() != null)
                ? computeGaugeAngleDeg(who.zScore(), -4.0, 4.0)
                : 0.0;

        String methodology = "Under age 20, adult BMI cutoffs do not apply because healthy body composition changes rapidly with growth and sex. "
                + "Classification uses " + who.standardName() + ".";

        return BmiResult.builder()
                .bmi(bmiRounded)
                .bmiPrecise(UnitConverter.round(bmiPrecise, 4))
                .normalizedWeightKg(UnitConverter.round(weightKg, 2))
                .normalizedHeightM(UnitConverter.round(heightM, 4))
                .normalizedHeightCm(UnitConverter.round(heightM * UnitConverter.CENTIMETRES_PER_METRE, 1))
                .ageYears(input.ageYears())
                .ageMonths(input.ageMonths())
                .totalAgeMonths(input.totalAgeMonths())
                .sex(input.sex())
                .ageGroup(who.ageGroup())
                .category(who.category())
                .summaryText(who.summaryText())
                .methodologyNote(methodology)
                .healthyBmiMin(who.healthyBmiMin())
                .healthyBmiMax(who.healthyBmiMax())
                .healthyWeightMinKg(healthyMinKg)
                .healthyWeightMaxKg(healthyMaxKg)
                .healthyWeightMinPreferred(healthyMinPref)
                .healthyWeightMaxPreferred(healthyMaxPref)
                .preferredWeightUnit(outUnit.getCode())
                .healthyRangeLabel(healthyRangeLabel)
                .gaugeAngleDeg(gaugeAngleDeg)
                .whoDataAvailable(who.dataAvailable())
                .whoZScore(who.zScore())
                .whoPercentile(who.percentile())
                .whoStandardName(who.standardName())
                .whoCutoffsExplanation(who.cutoffsExplanation())
                .disclaimer(EDUCATIONAL_DISCLAIMER)
                .calculatedAt(timestamp)
                .build();
    }

    /**
     * Maps a metric value onto the semicircular gauge CSS rotation range [-90.0, +90.0] degrees.
     */
    public static double computeGaugeAngleDeg(double value, double min, double max) {
        double clamped = Math.max(min, Math.min(max, value));
        double angleFromLeft = ((clamped - min) / (max - min)) * 180.0;
        return UnitConverter.round(angleFromLeft - 90.0, 2);
    }

    /**
     * Classifies adult BMI using standard WHO/CDC adult cutoffs.
     * Uses unrounded BMI for boundary comparisons (e.g., 18.499 is Underweight, 18.5 is Normal).
     */
    public static BmiCategory classifyAdultBmi(double bmi) {
        if (bmi < ADULT_UNDERWEIGHT_MAX) {
            return BmiCategory.UNDERWEIGHT;
        }
        if (bmi < ADULT_NORMAL_MAX) {
            return BmiCategory.NORMAL;
        }
        if (bmi < ADULT_OVERWEIGHT_MAX) {
            return BmiCategory.OVERWEIGHT;
        }
        return BmiCategory.OBESITY;
    }
}
