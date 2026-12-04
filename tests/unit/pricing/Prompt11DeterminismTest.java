package unit.pricing;

import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.DayCountContext;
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
import com.bondiq.calculation.schedule.StubType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Prompt11DeterminismTest {

    @Test
    void identicalInputsProduceBitwiseDecimalOutputs() {
        BondPricingRequest request = request();
        BondPricingEngine engine = new BondPricingEngine();

        BondPricingResult first = engine.price(request);
        for (int run = 0; run < 25; run++) {
            assertEquals(first, engine.price(request));
        }
    }

    @Test
    void dirtyCleanAccruedIdentityAndPositiveCashFlowsArePreserved() {
        BondPricingRequest request = request();
        BondPricingResult result = new BondPricingEngine().price(request);

        assertEquals(0, result.dirtyPriceAmount().compareTo(
                result.cleanPriceAmount().add(result.accruedInterestAmount())));
        assertEquals(0, result.dirtyPricePer100().compareTo(
                result.cleanPricePer100().add(result.accruedInterestPer100())));
        assertTrue(result.dirtyPricePer100().signum() > 0);
        assertTrue(request.cashFlowSchedule().cashFlows().size() >= 2);
    }

    private BondPricingRequest request() {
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
        var periods = schedule.cashFlows().stream()
                .flatMap(flow -> flow.referencePeriods().stream())
                .distinct()
                .toList();
        DayCountContext context = new DayCountContext(
                2, periods, false, LocalDate.of(2023, 6, 30));
        BondYieldConvention convention = new BondYieldConvention(
                YieldCompoundingMethod.PERIODIC_NOMINAL,
                2,
                new ActActIcmaDayCount(),
                context);
        return new BondPricingRequest(
                terms,
                schedule,
                LocalDate.of(2021, 6, 30),
                new BigDecimal("0.07"),
                convention,
                false);
    }
}
