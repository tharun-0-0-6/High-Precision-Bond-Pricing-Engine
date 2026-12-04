package com.bondiq.entity;


import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class PortfolioBond {

    private Long id;

    private Portfolio portfolio;

    private Bond bond;

    private BigDecimal faceValueHeld;

    private String currency;

    private Instant createdAt;

    private String holdingId;

    private BigDecimal quantityUnits;

    private BigDecimal faceValuePerUnit;

    private LocalDate acquisitionDate;

    private BigDecimal costPricePer100;

    private String dataStatus;

    protected PortfolioBond() {
    }

    public PortfolioBond(Portfolio portfolio, Bond bond, BigDecimal faceValueHeld) {
        this(portfolio, bond, faceValueHeld, BigDecimal.ONE, faceValueHeld,
                LocalDate.now(), null, null, "APPLICATION_DATA");
    }

    public PortfolioBond(Portfolio portfolio, Bond bond, BigDecimal faceValueHeld,
                         BigDecimal quantityUnits, BigDecimal faceValuePerUnit,
                         LocalDate acquisitionDate, BigDecimal costPricePer100,
                         String holdingId, String dataStatus) {
        if (portfolio == null || bond == null || faceValueHeld == null || faceValueHeld.signum() <= 0) {
            throw new IllegalArgumentException("Portfolio, bond, and positive face value held are required");
        }
        if (quantityUnits == null || quantityUnits.signum() <= 0
                || faceValuePerUnit == null || faceValuePerUnit.signum() <= 0) {
            throw new IllegalArgumentException("Holding quantity and face value per unit must be positive");
        }
        this.portfolio = portfolio;
        this.bond = bond;
        this.faceValueHeld = faceValueHeld;
        this.currency = bond.getCurrency();
        this.createdAt = Instant.now();
        this.quantityUnits = quantityUnits;
        this.faceValuePerUnit = faceValuePerUnit;
        this.acquisitionDate = acquisitionDate;
        this.costPricePer100 = costPricePer100;
        this.holdingId = holdingId;
        this.dataStatus = dataStatus;
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public String getHoldingId() { return holdingId; }
    public void setHoldingId(String holdingId) { this.holdingId = holdingId; }
    public BigDecimal getQuantityUnits() { return quantityUnits; }
    public BigDecimal getFaceValuePerUnit() { return faceValuePerUnit; }
    public LocalDate getAcquisitionDate() { return acquisitionDate; }
    public BigDecimal getCostPricePer100() { return costPricePer100; }
    public String getDataStatus() { return dataStatus; }
    public Portfolio getPortfolio() { return portfolio; }
    public Bond getBond() { return bond; }
    public BigDecimal getFaceValueHeld() { return faceValueHeld; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}
