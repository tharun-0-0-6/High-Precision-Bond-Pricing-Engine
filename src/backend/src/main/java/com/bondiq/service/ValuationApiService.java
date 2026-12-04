package com.bondiq.service;

import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.daycount.ReferenceCouponPeriod;
import com.bondiq.calculation.pricing.BondPricingEngine;
import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.calculation.pricing.BondPricingResult;
import com.bondiq.calculation.pricing.BondRiskAnalytics;
import com.bondiq.calculation.pricing.BondRiskMetrics;
import com.bondiq.calculation.pricing.BondYieldConvention;
import com.bondiq.calculation.pricing.MarketPriceType;
import com.bondiq.calculation.pricing.PriceQuoteUnit;
import com.bondiq.calculation.pricing.YieldToMaturityRequest;
import com.bondiq.calculation.pricing.YieldToMaturitySolver;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.CashFlowScheduleEngine;
import com.bondiq.calculation.schedule.DayCountConventionResolver;
import com.bondiq.calculation.schedule.GeneratedCashFlowSchedule;
import com.bondiq.calculation.schedule.ScheduleOptions;
import com.bondiq.dto.DayCountContextRequest;
import com.bondiq.dto.PriceValuationRequest;
import com.bondiq.dto.PriceValuationResponse;
import com.bondiq.dto.ReferenceCouponPeriodRequest;
import com.bondiq.dto.RiskValuationRequest;
import com.bondiq.dto.RiskValuationResponse;
import com.bondiq.dto.ValuationInputsRequest;
import com.bondiq.dto.ValuationResponse;
import com.bondiq.dto.YtmValuationRequest;
import com.bondiq.dto.YtmValuationResponse;
import com.bondiq.dto.BatchValuationRequest;
import com.bondiq.dto.BatchValuationResponse;
import com.bondiq.entity.Bond;
import com.bondiq.entity.BondTerms;
import com.bondiq.entity.MarketObservation;
import com.bondiq.entity.Valuation;
import com.bondiq.exception.ResourceNotFoundException;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.BondTermsRepository;
import com.bondiq.repository.MarketObservationRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ValuationApiService {

    private final BondRepository bondRepository;
    private final BondTermsRepository bondTermsRepository;
    private final MarketObservationRepository marketObservationRepository;
    private final ValuationPersistenceService valuationPersistenceService;
    private final BondPricingEngine pricingEngine = new BondPricingEngine();
    private final YieldToMaturitySolver yieldSolver = new YieldToMaturitySolver(pricingEngine);
    private final BondRiskAnalytics riskAnalytics = new BondRiskAnalytics(pricingEngine);
    private final CashFlowScheduleEngine scheduleEngine = new CashFlowScheduleEngine();

    public ValuationApiService(BondRepository bondRepository,
                               BondTermsRepository bondTermsRepository,
                               MarketObservationRepository marketObservationRepository,
                               ValuationPersistenceService valuationPersistenceService) {
        this.bondRepository = bondRepository;
        this.bondTermsRepository = bondTermsRepository;
        this.marketObservationRepository = marketObservationRepository;
        this.valuationPersistenceService = valuationPersistenceService;
    }
    public PriceValuationResponse price(PriceValuationRequest request) {
        ValuationPreparation preparation = prepare(request.valuation(), request.annualYieldDecimal());
        BondPricingResult result = pricingEngine.price(preparation.pricingRequest());
        Valuation valuation = persist(preparation, request.annualYieldDecimal(), result);
        return new PriceValuationResponse(valuationResponse(valuation),
                result.dirtyPriceAmount(), result.cleanPriceAmount(), result.accruedInterestAmount());
    }
    public YtmValuationResponse solveYtm(YtmValuationRequest request) {
        ValuationPreparation preparation = prepare(request.valuation(), BigDecimal.ZERO);
        var result = yieldSolver.solve(new YieldToMaturityRequest(
                preparation.pricingRequest(),
                request.observedMarketPrice(),
                request.marketPriceType(),
                request.quoteUnit(),
                request.lowerYieldBound(),
                request.upperYieldBound(),
                request.priceTolerance(),
                request.maxIterations()));
        ValuationResponse savedValuation = null;
        BigDecimal annualYield = result.annualYield().orElse(null);
        if (annualYield != null) {
            BondPricingRequest pricedRequest = withYield(preparation.pricingRequest(), annualYield);
            BondPricingResult price = pricingEngine.price(pricedRequest);
            savedValuation = valuationResponse(persist(preparation, annualYield, price));
        }
        return new YtmValuationResponse(result.status(), annualYield, result.quoteUnit().name(),
                result.targetDirtyPrice(), result.modelDirtyPrice().orElse(null),
                result.pricingError().orElse(null), result.iterations(), savedValuation);
    }
    public RiskValuationResponse risk(RiskValuationRequest request) {
        ValuationPreparation preparation = prepare(request.valuation(), request.annualYieldDecimal());
        BondPricingResult price = pricingEngine.price(preparation.pricingRequest());
        BondRiskMetrics metrics = request.derivativeStep() == null
                ? riskAnalytics.calculate(preparation.pricingRequest())
                : riskAnalytics.calculateWithFiniteDifferences(
                        preparation.pricingRequest(), request.derivativeStep());
        var sensitivity = request.yieldChange() == null
                ? null
                : riskAnalytics.calculatePriceSensitivity(
                        preparation.pricingRequest(), request.yieldChange());
        persist(preparation, request.annualYieldDecimal(), price);
        return new RiskValuationResponse(metrics.macaulayDuration(), metrics.modifiedDuration(),
                metrics.convexity(), metrics.dirtyPriceAmount(), metrics.dirtyPricePer100(),
                sensitivity == null ? null : price.dirtyPriceAmount().add(sensitivity.actualChangeAmount()),
                sensitivity == null ? null : price.dirtyPricePer100().add(sensitivity.actualChangePer100()),
                request.derivativeStep(), request.yieldChange(),
                sensitivity == null ? null : sensitivity.approximateRelativeChange(),
                sensitivity == null ? null : sensitivity.actualRelativeChange(),
                sensitivity == null ? null : sensitivity.approximateChangeAmount(),
                sensitivity == null ? null : sensitivity.actualChangeAmount(),
                sensitivity == null ? null : sensitivity.approximateChangePer100(),
                sensitivity == null ? null : sensitivity.actualChangePer100());
    }

    public BatchValuationResponse batch(BatchValuationRequest request) {
        java.util.ArrayList<PriceValuationResponse> successes = new java.util.ArrayList<>();
        java.util.ArrayList<BatchValuationResponse.BatchValuationError> rejected = new java.util.ArrayList<>();
        for (int index = 0; index < request.valuations().size(); index++) {
            PriceValuationRequest item = request.valuations().get(index);
            try {
                successes.add(price(item));
            } catch (RuntimeException exception) {
                String detail = exception.getMessage();
                if (detail == null || detail.isBlank()) detail = exception.getClass().getSimpleName();
                rejected.add(new BatchValuationResponse.BatchValuationError(
                        index, item.valuation().bondId(), detail));
            }
        }
        return new BatchValuationResponse(request.valuations().size(), successes.size(),
                rejected.size(), List.copyOf(successes), List.copyOf(rejected));
    }

    private ValuationPreparation prepare(ValuationInputsRequest input, BigDecimal annualYield) {
        Bond bond = bondRepository.findById(input.bondId())
                .orElseThrow(() -> new ResourceNotFoundException("Bond " + input.bondId() + " was not found"));
        BondTerms terms = input.termsVersion() == null
                ? bond.getCurrentTerms()
                : bondTermsRepository.findByBond_BondIdAndVersionNumber(input.bondId(), input.termsVersion())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Terms version " + input.termsVersion() + " for bond " + input.bondId() + " was not found"));
        if (input.valuationDate().isAfter(input.settlementDate())) {
            throw new IllegalArgumentException("Valuation date must not be after settlement date");
        }
        if (input.settlementDate().isBefore(terms.getIssueDate())
                || input.settlementDate().isAfter(terms.getMaturityDate())) {
            throw new IllegalArgumentException("Settlement date must be on or after issue and on or before maturity");
        }

        BondScheduleTerms scheduleTerms = new BondScheduleTerms(terms.getFaceValue(),
                terms.getCouponRateDecimal(), terms.getIssueDate(), terms.getMaturityDate(),
                terms.getCouponFrequency(), DayCountConventionResolver.fromCode(terms.getDayCountConvention()),
                BusinessDayConvention.fromCode(terms.getBusinessDayConvention()), terms.getRedemptionAmount());
        ScheduleOptions scheduleOptions = ScheduleRequestMapper.toOptions(
                input.scheduleOptions(), input.settlementDate());
        GeneratedCashFlowSchedule schedule = scheduleEngine.generate(scheduleTerms, scheduleOptions);
        if (!input.settlementDate().equals(schedule.settlementDate())) {
            throw new IllegalArgumentException(
                    "Schedule trade date and settlement lag must produce the requested settlement date");
        }

        var timeDayCountConvention = DayCountConventionResolver.fromCode(
                input.yieldTimeDayCountConvention());
        DayCountContext timeContext = timeContext(input.yieldTimeDayCountContext(),
                schedule, terms, input.yieldFrequencyPerYear(), Boolean.TRUE.equals(
                        input.scheduleOptions() == null ? null : input.scheduleOptions().endOfMonth()));
        BondYieldConvention convention = new BondYieldConvention(input.yieldCompounding(),
                input.yieldFrequencyPerYear(), timeDayCountConvention, timeContext);
        BondPricingRequest pricingRequest = new BondPricingRequest(scheduleTerms, schedule,
                input.settlementDate(), annualYield, convention,
                Boolean.TRUE.equals(input.scheduleOptions() == null
                        ? null : input.scheduleOptions().endOfMonth()));
        Long marketObservationId = input.marketObservationId();
        if (marketObservationId != null) {
            MarketObservation observation = marketObservationRepository.findById(marketObservationId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Market observation " + marketObservationId + " was not found"));
            if (!bond.getBondId().equals(observation.getBond().getBondId())
                    || !bond.getCurrency().equals(observation.getCurrency())) {
                throw new IllegalArgumentException(
                        "Market observation must belong to the valued bond and use its currency");
            }
        }
        return new ValuationPreparation(terms, bond, input.valuationDate(),
                marketObservationId, pricingRequest);
    }

    private DayCountContext timeContext(DayCountContextRequest request,
                                        GeneratedCashFlowSchedule schedule,
                                        BondTerms terms,
                                        int yieldFrequency,
                                        boolean endOfMonth) {
        if (request != null) {
            List<ReferenceCouponPeriod> periods = request.referenceCouponPeriods().stream()
                    .map(this::referencePeriod).toList();
            return new DayCountContext(request.couponFrequency() == null
                    ? yieldFrequency : request.couponFrequency(),
                    periods,
                    request.endOfMonthConvention() == null
                            ? endOfMonth : request.endOfMonthConvention(),
                    request.terminationDate() == null ? terms.getMaturityDate() : request.terminationDate());
        }
        List<ReferenceCouponPeriod> schedulePeriods = schedule.cashFlows().stream()
                .flatMap(flow -> flow.referencePeriods().stream())
                .distinct()
                .toList();
        return new DayCountContext(yieldFrequency, schedulePeriods,
                endOfMonth, terms.getMaturityDate());
    }

    private ReferenceCouponPeriod referencePeriod(ReferenceCouponPeriodRequest request) {
        return new ReferenceCouponPeriod(request.startDate(), request.endDate());
    }

    private Valuation persist(ValuationPreparation preparation,
                              BigDecimal annualYield,
                              BondPricingResult result) {
        BondPricingRequest pricingRequest = withYield(preparation.pricingRequest(), annualYield);
        return valuationPersistenceService.persistValuation(preparation.terms().getId(),
                preparation.marketObservationId(), preparation.valuationDate(),
                preparation.bond().getCurrency(), pricingRequest, result);
    }

    private BondPricingRequest withYield(BondPricingRequest request, BigDecimal annualYield) {
        return new BondPricingRequest(request.bondTerms(), request.cashFlowSchedule(),
                request.settlementDate(), annualYield, request.yieldConvention(),
                request.endOfMonthConvention());
    }

    private ValuationResponse valuationResponse(Valuation valuation) {
        return new ValuationResponse(valuation.getId(), valuation.getBond().getBondId(),
                valuation.getBondTerms().getVersionNumber(),
                valuation.getMarketObservation() == null ? null : valuation.getMarketObservation().getId(),
                valuation.getValuationDate(), valuation.getSettlementDate(),
                valuation.getMarketYieldDecimal(), valuation.getCleanPricePer100(),
                valuation.getDirtyPricePer100(), valuation.getAccruedInterestPer100(),
                valuation.getCurrency(), valuation.getCreatedAt());
    }
}
