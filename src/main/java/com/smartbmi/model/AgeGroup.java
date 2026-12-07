package com.smartbmi.model;

/**
 * Identifies which clinical reference framework applies to the user's age.
 */
public enum AgeGroup {
    /** Ages 20 years and older: standard adult BMI thresholds apply. */
    ADULT("ADULT", "Adult (20+ years)"),
    /** Ages 5 to 19 years (60 to 228 months): WHO Reference 2007 BMI-for-age applies. */
    CHILD_5_TO_19("CHILD_5_TO_19", "Child & Adolescent (5–19 years, WHO 2007)"),
    /** Ages 0 to under 5 years (0 to 59 months): WHO Child Growth Standards apply. */
    CHILD_0_TO_5("CHILD_0_TO_5", "Infant & Young Child (0–5 years, WHO Standards)"),
    /** Ages 19y 1m to 19y 11m (229 to 239 months): beyond WHO 2007 228-month limit, below adult threshold. */
    ADOLESCENT_19_GAP("ADOLESCENT_19_GAP", "Late Adolescent (19y 1m – 19y 11m)");

    private final String code;
    private final String displayName;

    AgeGroup(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }
}
