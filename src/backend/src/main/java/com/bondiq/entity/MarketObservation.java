package com.bondiq.entity;


import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public class MarketObservation {

    private Long id;

    private Bond bond;

    private LocalDate observationDate;

    private String marketDataId;

    private LocalTime observationTime;

    private LocalDate settlementDate;

    private BigDecimal marketYieldDecimal;

    private BigDecimal observedCleanPricePer100;

    private BigDecimal dirtyPricePer100;

    private BigDecimal accruedInterestPer100;

    private String yieldCompounding;

    private Integer yieldFrequencyPerYear;

    private String priceBasis;

    private String dataStatus;

    private String currency;

    private String source;

    private Instant importedAt;

    protected MarketObservation() {
    }

    public MarketObservation(Bond bond, LocalDate observationDate, LocalTime observationTime,
                             BigDecimal marketYieldDecimal, BigDecimal observedCleanPricePer100,
                             String currency, String source, Instant importedAt) {
        this(bond, observationDate, observationTime, marketYieldDecimal, observedCleanPricePer100,
                currency, source, importedAt, null, null, null, null, null, null, null, null);
    }

    public MarketObservation(Bond bond, LocalDate observationDate, LocalTime observationTime,
                             BigDecimal marketYieldDecimal, BigDecimal observedCleanPricePer100,
                             String currency, String source, Instant importedAt, String marketDataId,
                             LocalDate settlementDate, BigDecimal dirtyPricePer100,
                             BigDecimal accruedInterestPer100, String yieldCompounding,
                             Integer yieldFrequencyPerYear, String priceBasis, String dataStatus) {
        this.bond = bond;
        this.observationDate = observationDate;
        this.observationTime = observationTime;
        this.marketYieldDecimal = marketYieldDecimal;
        this.observedCleanPricePer100 = observedCleanPricePer100;
        this.currency = currency;
        this.source = source;
        this.importedAt = importedAt;
        this.marketDataId = marketDataId;
        this.settlementDate = settlementDate;
        this.dirtyPricePer100 = dirtyPricePer100;
        this.accruedInterestPer100 = accruedInterestPer100;
        this.yieldCompounding = yieldCompounding;
        this.yieldFrequencyPerYear = yieldFrequencyPerYear;
        this.priceBasis = priceBasis;
        this.dataStatus = dataStatus;
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public void assignMarketDataId(String marketDataId) { this.marketDataId = marketDataId; }
    public Bond getBond() { return bond; }
    public LocalDate getObservationDate() { return observationDate; }
    public LocalTime getObservationTime() { return observationTime; }
    public String getMarketDataId() { return marketDataId; }
    public LocalDate getSettlementDate() { return settlementDate; }
    public BigDecimal getMarketYieldDecimal() { return marketYieldDecimal; }
    public BigDecimal getObservedCleanPricePer100() { return observedCleanPricePer100; }
    public BigDecimal getDirtyPricePer100() { return dirtyPricePer100; }
    public BigDecimal getAccruedInterestPer100() { return accruedInterestPer100; }
    public String getYieldCompounding() { return yieldCompounding; }
    public Integer getYieldFrequencyPerYear() { return yieldFrequencyPerYear; }
    public String getPriceBasis() { return priceBasis; }
    public String getDataStatus() { return dataStatus; }
    public String getCurrency() { return currency; }
    public String getSource() { return source; }
    public Instant getImportedAt() { return importedAt; }
}
