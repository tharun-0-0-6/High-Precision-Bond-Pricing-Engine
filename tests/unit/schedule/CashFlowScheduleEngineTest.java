package unit.schedule;

import com.bondiq.calculation.daycount.Act365FixedDayCount;
import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.DayCountConvention;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.BusinessDayDateAdjuster;
import com.bondiq.calculation.schedule.CashFlowScheduleEngine;
import com.bondiq.calculation.schedule.CouponAmountMethod;
import com.bondiq.calculation.schedule.GeneratedCashFlowSchedule;
import com.bondiq.calculation.schedule.HolidayCalendar;
import com.bondiq.calculation.schedule.ScheduleGenerationDirection;
import com.bondiq.calculation.schedule.ScheduleOptions;
import com.bondiq.calculation.schedule.ScheduledCashFlow;
import com.bondiq.calculation.schedule.StubType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CashFlowScheduleEngineTest {

    private final CashFlowScheduleEngine engine = new CashFlowScheduleEngine();

    @Test
    void generatesRegularAnnualSemiannualQuarterlyAndMonthlyCoupons() {
        int[] frequencies = {1, 2, 4, 12};
        for (int frequency : frequencies) {
            BondScheduleTerms terms = terms("2024-01-31", "2025-01-31", frequency,
                    new ActActIcmaDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
            ScheduleOptions options = options(ScheduleGenerationDirection.FORWARD,
                    null, null, StubType.SHORT, StubType.SHORT, false,
                    CouponAmountMethod.REGULAR_PERIOD, weekendsOnly(), null, 0);

            List<ScheduledCashFlow> flows = engine.generate(terms, options).cashFlows();

            assertEquals(frequency, flows.size());
            for (int i = 0; i < flows.size(); i++) {
                ScheduledCashFlow flow = flows.get(i);
                assertEquals(i + 1, flow.periodNumber());
                assertMoney(flow.couponAmount(), "1000", "0.06", frequency);
                assertEquals(i == flows.size() - 1 ? 1 : 0, flow.principalAmount().compareTo(BigDecimal.ZERO));
                assertMoney(flow.totalCashFlow(), flow.couponAmount().add(flow.principalAmount()));
            }
            assertEquals(0, flows.get(frequency - 1).principalAmount().compareTo(new BigDecimal("1000")));
        }
    }

    @Test
    void generatesShortAndLongFinalStubsAndPaysPrincipalOnlyAtMaturity() {
        BondScheduleTerms terms = terms("2024-01-15", "2024-08-15", 2,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "975");
        ScheduleOptions shortStub = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);
        ScheduleOptions longStub = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.LONG, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);

        List<ScheduledCashFlow> shortFlows = engine.generate(terms, shortStub).cashFlows();
        List<ScheduledCashFlow> longFlows = engine.generate(terms, longStub).cashFlows();

        assertEquals(2, shortFlows.size());
        assertEquals(date("2024-07-15"), shortFlows.get(0).accrualEndDate());
        assertEquals(date("2024-08-15"), shortFlows.get(1).accrualEndDate());
        assertEquals(1, longFlows.size());
        assertEquals(date("2024-08-15"), longFlows.get(0).accrualEndDate());
        assertDayCountCoupon(shortFlows.get(0), 182, 365);
        assertDayCountCoupon(shortFlows.get(1), 31, 365);
        assertDayCountCoupon(longFlows.get(0), 213, 365);
        assertEquals(0, shortFlows.get(0).principalAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, shortFlows.get(1).principalAmount().compareTo(new BigDecimal("975")));
        assertEquals(0, longFlows.get(0).principalAmount().compareTo(new BigDecimal("975")));
    }

    @Test
    void generatesShortAndLongFirstStubsBackwards() {
        BondScheduleTerms terms = terms("2024-01-15", "2024-10-15", 2,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        ScheduleOptions shortStub = options(ScheduleGenerationDirection.BACKWARD,
                null, null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);
        ScheduleOptions longStub = options(ScheduleGenerationDirection.BACKWARD,
                null, null, StubType.LONG, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);

        List<ScheduledCashFlow> shortFlows = engine.generate(terms, shortStub).cashFlows();
        List<ScheduledCashFlow> longFlows = engine.generate(terms, longStub).cashFlows();

        assertEquals(date("2024-04-15"), shortFlows.get(0).accrualEndDate());
        assertEquals(date("2024-10-15"), shortFlows.get(1).accrualEndDate());
        assertEquals(date("2024-10-15"), longFlows.get(0).accrualEndDate());
        assertDayCountCoupon(shortFlows.get(0), 91, 365);
        assertDayCountCoupon(longFlows.get(0), 274, 365);
        assertEquals(0, longFlows.get(0).principalAmount().compareTo(new BigDecimal("1000")));
    }

    @Test
    void calculatesLongStubCouponAcrossIcmaReferencePeriods() {
        BondScheduleTerms terms = terms("2024-01-15", "2024-10-15", 2,
                new ActActIcmaDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        ScheduleOptions options = options(ScheduleGenerationDirection.BACKWARD,
                null, null, StubType.LONG, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);

        ScheduledCashFlow flow = engine.generate(terms, options).cashFlows().get(0);

        assertEquals(2, flow.referencePeriods().size());
        assertEquals(0, flow.yearFraction().compareTo(
                BigDecimal.valueOf(274).divide(BigDecimal.valueOf(366), DayCountContext.DECIMAL_MATH_CONTEXT)));
        assertMoney(flow.couponAmount(), new BigDecimal("60").multiply(flow.yearFraction()));
    }

    @Test
    void honorsExplicitFirstAndLastCouponDates() {
        BondScheduleTerms terms = terms("2024-01-15", "2025-01-15", 4,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        ScheduleOptions options = options(ScheduleGenerationDirection.FORWARD,
                date("2024-03-15"), date("2024-12-15"), StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);

        List<ScheduledCashFlow> flows = engine.generate(terms, options).cashFlows();

        assertEquals(List.of(
                date("2024-03-15"), date("2024-06-15"), date("2024-09-15"),
                date("2024-12-15"), date("2025-01-15")),
                flows.stream().map(ScheduledCashFlow::accrualEndDate).toList());
    }

    @Test
    void appliesEndOfMonthRuleToUnadjustedCouponDates() {
        BondScheduleTerms terms = terms("2024-04-30", "2024-10-31", 12,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        ScheduleOptions eom = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, true,
                CouponAmountMethod.REGULAR_PERIOD, weekendsOnly(), null, 0);
        ScheduleOptions nonEom = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);

        List<ScheduledCashFlow> eomFlows = engine.generate(terms, eom).cashFlows();
        List<ScheduledCashFlow> nonEomFlows = engine.generate(terms, nonEom).cashFlows();

        assertEquals(date("2024-05-31"), eomFlows.get(0).accrualEndDate());
        assertEquals(date("2024-05-30"), nonEomFlows.get(0).accrualEndDate());
        assertEquals(date("2024-10-31"), eomFlows.get(eomFlows.size() - 1).accrualEndDate());
    }

    @Test
    void adjustsPaymentDatesWithoutChangingAccrualDates() {
        BondScheduleTerms terms = terms("2024-02-29", "2024-08-31", 2,
                new Act365FixedDayCount(), BusinessDayConvention.FOLLOWING, "1000");
        ScheduleOptions options = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, true,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);

        ScheduledCashFlow finalFlow = engine.generate(terms, options).cashFlows().get(0);

        assertEquals(date("2024-02-29"), finalFlow.accrualStartDate());
        assertEquals(date("2024-08-31"), finalFlow.accrualEndDate());
        assertEquals(date("2024-08-31"), finalFlow.unadjustedPaymentDate());
        assertEquals(date("2024-09-02"), finalFlow.adjustedPaymentDate());
    }

    @Test
    void supportsBusinessDayConventionsAndExplicitHolidays() {
        HolidayCalendar calendar = new HolidayCalendar(Set.of(date("2024-07-01")),
                Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));

        assertEquals(date("2024-07-02"),
                BusinessDayDateAdjuster.adjust(date("2024-06-29"), BusinessDayConvention.FOLLOWING, calendar));
        assertEquals(date("2024-08-30"),
                BusinessDayDateAdjuster.adjust(date("2024-08-31"), BusinessDayConvention.MODIFIED_FOLLOWING, calendar));
        assertEquals(date("2024-06-28"),
                BusinessDayDateAdjuster.adjust(date("2024-06-30"), BusinessDayConvention.PRECEDING, calendar));
        assertEquals(date("2024-09-02"),
                BusinessDayDateAdjuster.adjust(date("2024-09-01"), BusinessDayConvention.MODIFIED_PRECEDING, calendar));
        assertEquals(date("2024-08-31"),
                BusinessDayDateAdjuster.adjust(date("2024-08-31"), BusinessDayConvention.UNADJUSTED, calendar));
    }

    @Test
    void calculatesSettlementLagInBusinessDays() {
        HolidayCalendar calendar = new HolidayCalendar(Set.of(date("2024-07-01")),
                Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY));
        BondScheduleTerms terms = terms("2024-01-02", "2025-01-02", 1,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        ScheduleOptions options = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, calendar, date("2024-06-28"), 2);

        GeneratedCashFlowSchedule schedule = engine.generate(terms, options);

        assertEquals(date("2024-07-03"), schedule.settlementDate());
    }

    @Test
    void rejectsDuplicateAdjustedPaymentDatesAndRegularFormulaForStub() {
        BondScheduleTerms duplicatePaymentTerms = terms("2024-06-27", "2024-06-30", 12,
                new Act365FixedDayCount(), BusinessDayConvention.FOLLOWING, "1000");
        ScheduleOptions duplicatePaymentOptions = options(ScheduleGenerationDirection.FORWARD,
                date("2024-06-29"), null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.DAY_COUNT_BASED, weekendsOnly(), null, 0);
        assertThrows(IllegalArgumentException.class,
                () -> engine.generate(duplicatePaymentTerms, duplicatePaymentOptions));

        BondScheduleTerms stubTerms = terms("2024-01-15", "2024-08-15", 2,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        ScheduleOptions regularFormula = options(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.REGULAR_PERIOD, weekendsOnly(), null, 0);
        assertThrows(IllegalArgumentException.class, () -> engine.generate(stubTerms, regularFormula));
    }

    @Test
    void validatesChronologicalFlowsAndMaturityRedemptionInvariants() {
        BondScheduleTerms terms = terms("2024-01-15", "2025-01-15", 4,
                new Act365FixedDayCount(), BusinessDayConvention.UNADJUSTED, "1000");
        List<ScheduledCashFlow> flows = engine.generate(terms, ScheduleOptions.defaults()).cashFlows();

        LocalDate previousPaymentDate = null;
        int principalPayments = 0;
        for (ScheduledCashFlow flow : flows) {
            if (previousPaymentDate != null) {
                assertTrue(previousPaymentDate.isBefore(flow.adjustedPaymentDate()));
            }
            previousPaymentDate = flow.adjustedPaymentDate();
            assertMoney(flow.totalCashFlow(), flow.couponAmount().add(flow.principalAmount()));
            if (flow.principalAmount().signum() > 0) {
                principalPayments++;
                assertEquals(date("2025-01-15"), flow.unadjustedPaymentDate());
            }
        }
        assertEquals(1, principalPayments);
        assertFalse(flows.isEmpty());
    }

    @Test
    void generatesZeroCouponBondWithOnlyMaturityPrincipal() {
        BondScheduleTerms terms = new BondScheduleTerms(
                new BigDecimal("1000"),
                BigDecimal.ZERO,
                date("2024-01-01"),
                date("2025-01-01"),
                2,
                new Act365FixedDayCount(),
                BusinessDayConvention.UNADJUSTED,
                new BigDecimal("950"));

        List<ScheduledCashFlow> flows = engine.generate(terms, ScheduleOptions.defaults()).cashFlows();

        assertEquals(2, flows.size());
        assertEquals(0, flows.get(0).couponAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, flows.get(0).principalAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, flows.get(1).couponAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, flows.get(1).principalAmount().compareTo(new BigDecimal("950")));
        assertEquals(0, flows.get(1).totalCashFlow().compareTo(new BigDecimal("950")));
    }

    private static BondScheduleTerms terms(
            String issueDate,
            String maturityDate,
            int frequency,
            DayCountConvention dayCountConvention,
            BusinessDayConvention businessDayConvention,
            String redemptionAmount) {
        return new BondScheduleTerms(
                new BigDecimal("1000"),
                new BigDecimal("0.06"),
                date(issueDate),
                date(maturityDate),
                frequency,
                dayCountConvention,
                businessDayConvention,
                new BigDecimal(redemptionAmount));
    }

    private static ScheduleOptions options(
            ScheduleGenerationDirection direction,
            LocalDate firstCouponDate,
            LocalDate lastCouponDate,
            StubType firstStub,
            StubType finalStub,
            boolean endOfMonth,
            CouponAmountMethod couponAmountMethod,
            HolidayCalendar holidayCalendar,
            LocalDate tradeDate,
            int settlementLag) {
        return new ScheduleOptions(direction, firstCouponDate, lastCouponDate, firstStub, finalStub,
                endOfMonth, couponAmountMethod, holidayCalendar, tradeDate, settlementLag);
    }

    private static HolidayCalendar weekendsOnly() {
        return HolidayCalendar.weekendsOnly();
    }

    private static LocalDate date(String value) {
        return LocalDate.parse(value);
    }

    private static void assertMoney(BigDecimal actual, String faceValue, String couponRate, int frequency) {
        BigDecimal expected = new BigDecimal(faceValue).multiply(new BigDecimal(couponRate))
                .divide(BigDecimal.valueOf(frequency), DayCountContext.DECIMAL_MATH_CONTEXT);
        assertMoney(actual, expected);
    }

    private static void assertMoney(BigDecimal actual, BigDecimal expected) {
        assertEquals(0, actual.compareTo(expected));
    }

    private static void assertDayCountCoupon(ScheduledCashFlow flow, long actualDays, int denominator) {
        BigDecimal yearFraction = BigDecimal.valueOf(actualDays)
                .divide(BigDecimal.valueOf(denominator), DayCountContext.DECIMAL_MATH_CONTEXT);
        assertMoney(flow.couponAmount(), new BigDecimal("60").multiply(yearFraction));
    }
}
