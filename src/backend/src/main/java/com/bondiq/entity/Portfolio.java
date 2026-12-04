package com.bondiq.entity;


import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Portfolio {

    private Long id;

    private String name;

    private String baseCurrency;

    private String description;

    private Instant createdAt;

    private String externalId;

    private String ownerReference;

    private String dataStatus;

    private List<PortfolioBond> holdings = new ArrayList<>();

    protected Portfolio() {
    }

    public Portfolio(String name, String baseCurrency, String description, Instant createdAt) {
        if (name == null || name.isBlank() || baseCurrency == null || createdAt == null) {
            throw new IllegalArgumentException("Portfolio name, base currency, and creation time are required");
        }
        this.name = name;
        this.baseCurrency = baseCurrency;
        this.description = description;
        this.createdAt = createdAt;
    }

    public PortfolioBond addBond(Bond bond, java.math.BigDecimal faceValueHeld) {
        return addBond(bond, faceValueHeld, java.math.BigDecimal.ONE, faceValueHeld,
                createdAt.atZone(java.time.ZoneOffset.UTC).toLocalDate(), null, null, "APPLICATION_DATA");
    }

    public PortfolioBond addBond(Bond bond, java.math.BigDecimal faceValueHeld,
                                 java.math.BigDecimal quantityUnits,
                                 java.math.BigDecimal faceValuePerUnit,
                                 java.time.LocalDate acquisitionDate,
                                 java.math.BigDecimal costPricePer100,
                                 String holdingId, String dataStatus) {
        if (bond == null) {
            throw new IllegalArgumentException("Bond is required");
        }
        boolean alreadyHeld = holdings.stream()
                .anyMatch(holding -> holding.getBond().getBondId().equals(bond.getBondId()));
        if (alreadyHeld) {
            throw new IllegalArgumentException("Portfolio already contains bond " + bond.getBondId());
        }
        PortfolioBond holding = new PortfolioBond(this, bond, faceValueHeld, quantityUnits,
                faceValuePerUnit, acquisitionDate, costPricePer100, holdingId, dataStatus);
        holdings.add(holding);
        return holding;
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public void setOwnerReference(String ownerReference) { this.ownerReference = ownerReference; }
    public void setDataStatus(String dataStatus) { this.dataStatus = dataStatus; }
    public String getExternalId() { return externalId; }
    public String getOwnerReference() { return ownerReference; }
    public String getDataStatus() { return dataStatus; }
    public String getName() { return name; }
    public String getBaseCurrency() { return baseCurrency; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
    public List<PortfolioBond> getHoldings() { return List.copyOf(holdings); }

    public boolean removeBond(String bondId) {
        return holdings.removeIf(holding -> holding.getBond().getBondId().equals(bondId));
    }
}
