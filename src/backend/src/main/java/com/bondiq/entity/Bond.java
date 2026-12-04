package com.bondiq.entity;


import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Bond {

    private String bondId;

    private String instrumentIdentifier;

    private String issuer;

    private String currency;

    private String description;

    private List<BondTerms> termsHistory = new ArrayList<>();

    protected Bond() {
    }

    public Bond(String bondId, String instrumentIdentifier, String issuer, String currency,
                BigDecimal faceValue, BigDecimal couponRateDecimal, LocalDate issueDate,
                LocalDate maturityDate, int couponFrequency, String dayCountConvention,
                String businessDayConvention, BigDecimal redemptionAmount) {
        this(bondId, instrumentIdentifier, issuer, currency, faceValue, couponRateDecimal,
                issueDate, maturityDate, couponFrequency, dayCountConvention,
                businessDayConvention, redemptionAmount, null,
                couponRateDecimal != null && couponRateDecimal.signum() == 0);
    }

    public Bond(String bondId, String instrumentIdentifier, String issuer, String currency,
                BigDecimal faceValue, BigDecimal couponRateDecimal, LocalDate issueDate,
                LocalDate maturityDate, int couponFrequency, String dayCountConvention,
                String businessDayConvention, BigDecimal redemptionAmount,
                String principalRepaymentType, Boolean zeroCoupon) {
        this.bondId = bondId;
        this.instrumentIdentifier = instrumentIdentifier;
        this.issuer = issuer;
        this.currency = currency;
        this.termsHistory.add(new BondTerms(this, 1, faceValue, couponRateDecimal, issueDate,
                maturityDate, couponFrequency, dayCountConvention, businessDayConvention,
                redemptionAmount, principalRepaymentType, zeroCoupon, Instant.now()));
    }

    public void addTermsVersion(BondTerms terms) {
        if (terms == null || terms.getBond() != this) {
            throw new IllegalArgumentException("Bond terms must belong to this bond");
        }
        int expectedVersion = getCurrentTerms().getVersionNumber() + 1;
        if (terms.getVersionNumber() != expectedVersion) {
            throw new IllegalArgumentException("Bond terms version must be " + expectedVersion);
        }
        termsHistory.add(terms);
    }

    public void restoreTermsHistory(List<BondTerms> history) {
        if (history == null || history.isEmpty()) {
            throw new IllegalArgumentException("Bond must have at least one terms version");
        }
        for (int index = 0; index < history.size(); index++) {
            BondTerms terms = history.get(index);
            if (terms.getBond() != this || terms.getVersionNumber() != index + 1) {
                throw new IllegalArgumentException("Restored bond terms must be owned and consecutively versioned");
            }
        }
        termsHistory = new ArrayList<>(history);
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void updateMetadata(String instrumentIdentifier, String issuer, String currency) {
        if (instrumentIdentifier == null || instrumentIdentifier.isBlank()
                || issuer == null || issuer.isBlank()
                || currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Bond identifier, issuer, and ISO currency are required");
        }
        this.instrumentIdentifier = instrumentIdentifier;
        this.issuer = issuer;
        this.currency = currency;
    }

    public BondTerms getCurrentTerms() {
        if (termsHistory.isEmpty()) {
            throw new IllegalStateException("Bond " + bondId + " has no terms version");
        }
        return termsHistory.get(termsHistory.size() - 1);
    }

    public List<BondTerms> getTermsHistory() {
        return List.copyOf(termsHistory);
    }

    public String getDescription() { return description; }
    public String getBondId() { return bondId; }
    public String getInstrumentIdentifier() { return instrumentIdentifier; }
    public String getIssuer() { return issuer; }
    public String getCurrency() { return currency; }
    public BigDecimal getFaceValue() { return getCurrentTerms().getFaceValue(); }
    public BigDecimal getCouponRateDecimal() { return getCurrentTerms().getCouponRateDecimal(); }
    public LocalDate getIssueDate() { return getCurrentTerms().getIssueDate(); }
    public LocalDate getMaturityDate() { return getCurrentTerms().getMaturityDate(); }
    public int getCouponFrequency() { return getCurrentTerms().getCouponFrequency(); }
    public String getDayCountConvention() { return getCurrentTerms().getDayCountConvention(); }
    public String getBusinessDayConvention() { return getCurrentTerms().getBusinessDayConvention(); }
    public BigDecimal getRedemptionAmount() { return getCurrentTerms().getRedemptionAmount(); }
    public String getPrincipalRepaymentType() { return getCurrentTerms().getPrincipalRepaymentType(); }
    public Boolean isZeroCoupon() { return getCurrentTerms().isZeroCoupon(); }
}
