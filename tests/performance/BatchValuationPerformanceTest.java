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

        int[] bondCounts = {1, 10, 100, 1_000};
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
        BondPricingEngine engine = new BondPricingEngine();
        CashFlowScheduleEngine scheduleEngine = new CashFlowScheduleEngine();
        int[] frequencies = {1, 2, 4};
        int cashFlowCount = 0;
        for (int index = 0; index < bondCount; index++) {
            LocalDate issueDate = LocalDate.of(2020 + index % 5, 6, 30);
            LocalDate maturityDate = issueDate.plusYears(1 + index % 10);
            int frequency = frequencies[index % frequencies.length];
            BigDecimal faceValue = new BigDecimal("1000")
                    .add(BigDecimal.valueOf(index * 10L));
            BigDecimal couponRate = new BigDecimal("0.02")
                    .add(new BigDecimal("0.003").multiply(BigDecimal.valueOf(index % 15)));
            BondScheduleTerms terms = new BondScheduleTerms(
                    faceValue,
                    couponRate,
                    issueDate,
                    maturityDate,
                    frequency,
                    new ActActIcmaDayCount(),
                    BusinessDayConvention.UNADJUSTED,
                    faceValue);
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
            GeneratedCashFlowSchedule schedule = scheduleEngine.generate(terms, options);
            List<ReferenceCouponPeriod> periods = schedule.cashFlows().stream()
                    .flatMap(flow -> flow.referencePeriods().stream())
                    .distinct()
                    .toList();
            DayCountContext context = new DayCountContext(
                    frequency, periods, false, maturityDate);
            BondYieldConvention convention = new BondYieldConvention(
                    YieldCompoundingMethod.PERIODIC_NOMINAL,
                    frequency,
                    new ActActIcmaDayCount(),
                    context);
            BondPricingRequest request = new BondPricingRequest(
                    terms,
                    schedule,
                    issueDate,
                    new BigDecimal("0.01")
                            .add(new BigDecimal("0.004").multiply(
                                    BigDecimal.valueOf(index % 20))),
                    convention,
                    false);
            engine.price(request);
            cashFlowCount += schedule.cashFlows().size();
        }
        return cashFlowCount;
    }
}
