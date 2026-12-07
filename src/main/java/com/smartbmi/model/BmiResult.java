package com.smartbmi.model;

/**
 * Structured calculation output returned by {@link com.smartbmi.service.BmiCalculator}.
 */
public final class BmiResult {
    private final double bmi;
    private final double bmiPrecise;
    private final double normalizedWeightKg;
    private final double normalizedHeightM;
    private final double normalizedHeightCm;
    private final int ageYears;
    private final int ageMonths;
    private final int totalAgeMonths;
    private final Sex sex;
    private final AgeGroup ageGroup;
    private final BmiCategory category;
    private final String summaryText;
    private final String methodologyNote;
    private final Double healthyBmiMin;
    private final Double healthyBmiMax;
    private final Double healthyWeightMinKg;
    private final Double healthyWeightMaxKg;
    private final Double healthyWeightMinPreferred;
    private final Double healthyWeightMaxPreferred;
    private final String preferredWeightUnit;
    private final String healthyRangeLabel;
    private final double gaugeAngleDeg;
    private final boolean whoDataAvailable;
    private final Double whoZScore;
    private final Double whoPercentile;
    private final String whoStandardName;
    private final String whoCutoffsExplanation;
    private final String disclaimer;
    private final String calculatedAt;

    private BmiResult(Builder builder) {
        this.bmi = builder.bmi;
        this.bmiPrecise = builder.bmiPrecise;
        this.normalizedWeightKg = builder.normalizedWeightKg;
        this.normalizedHeightM = builder.normalizedHeightM;
        this.normalizedHeightCm = builder.normalizedHeightCm;
        this.ageYears = builder.ageYears;
        this.ageMonths = builder.ageMonths;
        this.totalAgeMonths = builder.totalAgeMonths;
        this.sex = builder.sex;
        this.ageGroup = builder.ageGroup;
        this.category = builder.category;
        this.summaryText = builder.summaryText;
        this.methodologyNote = builder.methodologyNote;
        this.healthyBmiMin = builder.healthyBmiMin;
        this.healthyBmiMax = builder.healthyBmiMax;
        this.healthyWeightMinKg = builder.healthyWeightMinKg;
        this.healthyWeightMaxKg = builder.healthyWeightMaxKg;
        this.healthyWeightMinPreferred = builder.healthyWeightMinPreferred;
        this.healthyWeightMaxPreferred = builder.healthyWeightMaxPreferred;
        this.preferredWeightUnit = builder.preferredWeightUnit;
        this.healthyRangeLabel = builder.healthyRangeLabel;
        this.gaugeAngleDeg = builder.gaugeAngleDeg;
        this.whoDataAvailable = builder.whoDataAvailable;
        this.whoZScore = builder.whoZScore;
        this.whoPercentile = builder.whoPercentile;
        this.whoStandardName = builder.whoStandardName;
        this.whoCutoffsExplanation = builder.whoCutoffsExplanation;
        this.disclaimer = builder.disclaimer;
        this.calculatedAt = builder.calculatedAt;
    }

    public double getBmi() { return bmi; }
    public double getBmiPrecise() { return bmiPrecise; }
    public double getNormalizedWeightKg() { return normalizedWeightKg; }
    public double getNormalizedHeightM() { return normalizedHeightM; }
    public double getNormalizedHeightCm() { return normalizedHeightCm; }
    public int getAgeYears() { return ageYears; }
    public int getAgeMonths() { return ageMonths; }
    public int getTotalAgeMonths() { return totalAgeMonths; }
    public Sex getSex() { return sex; }
    public AgeGroup getAgeGroup() { return ageGroup; }
    public BmiCategory getCategory() { return category; }
    public String getSummaryText() { return summaryText; }
    public String getMethodologyNote() { return methodologyNote; }
    public Double getHealthyBmiMin() { return healthyBmiMin; }
    public Double getHealthyBmiMax() { return healthyBmiMax; }
    public Double getHealthyWeightMinKg() { return healthyWeightMinKg; }
    public Double getHealthyWeightMaxKg() { return healthyWeightMaxKg; }
    public Double getHealthyWeightMinPreferred() { return healthyWeightMinPreferred; }
    public Double getHealthyWeightMaxPreferred() { return healthyWeightMaxPreferred; }
    public String getPreferredWeightUnit() { return preferredWeightUnit; }
    public String getHealthyRangeLabel() { return healthyRangeLabel; }
    public double getGaugeAngleDeg() { return gaugeAngleDeg; }
    public boolean isWhoDataAvailable() { return whoDataAvailable; }
    public Double getWhoZScore() { return whoZScore; }
    public Double getWhoPercentile() { return whoPercentile; }
    public String getWhoStandardName() { return whoStandardName; }
    public String getWhoCutoffsExplanation() { return whoCutoffsExplanation; }
    public String getDisclaimer() { return disclaimer; }
    public String getCalculatedAt() { return calculatedAt; }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private double bmi;
        private double bmiPrecise;
        private double normalizedWeightKg;
        private double normalizedHeightM;
        private double normalizedHeightCm;
        private int ageYears;
        private int ageMonths;
        private int totalAgeMonths;
        private Sex sex;
        private AgeGroup ageGroup;
        private BmiCategory category;
        private String summaryText;
        private String methodologyNote;
        private Double healthyBmiMin;
        private Double healthyBmiMax;
        private Double healthyWeightMinKg;
        private Double healthyWeightMaxKg;
        private Double healthyWeightMinPreferred;
        private Double healthyWeightMaxPreferred;
        private String preferredWeightUnit;
        private String healthyRangeLabel;
        private double gaugeAngleDeg;
        private boolean whoDataAvailable;
        private Double whoZScore;
        private Double whoPercentile;
        private String whoStandardName;
        private String whoCutoffsExplanation;
        private String disclaimer;
        private String calculatedAt;

