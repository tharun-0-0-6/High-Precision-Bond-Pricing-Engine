package unit.daycount;

import com.bondiq.calculation.daycount.Act360DayCount;
import com.bondiq.calculation.daycount.Act365FixedDayCount;
import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.ActActIsdaDayCount;
import com.bondiq.calculation.daycount.DayCountConvention;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.ReferenceCouponPeriod;
import com.bondiq.calculation.daycount.ThirtyE360EurobondDayCount;
import com.bondiq.calculation.daycount.ThirtyE360IsdaDayCount;
import com.bondiq.calculation.daycount.Thirty360UsBondBasisDayCount;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DayCountConventionTest {

    private record ConventionCase(
            DayCountConvention convention,
            DayCountContext context,
            BigDecimal expectedFraction) {
    }

    private static void assertFraction(BigDecimal actual, long numerator, long denominator) {
        BigDecimal expected = BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), DayCountContext.DECIMAL_MATH_CONTEXT);
        assertEquals(0, actual.compareTo(expected));
    }

    private static ConventionCase fractionCase(
            DayCountConvention convention,
            DayCountContext context,
            long numerator,
            long denominator) {
        BigDecimal expected = BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), DayCountContext.DECIMAL_MATH_CONTEXT);
        return new ConventionCase(convention, context, expected);
    }

    private static void assertConventionCases(
            LocalDate startDate,
            LocalDate endDate,
            List<ConventionCase> cases) {
        for (ConventionCase testCase : cases) {
            BigDecimal actual = testCase.convention().yearFraction(startDate, endDate, testCase.context());
            assertEquals(0, actual.compareTo(testCase.expectedFraction()), testCase.convention().name());
        }
    }

    @Test
    void everyConventionCalculatesLeapDayIntervalsWithItsOwnRule() {
        assertConventionCases(date("2024-02-28"), date("2024-03-01"), List.of(
                fractionCase(new Act365FixedDayCount(), DayCountContext.none(), 2, 365),
                fractionCase(new Act360DayCount(), DayCountContext.none(), 2, 360),
                fractionCase(new ActActIsdaDayCount(), DayCountContext.none(), 2, 366),
                fractionCase(new ActActIcmaDayCount(),
                        DayCountContext.icma(2, List.of(period("2024-01-01", "2025-01-01"))), 1, 366),
                fractionCase(new Thirty360UsBondBasisDayCount(), DayCountContext.none(), 3, 360),
                fractionCase(new ThirtyE360EurobondDayCount(), DayCountContext.none(), 3, 360),
                fractionCase(new ThirtyE360IsdaDayCount(),
                        DayCountContext.withTerminationDate(date("2025-01-01")), 3, 360)));
    }

    @Test
    void everyConventionCalculatesIntervalsCrossingCalendarYearBoundary() {
        BigDecimal isdaExpected = BigDecimal.ONE
                .divide(BigDecimal.valueOf(365), DayCountContext.DECIMAL_MATH_CONTEXT)
                .add(BigDecimal.ONE.divide(BigDecimal.valueOf(366), DayCountContext.DECIMAL_MATH_CONTEXT));
        assertConventionCases(date("2023-12-31"), date("2024-01-02"), List.of(
                fractionCase(new Act365FixedDayCount(), DayCountContext.none(), 2, 365),
                fractionCase(new Act360DayCount(), DayCountContext.none(), 2, 360),
                new ConventionCase(new ActActIsdaDayCount(), DayCountContext.none(), isdaExpected),
                fractionCase(new ActActIcmaDayCount(),
                        DayCountContext.icma(2, List.of(period("2023-07-01", "2024-07-01"))), 1, 366),
                fractionCase(new Thirty360UsBondBasisDayCount(), DayCountContext.none(), 2, 360),
                fractionCase(new ThirtyE360EurobondDayCount(), DayCountContext.none(), 2, 360),
                fractionCase(new ThirtyE360IsdaDayCount(),
                        DayCountContext.withTerminationDate(date("2025-01-01")), 2, 360)));
    }

    @Test
    void everyConventionCalculatesJanuaryToFebruaryMonthEndWithItsOwnRule() {
        assertConventionCases(date("2023-01-31"), date("2023-02-28"), List.of(
                fractionCase(new Act365FixedDayCount(), DayCountContext.none(), 28, 365),
                fractionCase(new Act360DayCount(), DayCountContext.none(), 28, 360),
                fractionCase(new ActActIsdaDayCount(), DayCountContext.none(), 28, 365),
                fractionCase(new ActActIcmaDayCount(),
                        DayCountContext.icma(2, List.of(period("2023-01-31", "2024-01-31"))), 28, 730),
                fractionCase(new Thirty360UsBondBasisDayCount(), DayCountContext.none(), 28, 360),
                fractionCase(new ThirtyE360EurobondDayCount(), DayCountContext.none(), 28, 360),
                fractionCase(new ThirtyE360IsdaDayCount(),
                        DayCountContext.withTerminationDate(date("2024-01-01")), 30, 360)));
    }

    @Test
    void everyConventionReturnsZeroForSameDateAndRejectsReversedDates() {
        LocalDate date = date("2024-02-29");
        List<DayCountConvention> conventions = List.of(
                new Act365FixedDayCount(),
                new Act360DayCount(),
                new ActActIsdaDayCount(),
                new ActActIcmaDayCount(),
                new Thirty360UsBondBasisDayCount(),
                new ThirtyE360EurobondDayCount(),
                new ThirtyE360IsdaDayCount());

        for (DayCountConvention convention : conventions) {
            assertEquals(BigDecimal.ZERO, convention.yearFraction(date, date),
                    convention.name() + " should return zero for a zero-length period");
            assertThrows(IllegalArgumentException.class,
                    () -> convention.yearFraction(date, date.minusDays(1)),
                    convention.name() + " should reject a reversed period");
        }
    }

    @Nested
    class Act365Fixed {
        private final Act365FixedDayCount convention = new Act365FixedDayCount();

        @Test
        void dividesActualDaysByFixed365AcrossLeapDay() {
            assertFraction(convention.yearFraction(date("2024-02-28"), date("2024-03-01")), 2, 365);
        }

        @Test
        void returnsZeroForSameDateAndRejectsReversedDates() {
            LocalDate date = date("2024-01-01");
            assertEquals(BigDecimal.ZERO, convention.yearFraction(date, date));
            assertThrows(IllegalArgumentException.class,
                    () -> convention.yearFraction(date, date.minusDays(1)));
        }
    }

    @Nested
    class Act360 {
        private final Act360DayCount convention = new Act360DayCount();

        @Test
        void dividesActualDaysBy360AtYearBoundary() {
            assertFraction(convention.yearFraction(date("2023-12-31"), date("2024-01-02")), 2, 360);
        }

        @Test
        void handlesLeapDayAndFebruaryMonthEnd() {
            assertFraction(convention.yearFraction(date("2024-02-28"), date("2024-03-01")), 2, 360);
            assertFraction(convention.yearFraction(date("2023-01-31"), date("2023-02-28")), 28, 360);
        }

        @Test
        void handlesSameDate() {
            LocalDate date = date("2024-02-29");
            assertEquals(BigDecimal.ZERO, convention.yearFraction(date, date));
        }
    }

    @Nested
    class ActActIsda {
        private final ActActIsdaDayCount convention = new ActActIsdaDayCount();

        @Test
        void returnsOneForAFullLeapOrNonLeapCalendarYear() {
            assertEquals(0, convention.yearFraction(date("2019-01-01"), date("2020-01-01"))
                    .compareTo(BigDecimal.ONE));
            assertEquals(0, convention.yearFraction(date("2020-01-01"), date("2021-01-01"))
                    .compareTo(BigDecimal.ONE));
        }

        @Test
        void splitsAtYearBoundaryUsingEachYearsDenominator() {
            BigDecimal actual = convention.yearFraction(date("2019-12-31"), date("2020-01-02"));
            BigDecimal expected = BigDecimal.ONE.divide(BigDecimal.valueOf(365), DayCountContext.DECIMAL_MATH_CONTEXT)
                    .add(BigDecimal.ONE.divide(BigDecimal.valueOf(366), DayCountContext.DECIMAL_MATH_CONTEXT));
            assertEquals(0, actual.compareTo(expected));
        }

        @Test
        void includesLeapDayInTheLeapYearPortion() {
            assertFraction(convention.yearFraction(date("2020-02-28"), date("2020-03-01")), 2, 366);
        }
    }

    @Nested
    class ActActIcma {
        private final ActActIcmaDayCount convention = new ActActIcmaDayCount();

        @Test
        void calculatesRegularCouponPeriodUsingReferenceLengthAndFrequency() {
            DayCountContext context = DayCountContext.icma(2, List.of(
                    period("2024-02-29", "2024-08-31")));
            assertFraction(convention.yearFraction(date("2024-02-29"), date("2024-08-31"), context), 1, 2);
        }

        @Test
        void supportsPositiveNonStandardCouponFrequency() {
            DayCountContext context = DayCountContext.icma(3, List.of(
                    period("2024-01-01", "2024-05-01")));
            assertFraction(convention.yearFraction(date("2024-01-01"), date("2024-05-01"), context), 1, 3);
        }

        @Test
        void splitsAnIrregularAccrualAcrossReferencePeriods() {
            DayCountContext context = DayCountContext.icma(2, List.of(
                    period("2023-08-31", "2024-02-29"),
                    period("2024-02-29", "2024-08-31")));
            assertFraction(convention.yearFraction(date("2023-11-30"), date("2024-05-31"), context), 1, 2);
        }

        @Test
        void handlesShortAndLongIrregularCouponAccruals() {
            DayCountContext context = DayCountContext.icma(2, List.of(
                    period("2023-08-31", "2024-02-29"),
                    period("2024-02-29", "2024-08-31")));
            assertFraction(convention.yearFraction(date("2023-11-30"), date("2024-02-29"), context), 1, 4);
            assertFraction(convention.yearFraction(date("2023-08-31"), date("2024-08-31"), context), 1, 1);
        }

        @Test
        void requiresReferenceScheduleForNonZeroPeriod() {
            assertThrows(IllegalArgumentException.class,
                    () -> convention.yearFraction(date("2024-01-01"), date("2024-02-01")));
        }

        @Test
        void rejectsInvalidFrequencyAndGapsInReferenceSchedule() {
            assertThrows(IllegalArgumentException.class,
                    () -> convention.yearFraction(date("2024-01-01"), date("2024-02-01"),
                            DayCountContext.icma(0, List.of(period("2024-01-01", "2024-07-01")))));
            assertThrows(IllegalArgumentException.class,
                    () -> convention.yearFraction(date("2024-01-01"), date("2024-04-01"),
                            DayCountContext.icma(2, List.of(
                                    period("2024-01-01", "2024-02-01"),
                                    period("2024-03-01", "2024-07-01")))));
        }

        @Test
        void rejectsInvalidReferencePeriodDatesAndNullScheduleEntries() {
            assertThrows(IllegalArgumentException.class,
                    () -> new ReferenceCouponPeriod(date("2024-06-01"), date("2024-06-01")));
            assertThrows(IllegalArgumentException.class,
                    () -> DayCountContext.icma(2, java.util.Arrays.asList((ReferenceCouponPeriod) null)));
        }
    }

    @Nested
    class Thirty360UsBondBasis {
        private final Thirty360UsBondBasisDayCount convention = new Thirty360UsBondBasisDayCount();

        @Test
        void adjustsFebruaryEndAndDay31ForEndOfMonthSchedule() {
            assertFraction(convention.yearFraction(date("2024-02-29"), date("2024-03-31"),
                    DayCountContext.withEndOfMonthConvention(true)), 30, 360);
            assertFraction(convention.yearFraction(date("2024-07-31"), date("2024-08-31")), 30, 360);
        }

        @Test
        void followsNonEndOfMonthFebruaryRulesWhenExplicitlyConfigured() {
            assertFraction(convention.yearFraction(date("2023-02-28"), date("2023-03-31"),
                    DayCountContext.withEndOfMonthConvention(false)), 33, 360);
        }

        @Test
        void handlesSameDateAndFebruaryMonthEnd() {
            assertEquals(BigDecimal.ZERO, convention.yearFraction(date("2024-02-29"), date("2024-02-29")));
            assertFraction(convention.yearFraction(date("2023-01-31"), date("2023-02-28")), 28, 360);
        }
    }

    @Nested
    class ThirtyE360Eurobond {
        private final ThirtyE360EurobondDayCount convention = new ThirtyE360EurobondDayCount();

        @Test
        void adjustsDay31InBothDatesButLeavesFebruaryEndUnadjusted() {
            assertFraction(convention.yearFraction(date("2024-01-31"), date("2024-02-29")), 29, 360);
            assertFraction(convention.yearFraction(date("2024-02-29"), date("2024-03-31")), 31, 360);
        }

        @Test
        void handlesYearBoundaryAndSameDate() {
            assertFraction(convention.yearFraction(date("2023-12-31"), date("2024-01-31")), 30, 360);
            assertEquals(BigDecimal.ZERO,
                    convention.yearFraction(date("2024-01-31"), date("2024-01-31")));
        }
    }

    @Nested
    class ThirtyE360Isda {
        private final ThirtyE360IsdaDayCount convention = new ThirtyE360IsdaDayCount();

        @Test
        void adjustsFebruaryMonthEndUnlessEndIsTerminationDate() {
            LocalDate start = date("2023-01-31");
            LocalDate februaryEnd = date("2023-02-28");
            assertFraction(convention.yearFraction(start, februaryEnd,
                    DayCountContext.withTerminationDate(date("2030-01-01"))), 30, 360);
            assertFraction(convention.yearFraction(start, februaryEnd,
                    DayCountContext.withTerminationDate(februaryEnd)), 28, 360);
            assertThrows(IllegalArgumentException.class,
                    () -> convention.yearFraction(start, februaryEnd));
            assertFraction(convention.yearFraction(date("2024-01-31"), date("2024-02-29"),
                    DayCountContext.withTerminationDate(date("2024-02-29"))), 29, 360);
        }

        @Test
        void adjustsFebruaryStartAndDay31IndependentlyOfEurobondBasis() {
            assertFraction(convention.yearFraction(date("2024-02-29"), date("2024-03-31"),
                    DayCountContext.withTerminationDate(date("2025-01-01"))), 30, 360);
            assertFraction(convention.yearFraction(date("2024-01-31"), date("2024-02-29"),
                    DayCountContext.withTerminationDate(date("2025-01-01"))), 30, 360);
        }

        @Test
        void handlesSameDateAndYearBoundary() {
            assertEquals(BigDecimal.ZERO,
                    convention.yearFraction(date("2024-02-29"), date("2024-02-29")));
            assertFraction(convention.yearFraction(date("2023-12-31"), date("2024-01-31")), 30, 360);
        }
    }

    private static LocalDate date(String text) {
        return LocalDate.parse(text);
    }

    private static ReferenceCouponPeriod period(String start, String end) {
        return new ReferenceCouponPeriod(date(start), date(end));
    }
}
