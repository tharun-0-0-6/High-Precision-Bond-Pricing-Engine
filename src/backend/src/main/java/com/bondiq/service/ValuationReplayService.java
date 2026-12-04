package com.bondiq.service;

import com.bondiq.calculation.daycount.ReferenceCouponPeriod;
import com.bondiq.calculation.pricing.BondPricingEngine;
import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.calculation.pricing.BondPricingResult;
import com.bondiq.calculation.pricing.BondYieldConvention;
import com.bondiq.calculation.pricing.YieldCompoundingMethod;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.DayCountConventionResolver;
import com.bondiq.calculation.schedule.GeneratedCashFlowSchedule;
import com.bondiq.calculation.schedule.ScheduledCashFlow;
import com.bondiq.entity.BondTerms;
import com.bondiq.entity.CashFlow;
import com.bondiq.entity.Valuation;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.ValuationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class ValuationReplayService {

    private final ValuationRepository valuationRepository;
    private final CashFlowRepository cashFlowRepository;
    private final ObjectMapper objectMapper;
    private final BondPricingEngine pricingEngine = new BondPricingEngine();

    public ValuationReplayService(ValuationRepository valuationRepository,
                                  CashFlowRepository cashFlowRepository,
                                  ObjectMapper objectMapper) {
        this.valuationRepository = valuationRepository;
        this.cashFlowRepository = cashFlowRepository;
        this.objectMapper = objectMapper;
    }
    public BondPricingResult replay(long valuationId) {
        Valuation valuation = valuationRepository.findById(valuationId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Valuation " + valuationId + " was not found"));
        ValuationCalculationSnapshot snapshot = readSnapshot(valuation);
        BondTerms terms = valuation.getBondTerms();
        if (snapshot == null || snapshot.schemaVersion() != 1
                || !Objects.equals(snapshot.bondTermsId(), terms.getId())
                || snapshot.bondTermsVersion() != terms.getVersionNumber()) {
            throw new IllegalStateException("Valuation " + valuationId
                    + " has an unsupported or inconsistent calculation-input snapshot");
        }

        List<CashFlow> storedCashFlows = cashFlowRepository
                .findAllByBondTerms_IdOrderByPeriodNumberAsc(terms.getId());
        if (storedCashFlows.size() != snapshot.cashFlowCount()) {
            throw new IllegalStateException("Valuation " + valuationId
                    + " does not have its complete stored cash-flow schedule");
        }
        List<ScheduledCashFlow> schedule = storedCashFlows.stream()
                .map(cashFlow -> toScheduledCashFlow(cashFlow, valuation))
                .toList();

        BondScheduleTerms bondTerms = new BondScheduleTerms(
                terms.getFaceValue(),
                terms.getCouponRateDecimal(),
                terms.getIssueDate(),
                terms.getMaturityDate(),
                terms.getCouponFrequency(),
                DayCountConventionResolver.fromCode(terms.getDayCountConvention()),
                BusinessDayConvention.fromCode(terms.getBusinessDayConvention()),
                terms.getRedemptionAmount());
        var yieldConvention = snapshot.yieldConvention();
        if (yieldConvention == null || yieldConvention.compoundingMethod() == null
                || yieldConvention.timeDayCountConventionCode() == null
                || yieldConvention.timeDayCountContext() == null) {
            throw new IllegalStateException("Valuation " + valuationId
                    + " is missing its yield convention context");
        }
        BondYieldConvention convention = new BondYieldConvention(
                YieldCompoundingMethod.valueOf(yieldConvention.compoundingMethod()),
                yieldConvention.frequencyPerYear(),
                DayCountConventionResolver.fromCode(yieldConvention.timeDayCountConventionCode()),
                yieldConvention.timeDayCountContext());
        BondPricingRequest request = new BondPricingRequest(
                bondTerms,
                new GeneratedCashFlowSchedule(null, schedule),
                valuation.getSettlementDate(),
                valuation.getMarketYieldDecimal(),
                convention,
                snapshot.endOfMonthConvention());
        return pricingEngine.price(request);
    }

    private ValuationCalculationSnapshot readSnapshot(Valuation valuation) {
        try {
            return objectMapper.readValue(
                    valuation.getCalculationInputsJson(), ValuationCalculationSnapshot.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Valuation " + valuation.getId() + " has invalid calculation inputs", exception);
        }
    }

    private ScheduledCashFlow toScheduledCashFlow(CashFlow cashFlow, Valuation valuation) {
        if (!valuation.getCurrency().equals(cashFlow.getCurrency())
                || cashFlow.getAccrualStartDate() == null
                || cashFlow.getAccrualEndDate() == null
                || cashFlow.getUnadjustedPaymentDate() == null
                || cashFlow.getYearFraction() == null
                || cashFlow.getReferencePeriodsJson() == null) {
            throw new IllegalStateException("Valuation " + valuation.getId()
                    + " references an incomplete cash-flow schedule");
        }
        try {
            List<ReferenceCouponPeriod> referencePeriods = objectMapper.readValue(
                    cashFlow.getReferencePeriodsJson(),
                    new TypeReference<>() { });
            return new ScheduledCashFlow(
                    cashFlow.getPeriodNumber(),
                    cashFlow.getAccrualStartDate(),
                    cashFlow.getAccrualEndDate(),
                    cashFlow.getUnadjustedPaymentDate(),
                    cashFlow.getPaymentDate(),
                    referencePeriods,
                    cashFlow.getYearFraction(),
                    cashFlow.getCouponAmount(),
                    cashFlow.getPrincipalAmount(),
                    cashFlow.getTotalAmount());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cash flow " + cashFlow.getId()
                    + " has invalid reference coupon periods", exception);
        }
    }
}
