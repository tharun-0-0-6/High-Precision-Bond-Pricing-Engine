package performance;

import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.ReferenceCouponPeriod;
import com.bondiq.calculation.pricing.BondPricingEngine;
import com.bondiq.calculation.pricing.BondPricingRequest;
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
import com.bondiq.calculation.schedule.StubType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BatchValuationPerformanceTest {

    @Test
    void measuresBatchValuationScalingWithoutPersistence() {
        executeBatch(100);
        System.out.printf(
                "Prompt11 batch environment: os=%s %s, java=%s, processors=%d%n",
                System.getProperty("os.name"),
                System.getProperty("os.arch"),
                System.getProperty("java.version"),
                Runtime.getRuntime().availableProcessors());

        int[] bondCounts = {1, 10, 100};
        for (int bondCount : bondCounts) {
            long[] samples = new long[5];
            int cashFlowCount = 0;
            for (int sample = 0; sample < samples.length; sample++) {
                long start = System.nanoTime();
                cashFlowCount = executeBatch(bondCount);
                samples[sample] = System.nanoTime() - start;
            }
            Arrays.sort(samples);
            long medianMilliseconds = samples[samples.length / 2] / 1_000_000;
            System.out.printf(
                    "Prompt11 batch measurement: bonds=%d, cashFlows=%d, medianMs=%d, method=5-run median after JVM warmup%n",
                    bondCount, cashFlowCount, medianMilliseconds);
            assertTrue(medianMilliseconds < 30_000,
                    "Batch of " + bondCount + " bonds exceeded the measurement safety limit");
        }
    }

    private int executeBatch(int bondCount) {
        BondScheduleTerms terms = new BondScheduleTerms(
                new BigDecimal("100"),
                new BigDecimal("0.085"),
                LocalDate.of(2021, 6, 30),
                LocalDate.of(2023, 6, 30),
                2,
                new ActActIcmaDayCount(),
                BusinessDayConvention.UNADJUSTED,
                new BigDecimal("100"));
        ScheduleOptions options = new ScheduleOptions(
                ScheduleGenerationDirection.FORWARD,
                null,
                null,
                StubType.SHORT,
                StubType.SHORT,
                false,
                CouponAmountMethod.DAY_COUNT_BASED,
                HolidayCalendar.weekendsOnly(),
                null,
                0);
        GeneratedCashFlowSchedule schedule =
                new CashFlowScheduleEngine().generate(terms, options);
        List<ReferenceCouponPeriod> periods = schedule.cashFlows().stream()
                .flatMap(flow -> flow.referencePeriods().stream())
                .distinct()
                .toList();
        DayCountContext context = new DayCountContext(2, periods, false,
                LocalDate.of(2023, 6, 30));
        BondYieldConvention convention = new BondYieldConvention(
                YieldCompoundingMethod.PERIODIC_NOMINAL,
                2,
                new ActActIcmaDayCount(),
                context);
        BondPricingEngine engine = new BondPricingEngine();
        int cashFlowCount = 0;
        for (int index = 0; index < bondCount; index++) {
            BondPricingRequest request = new BondPricingRequest(
                    terms,
                    schedule,
                    LocalDate.of(2021, 6, 30),
                    new BigDecimal("0.07"),
                    convention,
                    false);
            engine.price(request);
            cashFlowCount += schedule.cashFlows().size();
        }
        return cashFlowCount;
    }
}
