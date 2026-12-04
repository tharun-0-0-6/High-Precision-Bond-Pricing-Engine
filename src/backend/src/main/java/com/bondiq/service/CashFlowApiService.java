package com.bondiq.service;

import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.CashFlowScheduleEngine;
import com.bondiq.calculation.schedule.DayCountConventionResolver;
import com.bondiq.calculation.schedule.ScheduledCashFlow;
import com.bondiq.dto.BondCashFlowRequest;
import com.bondiq.dto.CashFlowResponse;
import com.bondiq.entity.Bond;
import com.bondiq.entity.BondTerms;
import com.bondiq.entity.CashFlow;
import com.bondiq.exception.ConflictException;
import com.bondiq.exception.ResourceNotFoundException;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.BondTermsRepository;
import com.bondiq.repository.CashFlowRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CashFlowApiService {

    private final BondRepository bondRepository;
    private final BondTermsRepository bondTermsRepository;
    private final CashFlowRepository cashFlowRepository;
    private final CashFlowScheduleEngine scheduleEngine = new CashFlowScheduleEngine();
    private final ObjectMapper objectMapper;

    public CashFlowApiService(BondRepository bondRepository,
                              BondTermsRepository bondTermsRepository,
                              CashFlowRepository cashFlowRepository,
                              ObjectMapper objectMapper) {
        this.bondRepository = bondRepository;
        this.bondTermsRepository = bondTermsRepository;
        this.cashFlowRepository = cashFlowRepository;
        this.objectMapper = objectMapper;
    }
    public List<CashFlowResponse> generate(String bondId, BondCashFlowRequest request) {
        Bond bond = bondRepository.findById(bondId)
                .orElseThrow(() -> new ResourceNotFoundException("Bond " + bondId + " was not found"));
        BondTerms terms = request.termsVersion() == null
                ? bond.getCurrentTerms()
                : bondTermsRepository.findByBond_BondIdAndVersionNumber(bondId, request.termsVersion())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Terms version " + request.termsVersion() + " for bond " + bondId + " was not found"));
        BondScheduleTerms scheduleTerms = new BondScheduleTerms(terms.getFaceValue(),
                terms.getCouponRateDecimal(), terms.getIssueDate(), terms.getMaturityDate(),
                terms.getCouponFrequency(), DayCountConventionResolver.fromCode(terms.getDayCountConvention()),
                BusinessDayConvention.fromCode(terms.getBusinessDayConvention()), terms.getRedemptionAmount());
        var schedule = scheduleEngine.generate(scheduleTerms,
                ScheduleRequestMapper.toOptions(request.scheduleOptions(), null));
        List<CashFlow> stored = cashFlowRepository.findAllByBondTerms_IdOrderByPeriodNumberAsc(terms.getId());
        if (!stored.isEmpty()) {
            verifySameSchedule(stored, schedule.cashFlows(), bond);
            return stored.stream().map(flow -> response(flow, bond)).toList();
        }

        List<CashFlow> flows = schedule.cashFlows().stream()
                .map(flow -> new CashFlow(terms, flow, serialize(flow), bond.getCurrency()))
                .toList();
        List<CashFlow> saved = cashFlowRepository.saveAll(flows);
        return saved.stream().map(flow -> response(flow, bond)).toList();
    }

    private void verifySameSchedule(List<CashFlow> stored, List<ScheduledCashFlow> generated, Bond bond) {
        if (stored.size() != generated.size()) {
            throw new ConflictException(
                    "A different cash-flow schedule is already stored for this bond terms version");
        }
        for (int index = 0; index < stored.size(); index++) {
            CashFlow actual = stored.get(index);
            ScheduledCashFlow expected = generated.get(index);
            if (actual.getPeriodNumber() != expected.periodNumber()
                    || !expected.accrualStartDate().equals(actual.getAccrualStartDate())
                    || !expected.accrualEndDate().equals(actual.getAccrualEndDate())
                    || !expected.unadjustedPaymentDate().equals(actual.getUnadjustedPaymentDate())
                    || !expected.adjustedPaymentDate().equals(actual.getPaymentDate())
                    || expected.yearFraction().compareTo(actual.getYearFraction()) != 0
                    || expected.couponAmount().compareTo(actual.getCouponAmount()) != 0
                    || expected.principalAmount().compareTo(actual.getPrincipalAmount()) != 0
                    || !bond.getCurrency().equals(actual.getCurrency())
                    || !serialize(expected).equals(actual.getReferencePeriodsJson())) {
                throw new ConflictException(
                        "A different cash-flow schedule is already stored for this bond terms version");
            }
        }
    }

    private String serialize(ScheduledCashFlow flow) {
        try {
            return objectMapper.writeValueAsString(flow.referencePeriods());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize cash-flow reference periods", exception);
        }
    }

    private CashFlowResponse response(CashFlow flow, Bond bond) {
        return new CashFlowResponse(flow.getId(), bond.getBondId(),
                flow.getBondTerms().getVersionNumber(), flow.getPeriodNumber(),
                flow.getAccrualStartDate(), flow.getAccrualEndDate(),
                flow.getUnadjustedPaymentDate(), flow.getPaymentDate(),
                flow.getYearFraction(), flow.getCouponAmount(), flow.getPrincipalAmount(),
                flow.getTotalAmount(), flow.getCurrency());
    }
}