        public Builder bmi(double bmi) { this.bmi = bmi; return this; }
        public Builder bmiPrecise(double bmiPrecise) { this.bmiPrecise = bmiPrecise; return this; }
        public Builder normalizedWeightKg(double normalizedWeightKg) { this.normalizedWeightKg = normalizedWeightKg; return this; }
        public Builder normalizedHeightM(double normalizedHeightM) { this.normalizedHeightM = normalizedHeightM; return this; }
        public Builder normalizedHeightCm(double normalizedHeightCm) { this.normalizedHeightCm = normalizedHeightCm; return this; }
        public Builder ageYears(int ageYears) { this.ageYears = ageYears; return this; }
        public Builder ageMonths(int ageMonths) { this.ageMonths = ageMonths; return this; }
        public Builder totalAgeMonths(int totalAgeMonths) { this.totalAgeMonths = totalAgeMonths; return this; }
        public Builder sex(Sex sex) { this.sex = sex; return this; }
        public Builder ageGroup(AgeGroup ageGroup) { this.ageGroup = ageGroup; return this; }
        public Builder category(BmiCategory category) { this.category = category; return this; }
        public Builder summaryText(String summaryText) { this.summaryText = summaryText; return this; }
        public Builder methodologyNote(String methodologyNote) { this.methodologyNote = methodologyNote; return this; }
        public Builder healthyBmiMin(Double healthyBmiMin) { this.healthyBmiMin = healthyBmiMin; return this; }
        public Builder healthyBmiMax(Double healthyBmiMax) { this.healthyBmiMax = healthyBmiMax; return this; }
        public Builder healthyWeightMinKg(Double healthyWeightMinKg) { this.healthyWeightMinKg = healthyWeightMinKg; return this; }
        public Builder healthyWeightMaxKg(Double healthyWeightMaxKg) { this.healthyWeightMaxKg = healthyWeightMaxKg; return this; }
        public Builder healthyWeightMinPreferred(Double healthyWeightMinPreferred) { this.healthyWeightMinPreferred = healthyWeightMinPreferred; return this; }
        public Builder healthyWeightMaxPreferred(Double healthyWeightMaxPreferred) { this.healthyWeightMaxPreferred = healthyWeightMaxPreferred; return this; }
        public Builder preferredWeightUnit(String preferredWeightUnit) { this.preferredWeightUnit = preferredWeightUnit; return this; }
        public Builder healthyRangeLabel(String healthyRangeLabel) { this.healthyRangeLabel = healthyRangeLabel; return this; }
        public Builder gaugeAngleDeg(double gaugeAngleDeg) { this.gaugeAngleDeg = gaugeAngleDeg; return this; }
        public Builder whoDataAvailable(boolean whoDataAvailable) { this.whoDataAvailable = whoDataAvailable; return this; }
        public Builder whoZScore(Double whoZScore) { this.whoZScore = whoZScore; return this; }
        public Builder whoPercentile(Double whoPercentile) { this.whoPercentile = whoPercentile; return this; }
        public Builder whoStandardName(String whoStandardName) { this.whoStandardName = whoStandardName; return this; }
        public Builder whoCutoffsExplanation(String whoCutoffsExplanation) { this.whoCutoffsExplanation = whoCutoffsExplanation; return this; }
        public Builder disclaimer(String disclaimer) { this.disclaimer = disclaimer; return this; }
        public Builder calculatedAt(String calculatedAt) { this.calculatedAt = calculatedAt; return this; }

        public BmiResult build() {
            return new BmiResult(this);
        }
    }
}
