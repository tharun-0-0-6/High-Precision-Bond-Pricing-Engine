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
import com.bondiq.calculation.pricing.BondRiskAnalytics;
import com.bondiq.calculation.pricing.BondRiskMetrics;
import com.bondiq.calculation.pricing.BondYieldConvention;
import com.bondiq.calculation.pricing.MarketPriceType;
import com.bondiq.calculation.pricing.PriceQuoteUnit;
import com.bondiq.calculation.pricing.PriceSensitivityResult;
import com.bondiq.calculation.pricing.YieldCompoundingMethod;
import com.bondiq.calculation.pricing.YieldToMaturityRequest;
import com.bondiq.calculation.pricing.YieldToMaturityResult;
import com.bondiq.calculation.pricing.YieldToMaturitySolver;
import com.bondiq.calculation.pricing.YtmConvergenceStatus;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.CashFlowScheduleEngine;
import com.bondiq.calculation.schedule.CouponAmountMethod;
import com.bondiq.calculation.schedule.GeneratedCashFlowSchedule;
import com.bondiq.calculation.schedule.HolidayCalendar;
import com.bondiq.calculation.schedule.ScheduleGenerationDirection;
import com.bondiq.calculation.schedule.ScheduleOptions;
import com.bondiq.calculation.schedule.StubType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BondAnalyticsTest {

    private static final BigDecimal TOLERANCE = new BigDecimal("0.0000002");
    private final CashFlowScheduleEngine scheduleEngine = new CashFlowScheduleEngine();
    private final BondPricingEngine pricingEngine = new BondPricingEngine();
    private final YieldToMaturitySolver yieldSolver = new YieldToMaturitySolver(pricingEngine);
    private final BondRiskAnalytics riskAnalytics = new BondRiskAnalytics(pricingEngine);

    @Test
    void solvesYieldFromDirtyAndCleanPricesUsingTheSamePricingInputs() {
        BondPricingRequest dirtyPriceRequest = request(
                "2024-01-15", "2029-01-15", "2024-01-15", 2, "0.08", "0.065",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);
        BigDecimal dirtyQuote = pricingEngine.price(dirtyPriceRequest).dirtyPricePer100();

        YieldToMaturityResult dirtyResult = yieldSolver.solve(yieldRequest(
                dirtyPriceRequest, dirtyQuote, MarketPriceType.DIRTY, PriceQuoteUnit.PRICE_PER_100,
                "-0.5", "0.2"));

        assertEquals(YtmConvergenceStatus.CONVERGED, dirtyResult.status());
        assertClose(new BigDecimal("0.065"), dirtyResult.annualYield().orElseThrow());
        assertTrue(dirtyResult.pricingError().orElseThrow().abs().compareTo(new BigDecimal("0.00000001")) <= 0);

        BondPricingRequest cleanPriceRequest = request(
                "2024-01-15", "2029-01-15", "2024-09-15", 2, "0.08", "0.045",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);
        BigDecimal cleanQuote = pricingEngine.price(cleanPriceRequest).cleanPricePer100();

        YieldToMaturityResult cleanResult = yieldSolver.solve(yieldRequest(
                cleanPriceRequest, cleanQuote, MarketPriceType.CLEAN, PriceQuoteUnit.PRICE_PER_100,
                "-0.5", "0.2"));

        assertEquals(YtmConvergenceStatus.CONVERGED, cleanResult.status());
        assertClose(new BigDecimal("0.045"), cleanResult.annualYield().orElseThrow());
    }

    @Test
    void reportsNonConvergenceWithoutReturningAnArbitraryYield() {
        BondPricingRequest request = request(
                "2024-01-15", "2029-01-15", "2024-01-15", 2, "0.08", "0.05",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);

        YieldToMaturityResult result = yieldSolver.solve(yieldRequest(
                request, new BigDecimal("1000"), MarketPriceType.DIRTY, PriceQuoteUnit.PRICE_PER_100,
                "0.1", "0.2"));

        assertEquals(YtmConvergenceStatus.NOT_BRACKETED, result.status());
        assertEquals(Optional.empty(), result.annualYield());
        assertTrue(result.pricingError().isPresent());
    }

    @Test
    void reportsIterationLimitWithoutReturningAnUnconvergedYield() {
        BondPricingRequest pricingRequest = request(
                "2024-01-15", "2029-01-15", "2024-01-15", 2, "0.08", "0.05",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);
        YieldToMaturityRequest solveRequest = new YieldToMaturityRequest(
                pricingRequest, pricingEngine.price(pricingRequest).dirtyPricePer100(),
                MarketPriceType.DIRTY, PriceQuoteUnit.PRICE_PER_100,
                new BigDecimal("-0.5"), new BigDecimal("0.2"),
                new BigDecimal("0.00000001"), 1);

        YieldToMaturityResult result = yieldSolver.solve(solveRequest);

        assertEquals(YtmConvergenceStatus.MAX_ITERATIONS, result.status());
        assertEquals(Optional.empty(), result.annualYield());
        assertTrue(result.pricingError().isPresent());
    }

    @Test
    void rejectsNonPositiveObservedMarketPrice() {
        BondPricingRequest pricingRequest = request(
                "2024-01-15", "2029-01-15", "2024-01-15", 2, "0.08", "0.05",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);

        assertThrows(IllegalArgumentException.class, () -> yieldRequest(
                pricingRequest, BigDecimal.ZERO, MarketPriceType.DIRTY, PriceQuoteUnit.PRICE_PER_100,
                "0", "0.2"));
    }

    @Test
    void solvesZeroAndNegativeYieldCases() {
        for (String yield : List.of("0", "-0.04")) {
            BondPricingRequest request = request(
                    "2024-01-15", "2028-01-15", "2024-01-15", 2, "0.06", yield,
                    new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);
            BigDecimal dirtyQuote = pricingEngine.price(request).dirtyPricePer100();

            YieldToMaturityResult result = yieldSolver.solve(yieldRequest(
                    request, dirtyQuote, MarketPriceType.DIRTY, PriceQuoteUnit.PRICE_PER_100,
                    "-0.5", "0.2"));

            assertEquals(YtmConvergenceStatus.CONVERGED, result.status());
            assertClose(new BigDecimal(yield), result.annualYield().orElseThrow());
        }
    }

    @Test
    void solvesZeroCouponYieldAndReturnsPerHundredQuote() {
        BondPricingRequest request = request(
                "2024-01-01", "2026-01-01", "2024-01-01", 1, "0", "0.10",
                new ActActIsdaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 1, false);
        BigDecimal dirtyQuote = pricingEngine.price(request).dirtyPricePer100();

        YieldToMaturityResult result = yieldSolver.solve(yieldRequest(
                request, dirtyQuote, MarketPriceType.DIRTY, PriceQuoteUnit.PRICE_PER_100,
                "0.01", "0.2"));

        assertEquals(YtmConvergenceStatus.CONVERGED, result.status());
        assertClose(new BigDecimal("0.10"), result.annualYield().orElseThrow());
    }

    @Test
    void matchesOpenGammaStrataRegularPeriodicDirtyPriceReferenceCase() {
        BondPricingRequest request = request(
                "2021-06-30", "2023-06-30", "2021-06-30", 2, "0.085", "0.07",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false,
                BusinessDayConvention.UNADJUSTED, new BigDecimal("100"));

        BigDecimal modelPricePer100 = pricingEngine.price(request).dirtyPricePer100();
        assertClose(new BigDecimal("102.75480941"), modelPricePer100);
        YieldToMaturityResult result = yieldSolver.solve(yieldRequest(
                request, new BigDecimal("102.75480941"), MarketPriceType.DIRTY,
                PriceQuoteUnit.PRICE_PER_100, "0.03", "0.12"));

        assertEquals(YtmConvergenceStatus.CONVERGED, result.status());
        assertClose(new BigDecimal("0.07"), result.annualYield().orElseThrow());
    }

    @Test
    void calculatesZeroCouponDurationAndConvexityForPeriodicCompounding() {
        BondPricingRequest request = request(
                "2024-01-01", "2026-01-01", "2024-01-01", 1, "0", "0.10",
                new ActActIsdaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 1, false);

        BondRiskMetrics result = riskAnalytics.calculate(request);

        assertClose(new BigDecimal("2"), result.macaulayDuration());
        assertClose(new BigDecimal("1.81818182"), result.modifiedDuration());
        assertClose(new BigDecimal("4.95867769"), result.convexity());
    }

    @Test
    void usesContinuousCompoundingDurationAndConvexityDefinitions() {
        BondPricingRequest request = request(
                "2024-01-01", "2026-01-01", "2024-01-01", 1, "0", "0.10",
                new ActActIsdaDayCount(), YieldCompoundingMethod.CONTINUOUS, 1, false);

        BondRiskMetrics result = riskAnalytics.calculate(request);

        assertClose(new BigDecimal("2"), result.macaulayDuration());
        assertClose(new BigDecimal("2"), result.modifiedDuration());
        assertClose(new BigDecimal("4"), result.convexity());
    }

    @Test
    void handlesIrregularSchedulesAndNumericalDerivativeStepStability() {
        BondPricingRequest request = request(
                "2024-01-15", "2026-03-15", "2024-04-15", 2, "0.06", "0.05",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);

        BondRiskMetrics analytic = riskAnalytics.calculate(request);
        BondRiskMetrics defaultStep = riskAnalytics.calculateWithFiniteDifferences(request);
        BondRiskMetrics widerStep = riskAnalytics.calculateWithFiniteDifferences(
                request, new BigDecimal("0.0005"));
        BigDecimal cleanQuote = pricingEngine.price(request).cleanPricePer100();
        YieldToMaturityResult yieldResult = yieldSolver.solve(yieldRequest(
                request, cleanQuote, MarketPriceType.CLEAN, PriceQuoteUnit.PRICE_PER_100,
                "-0.2", "0.2"));

        assertTrue(analytic.macaulayDuration().signum() > 0);
        assertTrue(analytic.convexity().signum() > 0);
        assertEquals(YtmConvergenceStatus.CONVERGED, yieldResult.status());
        assertClose(new BigDecimal("0.05"), yieldResult.annualYield().orElseThrow());
        assertClose(analytic.modifiedDuration(), defaultStep.modifiedDuration());
        assertClose(analytic.convexity(), defaultStep.convexity());
        assertNumericallyClose(defaultStep.modifiedDuration(), widerStep.modifiedDuration());
        assertNumericallyClose(defaultStep.convexity(), widerStep.convexity());
    }

    @Test
    void reportsApproximateAndActualYieldSensitivitySeparately() {
        BondPricingRequest request = request(
                "2024-01-15", "2028-01-15", "2024-01-15", 2, "0.06", "0.05",
                new ActActIcmaDayCount(), YieldCompoundingMethod.PERIODIC_NOMINAL, 2, false);

        PriceSensitivityResult result = riskAnalytics.calculatePriceSensitivity(
                request, new BigDecimal("0.01"));

        assertTrue(result.approximateRelativeChange().signum() < 0);
        assertTrue(result.actualRelativeChange().signum() < 0);
        assertTrue(result.approximateRelativeChange().subtract(result.actualRelativeChange())
                .abs().compareTo(new BigDecimal("0.0001")) < 0);
        assertFalse(result.approximateChangeAmount().equals(result.actualChangeAmount()));
    }

    private YieldToMaturityRequest yieldRequest(
            BondPricingRequest request,
            BigDecimal quote,
            MarketPriceType priceType,
            PriceQuoteUnit quoteUnit,
            String lowerYield,
            String upperYield) {
        return new YieldToMaturityRequest(request, quote, priceType, quoteUnit,
                new BigDecimal(lowerYield), new BigDecimal(upperYield),
                new BigDecimal("0.00000001"), 100);
    }

    private BondPricingRequest request(
            String issueDate,
            String maturityDate,
            String settlementDate,
            int frequency,
            String coupon,
            String yield,
            DayCountConvention dayCount,
            YieldCompoundingMethod compoundingMethod,
            int yieldFrequency,
            boolean endOfMonth) {
        return request(issueDate, maturityDate, settlementDate, frequency, coupon, yield,
                dayCount, compoundingMethod, yieldFrequency, endOfMonth,
                BusinessDayConvention.UNADJUSTED, new BigDecimal("1000"));
    }

    private BondPricingRequest request(
            String issueDate,
            String maturityDate,
            String settlementDate,
            int frequency,
            String coupon,
            String yield,
            DayCountConvention dayCount,
            YieldCompoundingMethod compoundingMethod,
            int yieldFrequency,
            boolean endOfMonth,
            BusinessDayConvention businessDayConvention,
            BigDecimal faceValue) {
        LocalDate issue = LocalDate.parse(issueDate);
        LocalDate maturity = LocalDate.parse(maturityDate);
        BondScheduleTerms terms = new BondScheduleTerms(faceValue, new BigDecimal(coupon),
                issue, maturity, frequency, dayCount, businessDayConvention, faceValue);
        ScheduleOptions options = new ScheduleOptions(ScheduleGenerationDirection.FORWARD,
                null, null, StubType.SHORT, StubType.SHORT, endOfMonth,
                CouponAmountMethod.DAY_COUNT_BASED, HolidayCalendar.weekendsOnly(), null, 0);
        GeneratedCashFlowSchedule schedule = scheduleEngine.generate(terms, options);
        List<ReferenceCouponPeriod> periods = schedule.cashFlows().stream()
                .flatMap(flow -> flow.referencePeriods().stream())
                .distinct()
                .toList();
        DayCountContext context = dayCount instanceof ActActIcmaDayCount
                ? DayCountContext.icma(frequency, periods)
                : DayCountContext.none();
        BondYieldConvention convention = new BondYieldConvention(
                compoundingMethod, yieldFrequency, dayCount, context);
        return new BondPricingRequest(terms, schedule, LocalDate.parse(settlementDate),
                new BigDecimal(yield), convention, endOfMonth);
    }

    private static void assertClose(BigDecimal expected, BigDecimal actual) {
        assertTrue(expected.subtract(actual).abs().compareTo(TOLERANCE) <= 0,
                () -> "Expected " + expected + " but was " + actual);
    }

    private static void assertNumericallyClose(BigDecimal expected, BigDecimal actual) {
        assertTrue(expected.subtract(actual).abs().compareTo(new BigDecimal("0.000002")) <= 0,
                () -> "Expected " + expected + " but was " + actual);
    }
}
