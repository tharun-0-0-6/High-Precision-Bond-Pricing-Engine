package com.bondiq.entity;


import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class Valuation {

    private Long id;

    private BondTerms bondTerms;

    private MarketObservation marketObservation;

    private LocalDate valuationDate;

    private LocalDate settlementDate;

    private BigDecimal marketYieldDecimal;

    private BigDecimal cleanPricePer100;

    private BigDecimal dirtyPricePer100;

    private BigDecimal accruedInterestPer100;

    private String currency;

    private String calculationInputsJson;

    private Instant createdAt;

    private String externalId;

    private String dataStatus;

    private String portfolioExternalId;

    private String holdingExternalId;

    private BigDecimal quantityUnits;

    private BigDecimal faceValuePerUnit;

    protected Valuation() {
    }

    public Valuation(BondTerms bondTerms, MarketObservation marketObservation,
                     LocalDate valuationDate, LocalDate settlementDate,
                     BigDecimal marketYieldDecimal, BigDecimal cleanPricePer100,
                     BigDecimal dirtyPricePer100, BigDecimal accruedInterestPer100,
                     String currency, String calculationInputsJson, Instant createdAt) {
        if (bondTerms == null || valuationDate == null || settlementDate == null
                || marketYieldDecimal == null || cleanPricePer100 == null || dirtyPricePer100 == null
                || accruedInterestPer100 == null || currency == null || calculationInputsJson == null
                || calculationInputsJson.isBlank() || createdAt == null) {
            throw new IllegalArgumentException("Valuation fields and calculation inputs are required");
        }
        this.bondTerms = bondTerms;
        this.marketObservation = marketObservation;
        this.valuationDate = valuationDate;
        this.settlementDate = settlementDate;
        this.marketYieldDecimal = marketYieldDecimal;
        this.cleanPricePer100 = cleanPricePer100;
        this.dirtyPricePer100 = dirtyPricePer100;
        this.accruedInterestPer100 = accruedInterestPer100;
        this.currency = currency;
        this.calculationInputsJson = calculationInputsJson;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getExternalId() { return externalId; }
    public void setDataStatus(String dataStatus) { this.dataStatus = dataStatus; }
    public String getDataStatus() { return dataStatus; }
    public void setPortfolioSnapshot(String portfolioExternalId, String holdingExternalId,
                                     BigDecimal quantityUnits, BigDecimal faceValuePerUnit) {
        this.portfolioExternalId = portfolioExternalId;
        this.holdingExternalId = holdingExternalId;
        this.quantityUnits = quantityUnits;
        this.faceValuePerUnit = faceValuePerUnit;
    }
    public String getPortfolioExternalId() { return portfolioExternalId; }
    public String getHoldingExternalId() { return holdingExternalId; }
    public BigDecimal getQuantityUnits() { return quantityUnits; }
    public BigDecimal getFaceValuePerUnit() { return faceValuePerUnit; }
    public Bond getBond() { return bondTerms.getBond(); }
    public BondTerms getBondTerms() { return bondTerms; }
    public MarketObservation getMarketObservation() { return marketObservation; }
    public LocalDate getValuationDate() { return valuationDate; }
    public LocalDate getSettlementDate() { return settlementDate; }
    public BigDecimal getMarketYieldDecimal() { return marketYieldDecimal; }
    public BigDecimal getCleanPricePer100() { return cleanPricePer100; }
    public BigDecimal getDirtyPricePer100() { return dirtyPricePer100; }
    public BigDecimal getAccruedInterestPer100() { return accruedInterestPer100; }
    public String getCurrency() { return currency; }
    public String getCalculationInputsJson() { return calculationInputsJson; }
    public Instant getCreatedAt() { return createdAt; }
}
