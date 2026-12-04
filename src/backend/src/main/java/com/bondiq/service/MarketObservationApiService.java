package com.bondiq.service;

import com.bondiq.calculation.pricing.YieldCompoundingMethod;
import com.bondiq.dto.MarketObservationRequest;
import com.bondiq.dto.MarketObservationResponse;
import com.bondiq.entity.Bond;
import com.bondiq.entity.MarketObservation;
import com.bondiq.exception.ConflictException;
import com.bondiq.exception.ResourceNotFoundException;
import com.bondiq.persistence.CsvStorageService;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.MarketObservationRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

@Service
public class MarketObservationApiService {

    private static final Set<Integer> YIELD_FREQUENCIES = Set.of(1, 2, 4, 12);
    private static final BigDecimal PRICE_CONSISTENCY_TOLERANCE = new BigDecimal("0.00000001");

    private final BondRepository bondRepository;
    private final MarketObservationRepository marketObservationRepository;
    private final CsvStorageService storage;

    public MarketObservationApiService(BondRepository bondRepository,
                                       MarketObservationRepository marketObservationRepository,
                                       CsvStorageService storage) {
        this.bondRepository = bondRepository;
        this.marketObservationRepository = marketObservationRepository;
        this.storage = storage;
    }
    public MarketObservationResponse create(MarketObservationRequest request) {
        return storage.transaction(() -> createInTransaction(request));
    }

    private MarketObservationResponse createInTransaction(MarketObservationRequest request) {
        Bond bond = bondRepository.findById(request.bondId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Bond " + request.bondId() + " was not found"));
        if (!bond.getCurrency().equals(request.currency())) {
            throw new IllegalArgumentException("Observation currency must match the bond currency");
        }
        if (request.marketDataId() != null
                && marketObservationRepository.existsByMarketDataId(request.marketDataId())) {
            throw new ConflictException("Market data id is already in use");
        }
        if (marketObservationRepository.existsByBond_BondIdAndObservationDateAndObservationTimeAndSource(
                request.bondId(), request.observationDate(), request.observationTime(), request.source())) {
            throw new ConflictException("Observation already exists for this bond, date, time, and source");
        }
        if ((request.dirtyPricePer100() == null) != (request.accruedInterestPer100() == null)) {
            throw new IllegalArgumentException(
                    "Dirty price and accrued interest must be provided together or both omitted");
        }
        if ((request.yieldCompounding() == null) != (request.yieldFrequencyPerYear() == null)) {
            throw new IllegalArgumentException(
                    "Yield compounding and frequency must be provided together or both omitted");
        }
        if (request.yieldCompounding() != null) {
            try {
                YieldCompoundingMethod.valueOf(request.yieldCompounding());
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Unsupported yield compounding method", exception);
            }
            if (!YIELD_FREQUENCIES.contains(request.yieldFrequencyPerYear())) {
                throw new IllegalArgumentException("Yield frequency must be one of 1, 2, 4, or 12");
            }
        }
        if (request.dirtyPricePer100() != null
                && request.dirtyPricePer100().subtract(
                request.observedCleanPricePer100().add(request.accruedInterestPer100())).abs()
                .compareTo(PRICE_CONSISTENCY_TOLERANCE) > 0) {
            throw new IllegalArgumentException(
                    "Dirty price must equal clean price plus accrued interest within 0.00000001");
        }

        MarketObservation observation = new MarketObservation(bond, request.observationDate(),
                request.observationTime(), request.marketYieldDecimal(), request.observedCleanPricePer100(),
                request.currency(), request.source(), Instant.now(), request.marketDataId(),
                request.settlementDate(), request.dirtyPricePer100(), request.accruedInterestPer100(),
                request.yieldCompounding(), request.yieldFrequencyPerYear(), request.priceBasis(),
                request.dataStatus());
        return response(marketObservationRepository.save(observation));
    }

    private MarketObservationResponse response(MarketObservation observation) {
        return new MarketObservationResponse(observation.getId(), observation.getBond().getBondId(),
                observation.getBond().getInstrumentIdentifier(), observation.getObservationDate(),
                observation.getObservationTime(), observation.getMarketYieldDecimal(),
                observation.getObservedCleanPricePer100(), observation.getCurrency(),
                observation.getSource(), observation.getImportedAt(), observation.getMarketDataId(),
                observation.getSettlementDate(), observation.getDirtyPricePer100(),
                observation.getAccruedInterestPer100(), observation.getYieldCompounding(),
                observation.getYieldFrequencyPerYear(), observation.getPriceBasis(),
                observation.getDataStatus());
    }
}
