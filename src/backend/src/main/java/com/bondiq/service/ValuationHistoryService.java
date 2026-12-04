package com.bondiq.service;

import com.bondiq.dto.ValuationResponse;
import com.bondiq.entity.Valuation;
import com.bondiq.exception.ResourceNotFoundException;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.ValuationRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class ValuationHistoryService {

    private final ValuationRepository valuationRepository;
    private final BondRepository bondRepository;

    public ValuationHistoryService(ValuationRepository valuationRepository, BondRepository bondRepository) {
        this.valuationRepository = valuationRepository;
        this.bondRepository = bondRepository;
    }
    public List<ValuationResponse> findHistory(String bondId, LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("fromDate must not be after toDate");
        }
        if (bondId != null && !bondId.isBlank() && !bondRepository.existsById(bondId)) {
            throw new ResourceNotFoundException("Bond " + bondId + " was not found");
        }
        List<Valuation> valuations = bondId == null || bondId.isBlank()
                ? valuationRepository.findAllByOrderByValuationDateDesc()
                : valuationRepository.findAllByBondTerms_Bond_BondIdOrderByValuationDateDesc(bondId);
        return valuations.stream()
                .filter(valuation -> fromDate == null || !valuation.getValuationDate().isBefore(fromDate))
                .filter(valuation -> toDate == null || !valuation.getValuationDate().isAfter(toDate))
                .map(this::response)
                .toList();
    }

    private ValuationResponse response(Valuation valuation) {
        return new ValuationResponse(valuation.getId(), valuation.getBond().getBondId(),
                valuation.getBondTerms().getVersionNumber(),
                valuation.getMarketObservation() == null ? null : valuation.getMarketObservation().getId(),
                valuation.getValuationDate(), valuation.getSettlementDate(),
                valuation.getMarketYieldDecimal(), valuation.getCleanPricePer100(),
                valuation.getDirtyPricePer100(), valuation.getAccruedInterestPer100(),
                valuation.getCurrency(), valuation.getCreatedAt());
    }
}
