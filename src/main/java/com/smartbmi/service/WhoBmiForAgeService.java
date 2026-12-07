package com.smartbmi.service;

import com.smartbmi.model.AgeGroup;
import com.smartbmi.model.BmiCategory;
import com.smartbmi.model.Sex;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Evaluates BMI-for-age for children and adolescents under age 20 using official
 * World Health Organization (WHO) LMS reference datasets:
 * <ul>
 *   <li>0–59 months (0–1826 days): WHO Child Growth Standards ({@code bmianthro.txt})</li>
 *   <li>60–228 months (5–19 years): WHO Reference 2007 ({@code bfawho2007.txt})</li>
 * </ul>
 * Implements WHO's restricted/adjusted LMS z-score formula for |z| &gt; 3, standard normal
 * percentile conversion, and age/sex-specific classification cutoffs.
 */
public final class WhoBmiForAgeService {
    public static final double DAYS_PER_MONTH = 30.4375;
    public static final int CHILD_5_TO_19_MIN_MONTHS = 60;
    public static final int WHO_MAX_MONTHS = 228;

    private static final String RESOURCE_UNDER_5 = "/who/bmianthro.txt";
    private static final String RESOURCE_5_TO_19 = "/who/bfawho2007.txt";
    private static final Path FALLBACK_UNDER_5 = Path.of("src", "main", "resources", "who", "bmianthro.txt");
    private static final Path FALLBACK_5_TO_19 = Path.of("src", "main", "resources", "who", "bfawho2007.txt");

    /**
     * LMS tuple: Lambda (skewness), Mu (median), Sigma (coefficient of variation).
     */
    public record LmsEntry(double l, double m, double s) {}

    /**
     * Result of evaluating a minor (&lt; 20 years) against WHO BMI-for-age tables.
     */
    public record WhoAssessment(
            AgeGroup ageGroup,
            boolean dataAvailable,
            BmiCategory category,
            Double zScore,
            Double percentile,
            Double healthyBmiMin,
            Double healthyBmiMax,
            String standardName,
            String summaryText,
            String cutoffsExplanation
    ) {}

    private final Map<Integer, Map<Integer, LmsEntry>> under5DailyBySex;
    private final Map<Integer, Map<Integer, LmsEntry>> fiveTo19MonthlyBySex;

    public WhoBmiForAgeService() {
        this.under5DailyBySex = loadLmsTable(RESOURCE_UNDER_5, FALLBACK_UNDER_5);
        this.fiveTo19MonthlyBySex = loadLmsTable(RESOURCE_5_TO_19, FALLBACK_5_TO_19);
    }

    /**
     * Assesses BMI-for-age for a user under 20 years old.
     */
    public WhoAssessment assess(double bmiPrecise, int totalAgeMonths, Sex sex) {
        if (sex == null || !sex.isBinaryWhoSex()) {
            throw new IllegalArgumentException("WHO BMI-for-age evaluation requires male or female sex.");
        }
        int whoSex = sex.getWhoSexCode();

        if (totalAgeMonths < CHILD_5_TO_19_MIN_MONTHS) {
            return assessUnderFive(bmiPrecise, totalAgeMonths, whoSex, sex);
        }
        if (totalAgeMonths <= WHO_MAX_MONTHS) {
            return assessFiveToNineteen(bmiPrecise, totalAgeMonths, whoSex, sex);
        }

        // Ages 229..239 months (19y 1m – 19y 11m): WHO 2007 tables stop at 228 months (19y 0m).
        // Per transparency requirement, never fabricate or extrapolate WHO cutoffs or apply adult thresholds.
        return new WhoAssessment(
                AgeGroup.ADOLESCENT_19_GAP,
                false,
                BmiCategory.WHO_INTERPRETATION_UNAVAILABLE,
                null,
                null,
                null,
                null,
                "WHO Reference 2007 (upper limit: 228 months / 19 years 0 months)",
                String.format(
                        "Calculated BMI is %.1f kg/m². Official WHO BMI-for-age LMS tables end at 228 months (19 years 0 months), while adult thresholds start at 20 years. No category or percentile is fabricated for 19y 1m – 19y 11m.",
                        bmiPrecise
                ),
                "WHO 2007 growth reference tables cover 60–228 months (5–19 years 0 months). Consult a healthcare professional for individual assessment between 19y 1m and 19y 11m."
        );
    }

