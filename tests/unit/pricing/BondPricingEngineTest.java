package unit.pricing;

import com.bondiq.calculation.daycount.Act365FixedDayCount;
import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.ActActIsdaDayCount;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.DayCountConvention;
import com.bondiq.calculation.daycount.ReferenceCouponPeriod;
import com.bondiq.calculation.pricing.BondPricingEngine;
import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.calculation.pricing.BondPricingResult;
import com.bondiq.calculation.pricing.BondYieldConvention;
import com.bondiq.calculation.pricing.YieldCompoundingMethod;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BondPricingEngineTest {

    private static final BigDecimal TOLERANCE = new BigDecimal("0.00000002");
    private final CashFlowScheduleEngine scheduleEngine = new CashFlowScheduleEngine();
    private final BondPricingEngine pricingEngine = new BondPricingEngine();

    @Test
    void pricesTwoYearZeroCouponBondWithAnnualCompounding() {
        BondScheduleTerms terms = terms("2024-01-01", "2026-01-01", 1,
                BigDecimal.ZERO, new ActActIsdaDayCount());
        GeneratedCashFlowSchedule schedule = schedule(terms);

        BondPricingResult result = price(terms, schedule, date("2024-01-01"),
                "0.10", YieldCompoundingMethod.PERIODIC_NOMINAL, 1,
                new ActActIsdaDayCount(), DayCountContext.none());

        assertClose(new BigDecimal("826.44628099"), result.dirtyPriceAmount());
        assertEquals(new BigDecimal("826.45"),
                result.dirtyPriceAmount().setScale(2, RoundingMode.HALF_UP));
        assertEquals(BigDecimal.ZERO.setScale(8), result.accruedInterestAmount());
        assertClose(new BigDecimal("82.64462810"), result.dirtyPricePer100());
        assertClose(new BigDecimal("0.82644628099"), result.dirtyPricePer100().movePointLeft(2));
    }

    @Test
    void pricesZeroCouponBondWithContinuousCompounding() {
        BondScheduleTerms terms = terms("2024-01-01", "2026-01-01", 1,
                BigDecimal.ZERO, new ActActIsdaDayCount());

        BondPricingResult result = price(terms, schedule(terms), date("2024-01-01"),
                "0.10", YieldCompoundingMethod.CONTINUOUS, 1,
                new ActActIsdaDayCount(), DayCountContext.none());

        assertClose(new BigDecimal("818.73075308"), result.dirtyPriceAmount());
        assertEquals(result.dirtyPriceAmount(), result.cleanPriceAmount());
    }

    @Test
    void semiannualEightPercentCouponOnOneThousandFaceIsForty() {
        BondScheduleTerms terms = terms("2024-01-15", "2025-01-15", 2,
                new BigDecimal("0.08"), new Act365FixedDayCount());

        List<ScheduledCashFlow> flows = schedule(terms).cashFlows();

        assertEquals(2, flows.size());
        for (ScheduledCashFlow flow : flows) {
            assertEquals(0, flow.couponAmount().compareTo(new BigDecimal("40")));
        }
    }

    @Test
    void couponEqualToYieldPricesRegularBondAtPar() {
        DayCountConvention couponDayCount = new ActActIcmaDayCount();
        BondScheduleTerms terms = terms("2024-01-15", "2026-01-15", 2,
                new BigDecimal("0.08"), couponDayCount);
        GeneratedCashFlowSchedule schedule = schedule(terms);
        DayCountContext timeContext = icmaContext(schedule, 2);

        BondPricingResult result = price(terms, schedule, date("2024-01-15"),
                "0.08", YieldCompoundingMethod.PERIODIC_NOMINAL, 2,
                couponDayCount, timeContext);

        assertClose(new BigDecimal("1000.00"), result.dirtyPriceAmount());
        assertClose(new BigDecimal("100.00"), result.dirtyPricePer100());
        assertClose(BigDecimal.ONE, result.dirtyPricePer100().movePointLeft(2));
    }

    @Test
    void accruedInterestUsesCouponPeriodDayCountAndDirtyCleanIdentity() {
        BondScheduleTerms terms = terms("2024-01-15", "2025-01-15", 2,
                new BigDecimal("0.08"), new Act365FixedDayCount());
        GeneratedCashFlowSchedule schedule = schedule(terms);

        BondPricingResult result = price(terms, schedule, date("2024-04-15"),
                "0.06", YieldCompoundingMethod.PERIODIC_NOMINAL, 2,
                new Act365FixedDayCount(), DayCountContext.none());

        assertClose(new BigDecimal("20.00"), result.accruedInterestAmount());
        assertEquals(0, result.dirtyPriceAmount()
                .compareTo(result.cleanPriceAmount().add(result.accruedInterestAmount())));
        assertEquals(0, result.dirtyPricePer100()
                .compareTo(result.cleanPricePer100().add(result.accruedInterestPer100())));
    }

    @Test
    void discountsEachCashFlowFromSettlementUsingItsActualFractionalTime() {
        DayCountConvention timeDayCount = new ActActIcmaDayCount();
        BondScheduleTerms terms = terms("2024-01-15", "2026-01-15", 2,
                new BigDecimal("0.06"), timeDayCount);
        GeneratedCashFlowSchedule schedule = schedule(terms);
        LocalDate settlementDate = date("2024-04-15");
        DayCountContext timeContext = icmaContext(schedule, 2);

        BondPricingResult result = price(terms, schedule, settlementDate,
                "0.06", YieldCompoundingMethod.PERIODIC_NOMINAL, 2,
                timeDayCount, timeContext);

        double expectedDirty = 0d;
        for (ScheduledCashFlow flow : schedule.cashFlows()) {
            if (flow.adjustedPaymentDate().isAfter(settlementDate)) {
                double tau = timeDayCount.yearFraction(settlementDate,
                        flow.adjustedPaymentDate(), timeContext).doubleValue();
                expectedDirty += flow.totalCashFlow().doubleValue()
                        * Math.pow(1.0 + 0.06 / 2.0, -2.0 * tau);
            }
        }
        assertClose(BigDecimal.valueOf(expectedDirty), result.dirtyPriceAmount());
    }

    @Test
    void increasingYieldDecreasesConventionalFixedRateBondPrice() {
        DayCountConvention timeDayCount = new ActActIcmaDayCount();
        BondScheduleTerms terms = terms("2024-01-15", "2027-01-15", 2,
                new BigDecimal("0.06"), timeDayCount);
        GeneratedCashFlowSchedule schedule = schedule(terms);
        DayCountContext timeContext = icmaContext(schedule, 2);

        BondPricingResult lowerYield = price(terms, schedule, date("2024-01-15"),
                "0.04", YieldCompoundingMethod.PERIODIC_NOMINAL, 2,
                timeDayCount, timeContext);
        BondPricingResult higherYield = price(terms, schedule, date("2024-01-15"),
                "0.08", YieldCompoundingMethod.PERIODIC_NOMINAL, 2,
                timeDayCount, timeContext);

        assertTrue(lowerYield.dirtyPriceAmount().compareTo(higherYield.dirtyPriceAmount()) > 0);
    }

    @Test
    void rejectsPeriodicYieldThatMakesCompoundingBaseNonPositive() {
        BondScheduleTerms terms = terms("2024-01-01", "2025-01-01", 1,
                BigDecimal.ZERO, new ActActIsdaDayCount());

        assertThrows(IllegalArgumentException.class, () -> price(terms, schedule(terms),
                date("2024-01-01"), "-1.0", YieldCompoundingMethod.PERIODIC_NOMINAL,
                1, new ActActIsdaDayCount(), DayCountContext.none()));
    }

    private BondPricingResult price(
            BondScheduleTerms terms,
            GeneratedCashFlowSchedule schedule,
            LocalDate settlementDate,
            String annualYield,
            YieldCompoundingMethod compoundingMethod,
            int frequency,
            DayCountConvention timeDayCount,
            DayCountContext timeContext) {
        BondYieldConvention yieldConvention = new BondYieldConvention(
                compoundingMethod, frequency, timeDayCount, timeContext);
        return pricingEngine.price(new BondPricingRequest(terms, schedule, settlementDate,
                new BigDecimal(annualYield), yieldConvention, false));
    }

    private GeneratedCashFlowSchedule schedule(BondScheduleTerms terms) {
        ScheduleOptions options = new ScheduleOptions(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, false,
                CouponAmountMethod.REGULAR_PERIOD, HolidayCalendar.weekendsOnly(), null, 0);
        return scheduleEngine.generate(terms, options);
    }

    private BondScheduleTerms terms(
            String issueDate,
            String maturityDate,
            int frequency,
            BigDecimal couponRate,
            DayCountConvention dayCountConvention) {
        return new BondScheduleTerms(new BigDecimal("1000"), couponRate,
                date(issueDate), date(maturityDate), frequency, dayCountConvention,
                BusinessDayConvention.UNADJUSTED, new BigDecimal("1000"));
    }

    private DayCountContext icmaContext(GeneratedCashFlowSchedule schedule, int frequency) {
        List<ReferenceCouponPeriod> referencePeriods = schedule.cashFlows().stream()
                .flatMap(flow -> flow.referencePeriods().stream())
                .distinct()
                .toList();
        return DayCountContext.icma(frequency, referencePeriods);
    }

    private static LocalDate date(String value) {
        return LocalDate.parse(value);
    }

    private static void assertClose(BigDecimal expected, BigDecimal actual) {
        assertTrue(expected.subtract(actual).abs().compareTo(TOLERANCE) <= 0,
                () -> "Expected " + expected + " but was " + actual);
    }
}
