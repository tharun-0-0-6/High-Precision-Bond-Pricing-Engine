package com.bondiq.entity;


import java.math.BigDecimal;
import java.time.LocalDate;

public class ElasticityObservation {

    private Long id;

    private Bond bond;

    private String seriesId;

    private String observationId;

    private String instrumentOrSegment;

    private LocalDate observationDate;

    private BigDecimal pricePer100;

    private BigDecimal quantity;

    private String currency;

    private String source;

    private String marketContext;

    private String quantityUnit;

    private String dataStatus;

    protected ElasticityObservation() {
    }

    public ElasticityObservation(Bond bond, LocalDate observationDate, BigDecimal pricePer100,
                                 BigDecimal quantity, String currency, String source, String marketContext) {
        this.bond = bond;
        this.observationDate = observationDate;
        this.pricePer100 = pricePer100;
        this.quantity = quantity;
        this.currency = currency;
        this.source = source;
        this.marketContext = marketContext;
    }

    public ElasticityObservation(String seriesId, String observationId, String instrumentOrSegment,
                                 LocalDate observationDate, BigDecimal price, BigDecimal quantity,
                                 String currency, String quantityUnit, String dataStatus) {
        this.seriesId = seriesId;
        this.observationId = observationId;
        this.instrumentOrSegment = instrumentOrSegment;
        this.observationDate = observationDate;
        this.pricePer100 = price;
        this.quantity = quantity;
        this.currency = currency;
        this.quantityUnit = quantityUnit;
        this.dataStatus = dataStatus;
    }

    public ElasticityObservation(Bond bond, String seriesId, String observationId,
                                 String instrumentOrSegment, LocalDate observationDate,
                                 BigDecimal price, BigDecimal quantity, String currency,
                                 String source, String marketContext, String quantityUnit,
                                 String dataStatus) {
        this.bond = bond;
        this.seriesId = seriesId;
        this.observationId = observationId;
        this.instrumentOrSegment = instrumentOrSegment;
        this.observationDate = observationDate;
        this.pricePer100 = price;
        this.quantity = quantity;
        this.currency = currency;
        this.source = source;
        this.marketContext = marketContext;
        this.quantityUnit = quantityUnit;
        this.dataStatus = dataStatus;
    }

    public void assignSeriesDetails(String seriesId, String observationId,
                                    String instrumentOrSegment, String quantityUnit,
                                    String dataStatus) {
        this.seriesId = seriesId;
        this.observationId = observationId;
        this.instrumentOrSegment = instrumentOrSegment;
        this.quantityUnit = quantityUnit;
        this.dataStatus = dataStatus;
    }

    public Long getId() { return id; }
    public void assignId(long id) { this.id = id; }
    public Bond getBond() { return bond; }
    public String getSeriesId() { return seriesId; }
    public String getObservationId() { return observationId; }
    public String getInstrumentOrSegment() { return instrumentOrSegment; }
    public LocalDate getObservationDate() { return observationDate; }
    public BigDecimal getPricePer100() { return pricePer100; }
    public BigDecimal getPrice() { return pricePer100; }
    public BigDecimal getQuantity() { return quantity; }
    public String getCurrency() { return currency; }
    public String getSource() { return source; }
    public String getMarketContext() { return marketContext; }
    public String getQuantityUnit() { return quantityUnit; }
    public String getDataStatus() { return dataStatus; }
}