    private WhoAssessment assessUnderFive(double bmiPrecise, int totalAgeMonths, int whoSex, Sex sex) {
        int ageInDays = (int) Math.floor((totalAgeMonths * DAYS_PER_MONTH) + 0.5);
        Map<Integer, LmsEntry> sexTable = under5DailyBySex.get(whoSex);
        LmsEntry lms = sexTable == null ? null : sexTable.get(ageInDays);
        if (lms == null) {
            return unavailableAssessment(AgeGroup.CHILD_0_TO_5, "WHO Child Growth Standards (0–5 years)");
        }

        double zRaw = computeAdjustedZScore(bmiPrecise, lms.l(), lms.m(), lms.s());
        double zRounded = UnitConverter.round(zRaw, 2);
        double percentile = UnitConverter.round(zScoreToPercentile(zRaw), 1);

        BmiCategory category = classifyUnderFive(zRounded);
        double healthyMinBmi = UnitConverter.round(bmiForZScore(-2.0, lms.l(), lms.m(), lms.s()), 1);
        double healthyMaxBmi = UnitConverter.round(bmiForZScore(1.0, lms.l(), lms.m(), lms.s()), 1);

        String summary = String.format(
                "For a %s aged %s, BMI %.1f kg/m² corresponds to a WHO z-score of %+.2f SD (%.1fth percentile): %s.",
                sex.getDisplayName().toLowerCase(),
                formatAge(totalAgeMonths),
                bmiPrecise,
                zRounded,
                percentile,
                category.getLabel()
        );

        String cutoffs = "WHO 0–5 years BMI-for-age SD cutoffs: < -3 SD Severe Thinness/Wasted; -3 to < -2 SD Thinness/Wasted; -2 to +1 SD Normal; > +1 to +2 SD Possible Risk of Overweight; > +2 to +3 SD Overweight; > +3 SD Obese. Note: WHO also uses weight-for-length/height for clinical screening under age 5.";

        return new WhoAssessment(
                AgeGroup.CHILD_0_TO_5,
                true,
                category,
                zRounded,
                percentile,
                healthyMinBmi,
                healthyMaxBmi,
                "WHO Child Growth Standards (0–5 years, LMS)",
                summary,
                cutoffs
        );
    }

    private WhoAssessment assessFiveToNineteen(double bmiPrecise, int totalAgeMonths, int whoSex, Sex sex) {
        Map<Integer, LmsEntry> sexTable = fiveTo19MonthlyBySex.get(whoSex);
        LmsEntry lms = sexTable == null ? null : sexTable.get(totalAgeMonths);
        if (lms == null) {
            return unavailableAssessment(AgeGroup.CHILD_5_TO_19, "WHO Reference 2007 (5–19 years)");
        }

        double zRaw = computeAdjustedZScore(bmiPrecise, lms.l(), lms.m(), lms.s());
        double zRounded = UnitConverter.round(zRaw, 2);
        double percentile = UnitConverter.round(zScoreToPercentile(zRaw), 1);

        BmiCategory category = classifyFiveToNineteen(zRounded);
        double healthyMinBmi = UnitConverter.round(bmiForZScore(-2.0, lms.l(), lms.m(), lms.s()), 1);
        double healthyMaxBmi = UnitConverter.round(bmiForZScore(1.0, lms.l(), lms.m(), lms.s()), 1);

        String summary = String.format(
                "For a %s aged %s, BMI %.1f kg/m² corresponds to a WHO 2007 z-score of %+.2f SD (%.1fth percentile): %s.",
                sex.getDisplayName().toLowerCase(),
                formatAge(totalAgeMonths),
                bmiPrecise,
                zRounded,
                percentile,
                category.getLabel()
        );

        String cutoffs = "WHO 5–19 years BMI-for-age SD cutoffs: < -3 SD Severe Thinness; -3 to < -2 SD Thinness; -2 to +1 SD Normal; > +1 to +2 SD Overweight (≈ adult BMI 25 at 19y); > +2 SD Obesity (≈ adult BMI 30 at 19y).";

        return new WhoAssessment(
                AgeGroup.CHILD_5_TO_19,
                true,
                category,
                zRounded,
                percentile,
                healthyMinBmi,
                healthyMaxBmi,
                "WHO Reference 2007 (5–19 years, LMS)",
                summary,
                cutoffs
        );
    }

    /**
     * WHO restricted/adjusted LMS z-score calculation matching WHO anthro / anthroplus.
     */
    public static double computeAdjustedZScore(double y, double l, double m, double s) {
        double z;
        if (Math.abs(l) < 1e-9) {
            z = Math.log(y / m) / s;
        } else {
            z = (Math.pow(y / m, l) - 1.0) / (s * l);
        }

        if (z > 3.0) {
            double sd3Pos = bmiForZScore(3.0, l, m, s);
            double sd2Pos = bmiForZScore(2.0, l, m, s);
            double sd23Pos = sd3Pos - sd2Pos;
            return 3.0 + ((y - sd3Pos) / sd23Pos);
        }
        if (z < -3.0) {
            double sd3Neg = bmiForZScore(-3.0, l, m, s);
            double sd2Neg = bmiForZScore(-2.0, l, m, s);
            double sd23Neg = sd2Neg - sd3Neg;
            return -3.0 + ((y - sd3Neg) / sd23Neg);
        }
        return z;
    }

