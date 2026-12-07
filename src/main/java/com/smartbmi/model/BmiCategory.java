package com.smartbmi.model;

/**
 * Represents adult BMI categories and WHO BMI-for-age z-score categories.
 * Every constant carries a semantic color token and concise educational summary.
 */
public enum BmiCategory {
    UNDERWEIGHT(
            "UNDERWEIGHT",
            "Underweight",
            "info",
            "BMI is below 18.5 kg/m², which is below the standard adult reference range (18.5–24.9)."
    ),
    NORMAL(
            "NORMAL",
            "Normal Weight",
            "normal",
            "BMI falls within the standard healthy adult reference range (18.5–24.9 kg/m²)."
    ),
    OVERWEIGHT(
            "OVERWEIGHT",
            "Overweight",
            "warning",
            "BMI is between 25.0 and 29.9 kg/m², above the standard healthy adult reference range."
    ),
    OBESITY(
            "OBESITY",
            "Obesity",
            "danger",
            "BMI is 30.0 kg/m² or above. Discuss body composition and metabolic health with a clinician."
    ),
    WHO_SEVERE_THINNESS(
            "WHO_SEVERE_THINNESS",
            "Severe Thinness",
            "info-strong",
            "WHO BMI-for-age z-score is below -3 SD for age and sex. Clinical growth assessment is recommended."
    ),
    WHO_THINNESS(
            "WHO_THINNESS",
            "Thinness",
            "info",
            "WHO BMI-for-age z-score is between -3 SD and -2 SD for age and sex."
    ),
    WHO_NORMAL(
            "WHO_NORMAL",
            "Normal (Healthy Growth)",
            "normal",
            "WHO BMI-for-age z-score is within the healthy -2 SD to +1 SD reference band for age and sex."
    ),
    WHO_RISK_OF_OVERWEIGHT(
            "WHO_RISK_OF_OVERWEIGHT",
            "Possible Risk of Overweight",
            "caution",
            "WHO 0–5 years BMI-for-age z-score is above +1 SD up to +2 SD. Monitor growth velocity and feeding trends."
    ),
    WHO_OVERWEIGHT(
            "WHO_OVERWEIGHT",
            "Overweight",
            "warning",
            "WHO BMI-for-age z-score falls in the overweight band for age and sex."
    ),
    WHO_OBESITY(
            "WHO_OBESITY",
            "Obesity",
            "danger",
            "WHO BMI-for-age z-score falls in the obesity band for age and sex."
    ),
    WHO_INTERPRETATION_UNAVAILABLE(
            "WHO_INTERPRETATION_UNAVAILABLE",
            "WHO Reference Range Exceeded",
            "neutral",
            "WHO 2007 BMI-for-age tables cover 60–228 months (5–19 years 0 months), while adult rules begin at age 20. No category is fabricated for 19y 1m – 19y 11m."
    );

    private final String code;
    private final String label;
    private final String colorKey;
    private final String description;

    BmiCategory(String code, String label, String colorKey, String description) {
        this.code = code;
        this.label = label;
        this.colorKey = colorKey;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public String getColorKey() {
        return colorKey;
    }

    public String getDescription() {
        return description;
    }
}
