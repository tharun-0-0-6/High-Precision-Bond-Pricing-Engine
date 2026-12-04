package com.bondiq.entity;


import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

public class BondTerms {

    private static final Set<Integer> SUPPORTED_FREQUENCIES = Set.of(1, 2, 4, 12);

    private Long id;

    private Bond bond;

    private int versionNumber;

    private BigDecimal faceValue;

    private BigDecimal couponRateDecimal;

    private LocalDate issueDate;

    private LocalDate maturityDate;

    private int couponFrequency;

    private String dayCountConvention;

    private String businessDayConvention;

    private BigDecimal redemptionAmount;

    private String principalRepaymentType;

    private boolean zeroCoupon;

    private Instant recordedAt;

    protected BondTerms() {
    }

    public BondTerms(Bond bond, int versionNumber, BigDecimal faceValue, BigDecimal couponRateDecimal,
                     LocalDate issueDate, LocalDate maturityDate, int couponFrequency,
                     String dayCountConvention, String businessDayConvention,
                     BigDecimal redemptionAmount, String principalRepaymentType,
                     Boolean zeroCoupon, Instant recordedAt) {
        if (bond == null || versionNumber < 1 || faceValue == null || couponRateDecimal == null
                || issueDate == null || maturityDate == null || dayCountConvention == null
                || businessDayConvention == null || redemptionAmount == null || recordedAt == null) {
            throw new IllegalArgumentException("Bond terms fields must be complete");
        }
        boolean zeroCouponValue = zeroCoupon == null
                ? couponRateDecimal.signum() == 0
                : zeroCoupon;
        if (faceValue.signum() <= 0 || couponRateDecimal.signum() < 0 || redemptionAmount.signum() <= 0
                || !issueDate.isBefore(maturityDate) || !SUPPORTED_FREQUENCIES.contains(couponFrequency)
                || dayCountConvention.isBlank() || businessDayConvention.isBlank()
                || zeroCouponValue != (couponRateDecimal.signum() == 0)) {
            throw new IllegalArgumentException("Bond terms contain invalid contractual values");
        }
        this.bond = bond;
        this.versionNumber = versionNumber;
        this.faceValue = faceValue;
        this.couponRateDecimal = couponRateDecimal;
        this.issueDate = issueDate;
        this.maturityDate = maturityDate;
        this.couponFrequency = couponFrequency;
        this.dayCountConvention = dayCountConvention;
        this.businessDayConvention = businessDayConvention;
        this.redemptionAmount = redemptionAmount;
        this.principalRepaymentType = principalRepaymentType;
        this.zeroCoupon = zeroCouponValue;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public Bond getBond() { return bond; }
    public int getVersionNumber() { return versionNumber; }
    public BigDecimal getFaceValue() { return faceValue; }
    public BigDecimal getCouponRateDecimal() { return couponRateDecimal; }
    public LocalDate getIssueDate() { return issueDate; }
    public LocalDate getMaturityDate() { return maturityDate; }
    public int getCouponFrequency() { return couponFrequency; }
    public String getDayCountConvention() { return dayCountConvention; }
    public String getBusinessDayConvention() { return businessDayConvention; }
    public BigDecimal getRedemptionAmount() { return redemptionAmount; }
    public String getPrincipalRepaymentType() { return principalRepaymentType; }
    public boolean isZeroCoupon() { return zeroCoupon; }
    public Instant getRecordedAt() { return recordedAt; }
}
