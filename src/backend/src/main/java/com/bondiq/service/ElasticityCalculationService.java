package com.bondiq.service;

import com.bondiq.dto.ElasticityCalculationMode;
import com.bondiq.dto.ElasticityCalculationRequest;
import com.bondiq.dto.ElasticityCalculationResponse;
import com.bondiq.dto.ElasticityInterpretation;
import com.bondiq.dto.ElasticityPairResult;
import com.bondiq.dto.ElasticityPairRequest;
import com.bondiq.dto.ElasticityScenarioMode;
import com.bondiq.dto.ElasticityScenarioResponse;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.repository.ElasticityObservationRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

@Service
public class ElasticityCalculationService {

    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;
    private static final int RESULT_SCALE = 8;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final String SIMULATION_DATA_SOURCE = "USER_SUPPLIED_ASSUMPTIONS";
    private static final String SIMULATION_LABEL =
            "Illustrative simulation — not observed market behaviour.";

    private final ElasticityObservationRepository observationRepository;

    public ElasticityCalculationService(ElasticityObservationRepository observationRepository) {
        this.observationRepository = observationRepository;
    }
    public ElasticityCalculationResponse calculate(ElasticityCalculationRequest request) {
        List<ElasticityObservation> observations = request.seriesId() == null
                ? observationRepository.findAllBySeriesIdIsNotNullOrderBySeriesIdAscObservationDateAsc()
                : observationRepository.findAllBySeriesIdOrderByObservationDateAsc(request.seriesId());
        if (observations.isEmpty()) {
            String scope = request.seriesId() == null ? "any series" : "series_id " + request.seriesId();
            throw new IllegalArgumentException("No elasticity observations found for " + scope);
        }

        Map<String, List<ElasticityObservation>> series = new TreeMap<>();
        for (ElasticityObservation observation : observations) {
            if (observation.getSeriesId() == null || observation.getSeriesId().isBlank()) {
                throw new IllegalArgumentException("Elasticity observation is missing series_id");
            }
            series.computeIfAbsent(observation.getSeriesId(), ignored -> new ArrayList<>()).add(observation);
        }

        List<ElasticityPairResult> results = new ArrayList<>();
        for (Map.Entry<String, List<ElasticityObservation>> entry : series.entrySet()) {
            List<ElasticityObservation> ordered = entry.getValue().stream()
                    .sorted(Comparator.comparing(ElasticityObservation::getObservationDate,
                                    Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(ElasticityObservation::getObservationId,
                                    Comparator.nullsFirst(String::compareTo)))
                    .toList();
            validateSeries(entry.getKey(), ordered);
            if (request.mode() == ElasticityCalculationMode.OVERALL_SERIES) {
                results.add(calculatePair(entry.getKey(), ordered.get(0), ordered.get(ordered.size() - 1), request.mode()));
            } else {
                for (int i = 1; i < ordered.size(); i++) {
                    results.add(calculatePair(entry.getKey(), ordered.get(i - 1), ordered.get(i), request.mode()));
                }
            }
        }
        return new ElasticityCalculationResponse(request.mode(), results);
    }

    public ElasticityScenarioResponse calculatePair(ElasticityPairRequest request) {
        return calculateScenario(request, ElasticityScenarioMode.HISTORICAL);
    }

    public ElasticityScenarioResponse simulate(ElasticityPairRequest request) {
        return calculateScenario(request, ElasticityScenarioMode.SIMULATION);
    }

    private void validateSeries(String seriesId, List<ElasticityObservation> observations) {
        if (observations.size() < 2) {
            throw new IllegalArgumentException("series_id " + seriesId + " must have at least two observations");
        }
        String currency = requiredValue(observations.get(0).getCurrency(), "currency", seriesId);
        String quantityUnit = requiredValue(observations.get(0).getQuantityUnit(), "quantity unit", seriesId);
        String instrumentIdentifier = observations.get(0).getBond() == null
                ? null
                : observations.get(0).getBond().getInstrumentIdentifier();
        LocalDate previousDate = null;
        for (ElasticityObservation observation : observations) {
            LocalDate date = observation.getObservationDate();
            if (date == null) {
                throw new IllegalArgumentException("series_id " + seriesId + " has an observation with no date");
            }
            if (date.equals(previousDate)) {
                throw new IllegalArgumentException("series_id " + seriesId
                        + " has a duplicate observation date: " + date);
            }
            previousDate = date;
            if (observation.getPricePer100() == null || observation.getPricePer100().signum() <= 0) {
                throw new IllegalArgumentException("series_id " + seriesId + " has a non-positive price on " + date);
            }
            if (observation.getQuantity() == null || observation.getQuantity().signum() < 0) {
                throw new IllegalArgumentException("series_id " + seriesId + " has a negative or missing quantity on " + date);
            }
            if (!currency.equals(observation.getCurrency())) {
                throw new IllegalArgumentException("series_id " + seriesId + " contains incompatible currencies");
            }
            if (!quantityUnit.equals(observation.getQuantityUnit())) {
                throw new IllegalArgumentException("series_id " + seriesId + " contains an incompatible quantity unit");
            }
            String observedInstrument = observation.getBond() == null
                    ? null
                    : observation.getBond().getInstrumentIdentifier();
            if (!java.util.Objects.equals(instrumentIdentifier, observedInstrument)) {
                throw new IllegalArgumentException("series_id " + seriesId
                        + " contains observations for different or unidentified instruments");
            }
        }
    }

    private String requiredValue(String value, String field, String seriesId) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("series_id " + seriesId + " is missing " + field);
        }
        return value;
    }

    private ElasticityPairResult calculatePair(String seriesId, ElasticityObservation first,
                                               ElasticityObservation second, ElasticityCalculationMode mode) {
        BigDecimal firstPrice = first.getPricePer100();
        BigDecimal secondPrice = second.getPricePer100();
        BigDecimal firstQuantity = first.getQuantity();
        BigDecimal secondQuantity = second.getQuantity();
        ElasticityMetrics metrics = calculateMetrics(firstPrice, secondPrice, firstQuantity, secondQuantity,
                pairDescription(seriesId, first, second));

        return new ElasticityPairResult(
                seriesId,
                first.getInstrumentOrSegment(),
                first.getObservationDate(),
                second.getObservationDate(),
                firstPrice,
                secondPrice,
                firstQuantity,
                secondQuantity,
                metrics.priceChangePct(),
                metrics.quantityChangePct(),
                metrics.elasticity(),
                interpret(metrics.elasticity()),
                first.getCurrency(),
                first.getQuantityUnit(),
                first.getDataStatus(),
                mode);
    }

    private ElasticityScenarioResponse calculateScenario(ElasticityPairRequest request, ElasticityScenarioMode mode) {
        String instrumentIdentifier = requiredPairValue(request.instrumentIdentifier(), "instrument identifier");
        LocalDate initialDate = request.initialObservationDate();
        LocalDate newDate = request.newObservationDate();
        if (initialDate == null || newDate == null) {
            throw new IllegalArgumentException("Both observation dates are required");
        }
        if (!newDate.isAfter(initialDate)) {
            throw new IllegalArgumentException("New observation date must be after the initial observation date");
        }
        if (request.initialPrice() == null || request.initialPrice().signum() <= 0
                || request.newPrice() == null || request.newPrice().signum() <= 0) {
            throw new IllegalArgumentException("Initial and new prices must be greater than zero");
        }
        if (request.initialQuantity() == null || request.initialQuantity().signum() < 0
                || request.newQuantity() == null || request.newQuantity().signum() < 0) {
            throw new IllegalArgumentException("Initial and new quantities must be zero or greater");
        }
        String currency = requiredPairValue(request.currency(), "currency").toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Currency must be a three-letter currency code");
        }
        String quantityUnit = requiredPairValue(request.quantityUnit(), "quantity unit");
        String dataSource = mode == ElasticityScenarioMode.HISTORICAL
                ? requiredPairValue(request.dataSource(), "data source")
                : SIMULATION_DATA_SOURCE;

        ElasticityMetrics metrics = calculateMetrics(
                request.initialPrice(),
                request.newPrice(),
                request.initialQuantity(),
                request.newQuantity(),
                "Instrument " + instrumentIdentifier + " observations " + initialDate + " to " + newDate);

        return new ElasticityScenarioResponse(
                instrumentIdentifier,
                initialDate,
                newDate,
                request.initialPrice(),
                request.newPrice(),
                request.initialQuantity(),
                request.newQuantity(),
                metrics.priceChangePct(),
                metrics.quantityChangePct(),
                metrics.elasticity(),
                interpret(metrics.elasticity()),
                currency,
                quantityUnit,
                dataSource,
                mode,
                mode == ElasticityScenarioMode.SIMULATION
                        ? SIMULATION_LABEL
                        : "Historical user-supplied observations");
    }

    private String requiredPairValue(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    private ElasticityMetrics calculateMetrics(BigDecimal firstPrice, BigDecimal secondPrice,
                                               BigDecimal firstQuantity, BigDecimal secondQuantity,
                                               String pairDescription) {
        BigDecimal priceAverage = firstPrice.add(secondPrice).divide(BigDecimal.valueOf(2), CALCULATION_CONTEXT);
        BigDecimal quantityAverage = firstQuantity.add(secondQuantity).divide(BigDecimal.valueOf(2), CALCULATION_CONTEXT);
        BigDecimal priceDelta = secondPrice.subtract(firstPrice);
        BigDecimal quantityDelta = secondQuantity.subtract(firstQuantity);

        if (priceAverage.signum() == 0 || priceDelta.signum() == 0) {
            throw new IllegalArgumentException(pairDescription
                    + " cannot be calculated because price did not change");
        }
        if (quantityAverage.signum() == 0) {
            throw new IllegalArgumentException(pairDescription
                    + " cannot be calculated because both quantities are zero");
        }

        BigDecimal priceFraction = priceDelta.divide(priceAverage, CALCULATION_CONTEXT);
        BigDecimal quantityFraction = quantityDelta.divide(quantityAverage, CALCULATION_CONTEXT);
        BigDecimal priceChangePct = priceFraction.multiply(ONE_HUNDRED)
                .setScale(RESULT_SCALE, RoundingMode.HALF_UP);
        BigDecimal quantityChangePct = quantityFraction.multiply(ONE_HUNDRED)
                .setScale(RESULT_SCALE, RoundingMode.HALF_UP);
        BigDecimal elasticity = quantityFraction.divide(priceFraction, CALCULATION_CONTEXT)
                .setScale(RESULT_SCALE, RoundingMode.HALF_UP);
        return new ElasticityMetrics(priceChangePct, quantityChangePct, elasticity);
    }

    private String pairDescription(String seriesId, ElasticityObservation first, ElasticityObservation second) {
        return "series_id " + seriesId + " observations " + first.getObservationDate()
                + " to " + second.getObservationDate();
    }

    private ElasticityInterpretation interpret(BigDecimal elasticity) {
        int comparison = elasticity.abs().compareTo(BigDecimal.ONE);
        if (comparison > 0) {
            return ElasticityInterpretation.ELASTIC;
        }
        if (comparison < 0) {
            return ElasticityInterpretation.INELASTIC;
        }
        return ElasticityInterpretation.UNIT_ELASTIC;
    }

    private record ElasticityMetrics(
            BigDecimal priceChangePct,
            BigDecimal quantityChangePct,
            BigDecimal elasticity) {
    }
}
