package com.bondiq.calculation.pricing;

import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.GeneratedCashFlowSchedule;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BondPricingRequest(
        BondScheduleTerms bondTerms,
        GeneratedCashFlowSchedule cashFlowSchedule,
        LocalDate settlementDate,
        BigDecimal annualYield,
        BondYieldConvention yieldConvention,
        boolean endOfMonthConvention) {

    public BondPricingRequest {
        if (bondTerms == null || cashFlowSchedule == null || settlementDate == null
                || annualYield == null || yieldConvention == null) {
            throw new IllegalArgumentException("Bond terms, schedule, settlement, yield, and convention are required");
        }
        if (settlementDate.isBefore(bondTerms.issueDate())
                || settlementDate.isAfter(bondTerms.maturityDate())) {
            throw new IllegalArgumentException("Settlement date must be on or after issue and on or before maturity");
        }
        if (cashFlowSchedule.settlementDate() != null
                && !cashFlowSchedule.settlementDate().equals(settlementDate)) {
            throw new IllegalArgumentException("Settlement date must match the generated schedule");
        }
        if (!cashFlowSchedule.cashFlows().get(0).accrualStartDate().equals(bondTerms.issueDate())
                || !cashFlowSchedule.cashFlows().get(cashFlowSchedule.cashFlows().size() - 1)
                .accrualEndDate().equals(bondTerms.maturityDate())) {
            throw new IllegalArgumentException("Cash-flow schedule dates must match the bond terms");
        }
        BigDecimal finalPrincipal = cashFlowSchedule.cashFlows()
                .get(cashFlowSchedule.cashFlows().size() - 1).principalAmount();
        if (finalPrincipal.compareTo(bondTerms.redemptionAmount()) != 0) {
            throw new IllegalArgumentException("Final scheduled principal must equal the bond redemption amount");
        }
    }
}
