package com.bondiq.service;

import com.bondiq.entity.CashFlow;
import com.bondiq.entity.Valuation;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.ValuationRepository;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.dto.PortfolioValuationResponse;
import com.bondiq.dto.PortfolioPositionValuationResponse;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.dto.ElasticityCalculationResponse;
import com.bondiq.dto.ElasticityCalculationRequest;
import com.bondiq.dto.ElasticityCalculationMode;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;

@Service
public class CsvReportService {

    private final ValuationRepository valuationRepository;
    private final CashFlowRepository cashFlowRepository;
    private final ElasticityObservationRepository elasticityObservationRepository;
    private final PortfolioApiService portfolioApiService;
    private final ElasticityCalculationService elasticityCalculationService;

    public CsvReportService(ValuationRepository valuationRepository,
                            CashFlowRepository cashFlowRepository,
                            ElasticityObservationRepository elasticityObservationRepository,
                            PortfolioApiService portfolioApiService,
                            ElasticityCalculationService elasticityCalculationService) {
        this.valuationRepository = valuationRepository;
        this.cashFlowRepository = cashFlowRepository;
        this.elasticityObservationRepository = elasticityObservationRepository;
        this.portfolioApiService = portfolioApiService;
        this.elasticityCalculationService = elasticityCalculationService;
    }
    public String valuationCsv(long valuationId) {
        Valuation valuation = valuationRepository.findById(valuationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Valuation " + valuationId + " was not found"));
        return print(
                new String[]{"valuation_id", "bond_id", "instrument_identifier", "valuation_date",
                        "settlement_date", "market_yield_decimal", "clean_price_per_100",
                        "dirty_price_per_100", "accrued_interest_per_100", "currency", "created_at",
                        "bond_terms_version", "market_observation_id", "calculation_inputs_json"},
                List.<Object[]>of(new Object[]{valuation.getId(), valuation.getBond().getBondId(),
                        valuation.getBond().getInstrumentIdentifier(), valuation.getValuationDate(),
                        valuation.getSettlementDate(), valuation.getMarketYieldDecimal(),
                        valuation.getCleanPricePer100(), valuation.getDirtyPricePer100(),
                        valuation.getAccruedInterestPer100(), valuation.getCurrency(), valuation.getCreatedAt(),
                        valuation.getBondTerms().getVersionNumber(),
                        valuation.getMarketObservation() == null ? null : valuation.getMarketObservation().getId(),
                        valuation.getCalculationInputsJson()}));
    }
    public String cashFlowsCsv(String bondId) {
        List<CashFlow> cashFlows = cashFlowRepository
                .findAllByBondTerms_Bond_BondIdOrderByBondTerms_VersionNumberAscPeriodNumberAsc(bondId);
        if (cashFlows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No cash flows were found for bond " + bondId);
        }
        return print(
                new String[]{"bond_id", "period_number", "payment_date", "coupon_amount",
                        "principal_amount", "total_amount", "currency", "bond_terms_version",
                        "accrual_start_date", "accrual_end_date", "unadjusted_payment_date",
                        "year_fraction", "reference_periods_json"},
                cashFlows.stream()
                        .map(flow -> new Object[]{flow.getBond().getBondId(), flow.getPeriodNumber(),
                                flow.getPaymentDate(), flow.getCouponAmount(), flow.getPrincipalAmount(),
                                flow.getTotalAmount(), flow.getCurrency(),
                                flow.getBondTerms().getVersionNumber(), flow.getAccrualStartDate(),
                                flow.getAccrualEndDate(), flow.getUnadjustedPaymentDate(),
                                flow.getYearFraction(), flow.getReferencePeriodsJson()})
                        .toList());
    }

    public String portfolioValuationCsv(Long portfolioId, java.time.LocalDate asOfDate) {
        if (portfolioApiService == null) throw new IllegalStateException("Portfolio CSV export is unavailable");
        PortfolioValuationResponse valuation = portfolioApiService.valuation(portfolioId, asOfDate);
        java.util.ArrayList<Object[]> rows = new java.util.ArrayList<>();
        for (PortfolioPositionValuationResponse position : valuation.positions()) {
            rows.add(new Object[]{valuation.portfolioId(), valuation.baseCurrency(),
                    valuation.asOfDate(), position.bondId(), position.faceValueHeld(),
                    position.dirtyPricePer100(), position.marketValue(), position.currency(),
                    position.valuationId(), position.valuationDate(),
                    position.modifiedDuration()});
        }
        return print(new String[]{"portfolio_id", "base_currency", "as_of_date", "bond_id",
                        "face_value_held", "dirty_price_per_100", "market_value", "currency",
                        "valuation_id", "valuation_date", "modified_duration"},
                rows);
    }

    public String elasticityObservationsCsv() {
        if (elasticityObservationRepository == null) {
            throw new IllegalStateException("Elasticity CSV export is unavailable");
        }
        List<ElasticityObservation> observations = elasticityObservationRepository.findAll();
        return print(new String[]{"observation_id", "series_id", "instrument_or_segment",
                        "observation_date", "price", "quantity", "currency", "quantity_unit",
                        "source", "data_status"},
                observations.stream().map(observation -> new Object[]{
                        observation.getObservationId(), observation.getSeriesId(),
                        observation.getInstrumentOrSegment(), observation.getObservationDate(),
                        observation.getPrice(), observation.getQuantity(), observation.getCurrency(),
                        observation.getQuantityUnit(), observation.getSource(),
                        observation.getDataStatus()}).toList());
    }

    public String elasticityResultsCsv(String mode, String seriesId) {
        if (elasticityCalculationService == null) {
            throw new IllegalStateException("Elasticity result CSV export is unavailable");
        }
        ElasticityCalculationMode calculationMode = mode == null
                ? ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS
                : ElasticityCalculationMode.valueOf(mode.toUpperCase());
        ElasticityCalculationResponse response =
                elasticityCalculationService.calculate(new ElasticityCalculationRequest(calculationMode, seriesId));
        return print(new String[]{"series_id", "instrument_or_segment", "from_observation_date",
                        "to_observation_date", "price1", "price2", "quantity1", "quantity2",
                        "midpoint_price_change_pct", "midpoint_quantity_change_pct",
                        "price_elasticity", "interpretation", "currency", "quantity_unit",
                        "calculation_mode"},
                response.results().stream().map(result -> new Object[]{
                        result.seriesId(), result.instrumentOrSegment(),
                        result.fromObservationDate(), result.toObservationDate(),
                        result.price1(), result.price2(), result.quantity1(), result.quantity2(),
                        result.midpointPriceChangePct(), result.midpointQuantityChangePct(),
                        result.priceElasticity(), result.interpretation(), result.currency(),
                        result.quantityUnit(), result.calculationMode()}).toList());
    }

    private String print(String[] headers, List<Object[]> rows) {
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer,
                CSVFormat.DEFAULT.builder().setHeader(headers).get())) {
            for (Object[] row : rows) {
                printer.printRecord(row);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to serialize CSV report", exception);
        }
        return writer.toString();
    }
}
