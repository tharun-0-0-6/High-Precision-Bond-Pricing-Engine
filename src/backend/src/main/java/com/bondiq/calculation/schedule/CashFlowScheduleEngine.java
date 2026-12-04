package com.bondiq.calculation.schedule;

import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.ReferenceCouponPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class CashFlowScheduleEngine {

    private static final int MAX_SCHEDULE_PERIODS = 10_000;

    public GeneratedCashFlowSchedule generate(BondScheduleTerms terms, ScheduleOptions options) {
        if (terms == null || options == null) {
            throw new IllegalArgumentException("Bond terms and schedule options are required");
        }
        validateCouponDates(terms, options);

        int monthsPerPeriod = 12 / terms.couponFrequency();
        boolean forward = options.firstCouponDate() != null
                || (options.lastCouponDate() == null
                && options.generationDirection() == ScheduleGenerationDirection.FORWARD);
        LocalDate anchor = options.firstCouponDate() != null
                ? options.firstCouponDate()
                : options.lastCouponDate() != null
                ? options.lastCouponDate()
                : forward ? terms.issueDate() : terms.maturityDate();

        Map<Integer, LocalDate> referenceGrid = buildReferenceGrid(
                anchor, terms.issueDate(), terms.maturityDate(), monthsPerPeriod, options.endOfMonth());
        Map<LocalDate, Integer> gridIndices = invertGrid(referenceGrid);
        List<LocalDate> boundaries = buildAccrualBoundaries(
                terms, options, forward, referenceGrid, gridIndices);
        boolean shortOrLongFirstStub = boundaries.size() > 2
                ? !isRegularPeriod(boundaries.get(0), boundaries.get(1), gridIndices)
                : !isRegularPeriod(boundaries.get(0), boundaries.get(1), gridIndices) && !forward;
        boolean shortOrLongFinalStub = boundaries.size() > 2
                ? !isRegularPeriod(boundaries.get(boundaries.size() - 2),
                        boundaries.get(boundaries.size() - 1), gridIndices)
                : !isRegularPeriod(boundaries.get(0), boundaries.get(1), gridIndices) && forward;
        boundaries = applyLongStubRules(boundaries, shortOrLongFirstStub, shortOrLongFinalStub, options);

        List<ReferenceCouponPeriod> nominalReferencePeriods = buildReferencePeriods(
                anchor, terms.issueDate(), terms.maturityDate(), monthsPerPeriod, options.endOfMonth());
        List<ScheduledCashFlow> flows = createCashFlows(
                terms, options, boundaries, gridIndices, nominalReferencePeriods);

        LocalDate settlementDate = options.tradeDate() == null
                ? null
                : BusinessDayDateAdjuster.addBusinessDays(
                        options.tradeDate(), options.settlementLagBusinessDays(), options.holidayCalendar());
        return new GeneratedCashFlowSchedule(settlementDate, flows);
    }

    private void validateCouponDates(BondScheduleTerms terms, ScheduleOptions options) {
        LocalDate firstCouponDate = options.firstCouponDate();
        LocalDate lastCouponDate = options.lastCouponDate();
        if (firstCouponDate != null
                && (!terms.issueDate().isBefore(firstCouponDate)
                || !firstCouponDate.isBefore(terms.maturityDate()))) {
            throw new IllegalArgumentException("First coupon date must be after issue and before maturity");
        }
        if (lastCouponDate != null
                && (!terms.issueDate().isBefore(lastCouponDate)
                || !lastCouponDate.isBefore(terms.maturityDate()))) {
            throw new IllegalArgumentException("Last coupon date must be after issue and before maturity");
        }
    }

    private Map<Integer, LocalDate> buildReferenceGrid(
            LocalDate anchor,
            LocalDate issueDate,
            LocalDate maturityDate,
            int monthsPerPeriod,
            boolean endOfMonth) {
        int minimumIndex = 0;
        while (dateAt(anchor, minimumIndex, monthsPerPeriod, endOfMonth).isAfter(issueDate)) {
            minimumIndex--;
            checkPeriodLimit(minimumIndex);
        }
        while (!dateAt(anchor, minimumIndex + 1, monthsPerPeriod, endOfMonth).isAfter(issueDate)) {
            minimumIndex++;
        }

        int maximumIndex = 0;
        while (dateAt(anchor, maximumIndex, monthsPerPeriod, endOfMonth).isBefore(maturityDate)) {
            maximumIndex++;
            checkPeriodLimit(maximumIndex);
        }
        while (!dateAt(anchor, maximumIndex - 1, monthsPerPeriod, endOfMonth).isBefore(maturityDate)) {
            maximumIndex--;
        }

        Map<Integer, LocalDate> grid = new TreeMap<>();
        for (int index = minimumIndex - 1; index <= maximumIndex + 1; index++) {
            checkPeriodLimit(index);
            grid.put(index, dateAt(anchor, index, monthsPerPeriod, endOfMonth));
        }
        return grid;
    }

    private Map<LocalDate, Integer> invertGrid(Map<Integer, LocalDate> grid) {
        Map<LocalDate, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<Integer, LocalDate> entry : grid.entrySet()) {
            Integer previous = result.put(entry.getValue(), entry.getKey());
            if (previous != null) {
                throw new IllegalArgumentException("Coupon schedule contains duplicate unadjusted dates");
            }
        }
        return result;
    }

    private List<LocalDate> buildAccrualBoundaries(
            BondScheduleTerms terms,
            ScheduleOptions options,
            boolean forward,
            Map<Integer, LocalDate> referenceGrid,
            Map<LocalDate, Integer> gridIndices) {
        TreeSet<LocalDate> dates = new TreeSet<>();
        dates.add(terms.issueDate());
        dates.add(terms.maturityDate());

        for (Map.Entry<Integer, LocalDate> entry : referenceGrid.entrySet()) {
            int index = entry.getKey();
            LocalDate date = entry.getValue();
            if ((forward && index >= 0 || !forward && index <= 0)
                    && date.isAfter(terms.issueDate()) && date.isBefore(terms.maturityDate())) {
                dates.add(date);
            }
        }

        requireExplicitCouponDate(options.firstCouponDate(), dates, "First coupon date");
        requireExplicitCouponDate(options.lastCouponDate(), dates, "Last coupon date");
        List<LocalDate> boundaries = new ArrayList<>(dates);
        if (boundaries.size() < 2) {
            throw new IllegalArgumentException("Schedule must contain at least one accrual period");
        }
        if (options.firstCouponDate() != null
                && !options.firstCouponDate().equals(boundaries.get(1))) {
            throw new IllegalArgumentException("First coupon date must be the first coupon after issue");
        }
        if (options.lastCouponDate() != null
                && !options.lastCouponDate().equals(boundaries.get(boundaries.size() - 2))) {
            throw new IllegalArgumentException("Last coupon date must be the final coupon before maturity");
        }
        return boundaries;
    }

    private void requireExplicitCouponDate(LocalDate couponDate, Set<LocalDate> dates, String label) {
        if (couponDate != null && !dates.contains(couponDate)) {
            throw new IllegalArgumentException(label + " is not aligned with the generated coupon schedule");
        }
    }

    private List<LocalDate> applyLongStubRules(
            List<LocalDate> originalBoundaries,
            boolean firstStub,
            boolean finalStub,
            ScheduleOptions options) {
        if (firstStub && options.firstStubType() == StubType.LONG
                && originalBoundaries.size() > 2) {
            originalBoundaries.remove(1);
        }
        if (finalStub && options.finalStubType() == StubType.LONG
                && originalBoundaries.size() > 2) {
            originalBoundaries.remove(originalBoundaries.size() - 2);
        }
        return originalBoundaries;
    }

    private List<ReferenceCouponPeriod> buildReferencePeriods(
            LocalDate anchor,
            LocalDate issueDate,
            LocalDate maturityDate,
            int monthsPerPeriod,
            boolean endOfMonth) {
        int minimumIndex = 0;
        while (dateAt(anchor, minimumIndex, monthsPerPeriod, endOfMonth).isAfter(issueDate)) {
            minimumIndex--;
        }
        while (!dateAt(anchor, minimumIndex + 1, monthsPerPeriod, endOfMonth).isAfter(issueDate)) {
            minimumIndex++;
        }
        int maximumIndex = 0;
        while (dateAt(anchor, maximumIndex, monthsPerPeriod, endOfMonth).isBefore(maturityDate)) {
            maximumIndex++;
        }
        while (!dateAt(anchor, maximumIndex - 1, monthsPerPeriod, endOfMonth).isBefore(maturityDate)) {
            maximumIndex--;
        }

        List<ReferenceCouponPeriod> periods = new ArrayList<>();
        for (int index = minimumIndex - 1; index < maximumIndex; index++) {
            periods.add(new ReferenceCouponPeriod(
                    dateAt(anchor, index, monthsPerPeriod, endOfMonth),
                    dateAt(anchor, index + 1, monthsPerPeriod, endOfMonth)));
        }
        return List.copyOf(periods);
    }

    private List<ScheduledCashFlow> createCashFlows(
            BondScheduleTerms terms,
            ScheduleOptions options,
            List<LocalDate> boundaries,
            Map<LocalDate, Integer> gridIndices,
            List<ReferenceCouponPeriod> nominalReferencePeriods) {
        List<ScheduledCashFlow> flows = new ArrayList<>(boundaries.size() - 1);
        LocalDate previousPaymentDate = null;
        for (int index = 0; index < boundaries.size() - 1; index++) {
            LocalDate accrualStart = boundaries.get(index);
            LocalDate accrualEnd = boundaries.get(index + 1);
            boolean regularPeriod = isRegularPeriod(accrualStart, accrualEnd, gridIndices);
            List<ReferenceCouponPeriod> applicableReferences = applicableReferencePeriods(
                    accrualStart, accrualEnd, nominalReferencePeriods,
                    terms.dayCountConvention() instanceof ActActIcmaDayCount);
            DayCountContext context = new DayCountContext(
                    terms.couponFrequency(),
                    applicableReferences,
                    options.endOfMonth(),
                    terms.maturityDate());
            BigDecimal yearFraction = terms.dayCountConvention().yearFraction(accrualStart, accrualEnd, context);
            BigDecimal couponAmount = calculateCoupon(
                    terms, options.couponAmountMethod(), regularPeriod, yearFraction);
            BigDecimal principalAmount = accrualEnd.equals(terms.maturityDate())
                    ? terms.redemptionAmount()
                    : BigDecimal.ZERO;
            LocalDate adjustedPaymentDate = BusinessDayDateAdjuster.adjust(
                    accrualEnd, terms.businessDayConvention(), options.holidayCalendar());
            if (previousPaymentDate != null && !previousPaymentDate.isBefore(adjustedPaymentDate)) {
                throw new IllegalArgumentException("Adjusted payment dates must be unique and chronological");
            }
            previousPaymentDate = adjustedPaymentDate;
            flows.add(new ScheduledCashFlow(
                    index + 1,
                    accrualStart,
                    accrualEnd,
                    accrualEnd,
                    adjustedPaymentDate,
                    applicableReferences,
                    yearFraction,
                    couponAmount,
                    principalAmount,
                    couponAmount.add(principalAmount)));
        }
        return List.copyOf(flows);
    }

    private List<ReferenceCouponPeriod> applicableReferencePeriods(
            LocalDate accrualStart,
            LocalDate accrualEnd,
            List<ReferenceCouponPeriod> nominalPeriods,
            boolean required) {
        if (!required) {
            return List.of();
        }
        List<ReferenceCouponPeriod> overlapping = nominalPeriods.stream()
                .filter(period -> period.endDate().isAfter(accrualStart)
                        && period.startDate().isBefore(accrualEnd))
                .toList();
        if (overlapping.isEmpty()) {
            throw new IllegalArgumentException("No ACT/ACT ICMA reference period covers an accrual period");
        }
        return overlapping;
    }

    private BigDecimal calculateCoupon(
            BondScheduleTerms terms,
            CouponAmountMethod method,
            boolean regularPeriod,
            BigDecimal yearFraction) {
        BigDecimal principalAndRate = terms.faceValue().multiply(terms.annualCouponRate());
        if (method == CouponAmountMethod.REGULAR_PERIOD) {
            if (!regularPeriod) {
                throw new IllegalArgumentException(
                        "Regular-period coupon calculation cannot be used for an irregular stub");
            }
            return principalAndRate.divide(
                    BigDecimal.valueOf(terms.couponFrequency()), DayCountContext.DECIMAL_MATH_CONTEXT);
        }
        return principalAndRate.multiply(yearFraction);
    }

    private boolean isRegularPeriod(
            LocalDate startDate,
            LocalDate endDate,
            Map<LocalDate, Integer> gridIndices) {
        Integer startIndex = gridIndices.get(startDate);
        Integer endIndex = gridIndices.get(endDate);
        return startIndex != null && endIndex != null && endIndex - startIndex == 1;
    }

    private LocalDate dateAt(LocalDate anchor, int periodIndex, int monthsPerPeriod, boolean endOfMonth) {
        long monthOffset = (long) periodIndex * monthsPerPeriod;
        YearMonth targetMonth = YearMonth.from(anchor).plusMonths(monthOffset);
        int dayOfMonth = endOfMonth && anchor.getDayOfMonth() == anchor.lengthOfMonth()
                ? targetMonth.lengthOfMonth()
                : Math.min(anchor.getDayOfMonth(), targetMonth.lengthOfMonth());
        return targetMonth.atDay(dayOfMonth);
    }

    private void checkPeriodLimit(int periodIndex) {
        if (Math.abs((long) periodIndex) > MAX_SCHEDULE_PERIODS) {
            throw new IllegalArgumentException("Schedule exceeds the maximum supported number of periods");
        }
    }
}
