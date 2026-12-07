package com.smartbmi.model;

/**
 * Immutable-style request object encapsulating raw user inputs prior to validation and unit conversion.
 */
public final class BmiRequest {
    private final Integer ageYears;
    private final Integer ageMonths;
    private final Sex sex;
    private final Double heightPrimary;
    private final Double heightInches;
    private final HeightUnit heightUnit;
    private final Double weightValue;
    private final WeightUnit weightUnit;

    public BmiRequest(
            Integer ageYears,
            Integer ageMonths,
            Sex sex,
            Double heightPrimary,
            Double heightInches,
            HeightUnit heightUnit,
            Double weightValue,
            WeightUnit weightUnit
    ) {
        this.ageYears = ageYears;
        this.ageMonths = ageMonths;
        this.sex = sex == null ? Sex.NOT_SPECIFIED : sex;
        this.heightPrimary = heightPrimary;
        this.heightInches = heightInches;
        this.heightUnit = heightUnit;
        this.weightValue = weightValue;
        this.weightUnit = weightUnit;
    }

    public Integer getAgeYears() {
        return ageYears;
    }

    public Integer getAgeMonths() {
        return ageMonths;
    }

    public Sex getSex() {
        return sex;
    }

    public Double getHeightPrimary() {
        return heightPrimary;
    }

    public Double getHeightInches() {
        return heightInches;
    }

    public HeightUnit getHeightUnit() {
        return heightUnit;
    }

    public Double getWeightValue() {
        return weightValue;
    }

    public WeightUnit getWeightUnit() {
        return weightUnit;
    }
}