    /**
     * Inverse LMS transformation: returns the BMI corresponding to a given z-score within [-3, +3].
     */
    public static double bmiForZScore(double z, double l, double m, double s) {
        if (Math.abs(l) < 1e-9) {
            return m * Math.exp(s * z);
        }
        return m * Math.pow(1.0 + (l * s * z), 1.0 / l);
    }

    /**
     * Standard normal cumulative distribution function expressed as a percentile in [0.0, 100.0].
     */
    public static double zScoreToPercentile(double z) {
        double cdf = 0.5 * (1.0 + erf(z / Math.sqrt(2.0)));
        return Math.max(0.0, Math.min(100.0, cdf * 100.0));
    }

    /**
     * High-accuracy Abramowitz &amp; Stegun 7.1.26 approximation for erf(x) (max error &lt; 1.5e-7).
     */
    private static double erf(double x) {
        double sign = x < 0 ? -1.0 : 1.0;
        double ax = Math.abs(x);
        double t = 1.0 / (1.0 + 0.3275911 * ax);
        double poly = (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t;
        double y = 1.0 - poly * Math.exp(-ax * ax);
        return sign * y;
    }

    private static BmiCategory classifyUnderFive(double z) {
        if (z < -3.0) {
            return BmiCategory.WHO_SEVERE_THINNESS;
        }
        if (z < -2.0) {
            return BmiCategory.WHO_THINNESS;
        }
        if (z <= 1.0) {
            return BmiCategory.WHO_NORMAL;
        }
        if (z <= 2.0) {
            return BmiCategory.WHO_RISK_OF_OVERWEIGHT;
        }
        if (z <= 3.0) {
            return BmiCategory.WHO_OVERWEIGHT;
        }
        return BmiCategory.WHO_OBESITY;
    }

    private static BmiCategory classifyFiveToNineteen(double z) {
        if (z < -3.0) {
            return BmiCategory.WHO_SEVERE_THINNESS;
        }
        if (z < -2.0) {
            return BmiCategory.WHO_THINNESS;
        }
        if (z <= 1.0) {
            return BmiCategory.WHO_NORMAL;
        }
        if (z <= 2.0) {
            return BmiCategory.WHO_OVERWEIGHT;
        }
        return BmiCategory.WHO_OBESITY;
    }

    private static WhoAssessment unavailableAssessment(AgeGroup ageGroup, String standardName) {
        return new WhoAssessment(
                ageGroup,
                false,
                BmiCategory.WHO_INTERPRETATION_UNAVAILABLE,
                null,
                null,
                null,
                null,
                standardName,
                "Verified WHO reference entry for this exact age and sex could not be loaded. No classification was fabricated.",
                "Child and adolescent BMI must be interpreted using verified WHO age-and-sex LMS tables."
        );
    }

    private static String formatAge(int totalMonths) {
        int years = totalMonths / 12;
        int months = totalMonths % 12;
        if (years == 0) {
            return months + (months == 1 ? " month" : " months");
        }
        if (months == 0) {
            return years + (years == 1 ? " year" : " years");
        }
        return years + (years == 1 ? " year " : " years ") + months + (months == 1 ? " month" : " months");
    }

    private static Map<Integer, Map<Integer, LmsEntry>> loadLmsTable(String classpathPath, Path fallbackPath) {
        Map<Integer, Map<Integer, LmsEntry>> table = new HashMap<>();
        try (InputStream stream = openResourceStream(classpathPath, fallbackPath);
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            if (header == null) {
                throw new IllegalStateException("WHO LMS table is empty: " + classpathPath);
            }
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.trim().split("\\s+");
                if (parts.length < 5) {
                    continue;
                }
                int sex = Integer.parseInt(parts[0]);
                int age = Integer.parseInt(parts[1]);
                double l = Double.parseDouble(parts[2]);
                double m = Double.parseDouble(parts[3]);
                double s = Double.parseDouble(parts[4]);
                table.computeIfAbsent(sex, ignored -> new HashMap<>()).put(age, new LmsEntry(l, m, s));
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load WHO LMS reference table: " + classpathPath, ex);
        }
        return table;
    }

    private static InputStream openResourceStream(String classpathPath, Path fallbackPath) throws IOException {
        InputStream resourceStream = WhoBmiForAgeService.class.getResourceAsStream(classpathPath);
        if (resourceStream != null) {
            return resourceStream;
        }
        if (Files.exists(fallbackPath)) {
            return Files.newInputStream(fallbackPath);
        }
        throw new IOException("WHO reference dataset not found on classpath (" + classpathPath + ") or disk (" + fallbackPath + ").");
    }

    /**
     * Exposes loaded table counts for diagnostics and automated tests.
     */
    public int getUnder5EntryCount() {
        return under5DailyBySex.values().stream().mapToInt(Map::size).sum();
    }

    public int getFiveTo19EntryCount() {
        return fiveTo19MonthlyBySex.values().stream().mapToInt(Map::size).sum();
    }
}
