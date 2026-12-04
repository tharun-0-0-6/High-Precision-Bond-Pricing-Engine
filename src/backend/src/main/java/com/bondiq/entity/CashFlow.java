package com.bondiq.entity;

import com.bondiq.calculation.schedule.ScheduledCashFlow;

import java.math.BigDecimal;
import java.time.LocalDate;

public class CashFlow {

    private Long id;

    private BondTerms bondTerms;

    private int periodNumber;

    private LocalDate accrualStartDate;

    private LocalDate accrualEndDate;

    private LocalDate unadjustedPaymentDate;

    private LocalDate paymentDate;

    private BigDecimal yearFraction;

    private BigDecimal couponAmount;

    private BigDecimal principalAmount;

    private BigDecimal totalAmount;

    private String referencePeriodsJson;

    private String currency;

    protected CashFlow() {
    }

    public CashFlow(Bond bond, int periodNumber, LocalDate paymentDate, BigDecimal couponAmount,
                    BigDecimal principalAmount, BigDecimal totalAmount, String currency) {
        this(bond.getCurrentTerms(), periodNumber, null, null, paymentDate, paymentDate,
                null, couponAmount, principalAmount, totalAmount, null, currency);
    }

    public CashFlow(BondTerms bondTerms, ScheduledCashFlow schedule, String referencePeriodsJson,
                    String currency) {
        this(bondTerms, schedule.periodNumber(), schedule.accrualStartDate(), schedule.accrualEndDate(),
                schedule.unadjustedPaymentDate(), schedule.adjustedPaymentDate(), schedule.yearFraction(),
                schedule.couponAmount(), schedule.principalAmount(), schedule.totalCashFlow(),
                referencePeriodsJson, currency);
    }

    private CashFlow(BondTerms bondTerms, int periodNumber, LocalDate accrualStartDate,
                     LocalDate accrualEndDate, LocalDate unadjustedPaymentDate, LocalDate paymentDate,
                     BigDecimal yearFraction, BigDecimal couponAmount, BigDecimal principalAmount,
                     BigDecimal totalAmount, String referencePeriodsJson, String currency) {
        if (bondTerms == null || periodNumber < 1 || paymentDate == null || couponAmount == null
                || principalAmount == null || totalAmount == null || currency == null) {
            throw new IllegalArgumentException("Cash-flow fields must be complete");
        }
        this.bondTerms = bondTerms;
        this.periodNumber = periodNumber;
        this.accrualStartDate = accrualStartDate;
        this.accrualEndDate = accrualEndDate;
        this.unadjustedPaymentDate = unadjustedPaymentDate;
        this.paymentDate = paymentDate;
        this.yearFraction = yearFraction;
        this.couponAmount = couponAmount;
        this.principalAmount = principalAmount;
        this.totalAmount = totalAmount;
        this.referencePeriodsJson = referencePeriodsJson;
        this.currency = currency;
    }

    public static CashFlow restore(BondTerms bondTerms, int periodNumber, LocalDate accrualStartDate,
                                   LocalDate accrualEndDate, LocalDate unadjustedPaymentDate,
                                   LocalDate paymentDate, BigDecimal yearFraction,
                                   BigDecimal couponAmount, BigDecimal principalAmount,
                                   BigDecimal totalAmount, String referencePeriodsJson, String currency) {
        return new CashFlow(bondTerms, periodNumber, accrualStartDate, accrualEndDate,
                unadjustedPaymentDate, paymentDate, yearFraction, couponAmount, principalAmount,
                totalAmount, referencePeriodsJson, currency);
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public Bond getBond() { return bondTerms.getBond(); }
    public BondTerms getBondTerms() { return bondTerms; }
    public int getPeriodNumber() { return periodNumber; }
    public LocalDate getAccrualStartDate() { return accrualStartDate; }
    public LocalDate getAccrualEndDate() { return accrualEndDate; }
    public LocalDate getUnadjustedPaymentDate() { return unadjustedPaymentDate; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public BigDecimal getYearFraction() { return yearFraction; }
    public BigDecimal getCouponAmount() { return couponAmount; }
    public BigDecimal getPrincipalAmount() { return principalAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public String getReferencePeriodsJson() { return referencePeriodsJson; }
    public String getCurrency() { return currency; }
}
