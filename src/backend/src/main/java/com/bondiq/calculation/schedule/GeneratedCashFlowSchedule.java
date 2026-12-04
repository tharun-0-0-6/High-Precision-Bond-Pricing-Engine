package com.bondiq.calculation.schedule;

import java.time.LocalDate;
import java.util.List;

public record GeneratedCashFlowSchedule(LocalDate settlementDate, List<ScheduledCashFlow> cashFlows) {

    public GeneratedCashFlowSchedule {
        if (cashFlows == null || cashFlows.isEmpty()) {
            throw new IllegalArgumentException("A generated schedule must contain cash flows");
        }
        cashFlows = List.copyOf(cashFlows);
    }
}
