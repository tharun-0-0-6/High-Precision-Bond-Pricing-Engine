package com.bondiq.service;

import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.calculation.pricing.BondPricingResult;
import com.bondiq.calculation.schedule.DayCountConventionResolver;
import com.bondiq.calculation.schedule.ScheduledCashFlow;
import com.bondiq.entity.BondTerms;
import com.bondiq.entity.CashFlow;
import com.bondiq.entity.MarketObservation;
import com.bondiq.entity.Valuation;
import com.bondiq.persistence.CsvStorageService;
import com.bondiq.repository.BondTermsRepository;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.MarketObservationRepository;
import com.bondiq.repository.ValuationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class ValuationPersistenceService {

    private final BondTermsRepository bondTermsRepository;
    private final CashFlowRepository cashFlowRepository;
    private final MarketObservationRepository marketObservationRepository;
    private final ValuationRepository valuationRepository;
    private final ObjectMapper objectMapper;
    private final CsvStorageService storage;

    public ValuationPersistenceService(BondTermsRepository bondTermsRepository,
                                       CashFlowRepository cashFlowRepository,
                                       MarketObservationRepository marketObservationRepository,
                                       ValuationRepository valuationRepository,
                                       ObjectMapper objectMapper,
                                       CsvStorageService storage) {
        this.bondTermsRepository = bondTermsRepository;
        this.cashFlowRepository = cashFlowRepository;
        this.marketObservationRepository = marketObservationRepository;
        this.valuationRepository = valuationRepository;
        this.objectMapper = objectMapper;
        this.storage = storage;
    }
    public Valuation persistValuation(long bondTermsId, Long marketObservationId,
                                      LocalDate valuationDate, String currency,
                                      BondPricingRequest request, BondPricingResult result) {
        return storage.transaction(() -> persistInTransaction(bondTermsId, marketObservationId,
                valuationDate, currency, request, result));
    }

    private Valuation persistInTransaction(long bondTermsId, Long marketObservationId,
                                           LocalDate valuationDate, String currency,
                                           BondPricingRequest request, BondPricingResult result) {
        if (valuationDate == null || currency == null || request == null || result == null) {
            throw new IllegalArgumentException("Valuation date, currency, pricing request, and result are required");
        }

        BondTerms bondTerms = bondTermsRepository.findById(bondTermsId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bond terms " + bondTermsId + " were not found"));
        validateTermsMatch(bondTerms, request);
        if (!currency.equals(bondTerms.getBond().getCurrency())) {
            throw new IllegalArgumentException("Valuation currency must match the bond currency");
        }
        if (valuationDate.isAfter(request.settlementDate())) {
            throw new IllegalArgumentException("Valuation date must not be after settlement date");
        }

        MarketObservation marketObservation = marketObservationId == null ? null
                : marketObservationRepository.findById(marketObservationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Market observation " + marketObservationId + " was not found"));
        if (marketObservation != null
                && (!bondTerms.getBond().getBondId().equals(marketObservation.getBond().getBondId())
                || !currency.equals(marketObservation.getCurrency()))) {
            throw new IllegalArgumentException(
                    "Market observation must belong to the valued bond and use its currency");
        }

        persistOrVerifyCashFlows(bondTerms, request);
        String calculationInputsJson = serializeInputs(bondTerms, request);
        Valuation valuation = new Valuation(bondTerms, marketObservation, valuationDate,
                request.settlementDate(), request.annualYield(), result.cleanPricePer100(),
                result.dirtyPricePer100(), result.accruedInterestPer100(), currency,
                calculationInputsJson, Instant.now());
        return valuationRepository.save(valuation);
    }

    private void persistOrVerifyCashFlows(BondTerms terms, BondPricingRequest request) {
        List<CashFlow> existing = cashFlowRepository
                .findAllByBondTerms_IdOrderByPeriodNumberAsc(terms.getId());
        List<ScheduledCashFlow> scheduled = request.cashFlowSchedule().cashFlows();
        if (existing.isEmpty()) {
            List<CashFlow> cashFlows = scheduled.stream()
                    .map(flow -> new CashFlow(terms, flow,
                            serialize(flow.referencePeriods(), "cash-flow reference periods"),
                            terms.getBond().getCurrency()))
                    .toList();
            cashFlowRepository.saveAll(cashFlows);
            return;
        }

        if (existing.size() != scheduled.size()) {
            throw new IllegalStateException("Cash-flow schedule differs from the schedule stored for bond terms "
                    + terms.getId() + "; create a new bond terms version for a different schedule");
        }
        for (int index = 0; index < scheduled.size(); index++) {
            if (!matches(existing.get(index), scheduled.get(index), terms.getBond().getCurrency())) {
                throw new IllegalStateException("Cash-flow schedule differs from the schedule stored for bond terms "
                        + terms.getId() + "; create a new bond terms version for a different schedule");
            }
        }
    }

    private boolean matches(CashFlow persisted, ScheduledCashFlow scheduled, String currency) {
        return persisted.getAccrualStartDate() != null
                && persisted.getAccrualEndDate() != null
                && persisted.getUnadjustedPaymentDate() != null
                && persisted.getYearFraction() != null
                && persisted.getReferencePeriodsJson() != null
                && currency.equals(persisted.getCurrency())
                && persisted.getPeriodNumber() == scheduled.periodNumber()
                && scheduled.accrualStartDate().equals(persisted.getAccrualStartDate())
                && scheduled.accrualEndDate().equals(persisted.getAccrualEndDate())
                && scheduled.unadjustedPaymentDate().equals(persisted.getUnadjustedPaymentDate())
                && scheduled.adjustedPaymentDate().equals(persisted.getPaymentDate())
                && scheduled.yearFraction().compareTo(persisted.getYearFraction()) == 0
                && scheduled.couponAmount().compareTo(persisted.getCouponAmount()) == 0
                && scheduled.principalAmount().compareTo(persisted.getPrincipalAmount()) == 0
                && scheduled.totalCashFlow().compareTo(persisted.getTotalAmount()) == 0
                && serialize(scheduled.referencePeriods(), "cash-flow reference periods")
                .equals(persisted.getReferencePeriodsJson());
    }

    private void validateTermsMatch(BondTerms persisted, BondPricingRequest request) {
        var terms = request.bondTerms();
        if (persisted.getFaceValue().compareTo(terms.faceValue()) != 0
                || persisted.getCouponRateDecimal().compareTo(terms.annualCouponRate()) != 0
                || !persisted.getIssueDate().equals(terms.issueDate())
                || !persisted.getMaturityDate().equals(terms.maturityDate())
                || persisted.getCouponFrequency() != terms.couponFrequency()
                || !DayCountConventionResolver.fromCode(persisted.getDayCountConvention()).name()
                .equals(terms.dayCountConvention().name())
                || !persisted.getBusinessDayConvention().equals(terms.businessDayConvention().name())
                || persisted.getRedemptionAmount().compareTo(terms.redemptionAmount()) != 0) {
            throw new IllegalArgumentException(
                    "Pricing request terms do not match the selected bond terms version");
        }
    }

    private String serializeInputs(BondTerms terms, BondPricingRequest request) {
        ValuationCalculationSnapshot snapshot = new ValuationCalculationSnapshot(
                1,
                terms.getId(),
                terms.getVersionNumber(),
                new ValuationCalculationSnapshot.YieldConventionSnapshot(
                        request.yieldConvention().compoundingMethod().name(),
                        request.yieldConvention().frequencyPerYear(),
                        DayCountConventionResolver.toCode(
                                request.yieldConvention().timeDayCountConvention()),
                        request.yieldConvention().timeDayCountContext()),
                request.endOfMonthConvention(),
                request.cashFlowSchedule().cashFlows().size());
        return serialize(snapshot, "exact valuation inputs");
    }

    private String serialize(Object value, String description) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize " + description, exception);
        }
    }
}
