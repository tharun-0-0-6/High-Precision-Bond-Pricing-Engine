package com.bondiq.service;

import com.bondiq.dto.PortfolioHoldingResponse;
import com.bondiq.dto.PortfolioHoldingRequest;
import com.bondiq.dto.PortfolioPositionValuationResponse;
import com.bondiq.dto.PortfolioRequest;
import com.bondiq.dto.PortfolioResponse;
import com.bondiq.dto.PortfolioValuationResponse;
import com.bondiq.entity.Bond;
import com.bondiq.entity.Portfolio;
import com.bondiq.entity.PortfolioBond;
import com.bondiq.entity.Valuation;
import com.bondiq.exception.ResourceNotFoundException;
import com.bondiq.persistence.CsvStorageService;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.PortfolioRepository;
import com.bondiq.repository.ValuationRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import com.bondiq.calculation.pricing.BondPricingEngine;
import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.calculation.pricing.BondRiskAnalytics;
import com.bondiq.calculation.pricing.BondYieldConvention;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.CashFlowScheduleEngine;
import com.bondiq.calculation.schedule.DayCountConventionResolver;
import com.bondiq.calculation.schedule.ScheduleOptions;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.entity.BondTerms;

@Service
public class PortfolioApiService {

    private static final MathContext CALCULATION_CONTEXT = MathContext.DECIMAL128;

    private final PortfolioRepository portfolioRepository;
    private final BondRepository bondRepository;
    private final ValuationRepository valuationRepository;
    private final CsvStorageService storage;

    public PortfolioApiService(PortfolioRepository portfolioRepository,
                               BondRepository bondRepository,
                               ValuationRepository valuationRepository,
                               CsvStorageService storage) {
        this.portfolioRepository = portfolioRepository;
        this.bondRepository = bondRepository;
        this.valuationRepository = valuationRepository;
        this.storage = storage;
    }
    public List<PortfolioResponse> findAll() {
        return portfolioRepository.findAll().stream().map(this::response).toList();
    }
    public PortfolioResponse create(PortfolioRequest request) {
        return storage.transaction(() -> createInTransaction(request));
    }

    public PortfolioResponse addHolding(Long portfolioId, PortfolioHoldingRequest request) {
        return storage.transaction(() -> {
            Portfolio portfolio = portfolioRepository.findById(portfolioId)
                    .orElseThrow(() -> new ResourceNotFoundException("Portfolio " + portfolioId + " was not found"));
            Bond bond = bondRepository.findById(request.bondId())
                    .orElseThrow(() -> new ResourceNotFoundException("Bond " + request.bondId() + " was not found"));
            if (!portfolio.getBaseCurrency().equals(bond.getCurrency())) {
                throw new IllegalArgumentException("Portfolio base currency must match the bond currency");
            }
            portfolio.addBond(bond, request.faceValueHeld());
            return response(portfolioRepository.save(portfolio));
        });
    }

    public PortfolioResponse updateHolding(Long portfolioId, String bondId, PortfolioHoldingRequest request) {
        return storage.transaction(() -> {
            Portfolio portfolio = portfolioRepository.findById(portfolioId)
                    .orElseThrow(() -> new ResourceNotFoundException("Portfolio " + portfolioId + " was not found"));
            if (!bondId.equals(request.bondId())) {
                throw new IllegalArgumentException("Holding bondId must match the path bondId");
            }
            PortfolioBond existing = portfolio.getHoldings().stream()
                    .filter(holding -> holding.getBond().getBondId().equals(bondId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Bond " + bondId + " is not held by portfolio " + portfolioId));
            portfolio.removeBond(bondId);
            storage.removePortfolioHolding(portfolio, bondId);
            portfolio.addBond(existing.getBond(), request.faceValueHeld());
            return response(portfolioRepository.save(portfolio));
        });
    }

    public PortfolioResponse removeHolding(Long portfolioId, String bondId) {
        return storage.transaction(() -> {
            Portfolio portfolio = portfolioRepository.findById(portfolioId)
                    .orElseThrow(() -> new ResourceNotFoundException("Portfolio " + portfolioId + " was not found"));
            if (!portfolio.removeBond(bondId)) {
                throw new ResourceNotFoundException("Bond " + bondId + " is not held by portfolio " + portfolioId);
            }
            storage.removePortfolioHolding(portfolio, bondId);
            portfolioRepository.save(portfolio);
            storage.markDirty("portfolios");
            return response(portfolio);
        });
    }

    private PortfolioResponse createInTransaction(PortfolioRequest request) {
        Portfolio portfolio = new Portfolio(request.name(), request.baseCurrency(),
                request.description(), Instant.now());
        for (var requestedHolding : request.holdings()) {
            Bond bond = bondRepository.findById(requestedHolding.bondId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Bond " + requestedHolding.bondId() + " was not found"));
            if (!portfolio.getBaseCurrency().equals(bond.getCurrency())) {
                throw new IllegalArgumentException(
                        "Portfolio base currency must match every holding; currency conversion is not configured");
            }
            portfolio.addBond(bond, requestedHolding.faceValueHeld());
        }
        return response(portfolioRepository.save(portfolio));
    }
    public PortfolioValuationResponse valuation(Long portfolioId, LocalDate asOfDate) {
        Portfolio portfolio = portfolioRepository.findById(portfolioId)
                .orElseThrow(() -> new ResourceNotFoundException("Portfolio " + portfolioId + " was not found"));
        List<PortfolioPositionValuationResponse> positions = portfolio.getHoldings().stream()
                .map(holding -> valueHolding(holding, portfolio, asOfDate))
                .toList();
        BigDecimal total = positions.stream()
                .map(PortfolioPositionValuationResponse::marketValue)
                .reduce(BigDecimal.ZERO, (left, right) -> left.add(right, CALCULATION_CONTEXT));
        BigDecimal totalModifiedDuration = positions.stream()
                .filter(position -> position.modifiedDuration() != null)
                .map(position -> position.marketValue().multiply(position.modifiedDuration(), CALCULATION_CONTEXT))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(total.signum() == 0 ? BigDecimal.ONE : total, 12, java.math.RoundingMode.HALF_UP);
        return new PortfolioValuationResponse(portfolioId, portfolio.getBaseCurrency(),
                asOfDate, total, total.signum() == 0 ? null : totalModifiedDuration, positions);
    }

    private PortfolioPositionValuationResponse valueHolding(
            PortfolioBond holding, Portfolio portfolio, LocalDate asOfDate) {
        if (!portfolio.getBaseCurrency().equals(holding.getCurrency())) {
            throw new IllegalArgumentException(
                    "Portfolio contains a currency that differs from its base currency; conversion is not configured");
        }
        Valuation valuation = valuationRepository
                .findAllByBondTerms_Bond_BondIdOrderByValuationDateDesc(holding.getBond().getBondId())
                .stream()
                .filter(candidate -> !candidate.getValuationDate().isAfter(asOfDate))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No valuation exists for bond " + holding.getBond().getBondId()
                                + " on or before " + asOfDate));
        BigDecimal marketValue = holding.getFaceValueHeld()
                .multiply(valuation.getDirtyPricePer100(), CALCULATION_CONTEXT)
                .movePointLeft(2);
        return new PortfolioPositionValuationResponse(holding.getBond().getBondId(),
                holding.getFaceValueHeld(), valuation.getDirtyPricePer100(), marketValue,
                valuation.getCurrency(), valuation.getId(), valuation.getValuationDate(),
                calculateModifiedDuration(valuation));
    }

    private BigDecimal calculateModifiedDuration(Valuation valuation) {
        try {
            BondTerms terms = valuation.getBondTerms();
            BondScheduleTerms scheduleTerms = new BondScheduleTerms(
                    terms.getFaceValue(), terms.getCouponRateDecimal(), terms.getIssueDate(),
                    terms.getMaturityDate(), terms.getCouponFrequency(),
                    DayCountConventionResolver.fromCode(terms.getDayCountConvention()),
                    BusinessDayConvention.fromCode(terms.getBusinessDayConvention()),
                    terms.getRedemptionAmount());
            ScheduleOptions options = ScheduleOptions.defaults();
            var schedule = new CashFlowScheduleEngine().generate(scheduleTerms, options);
            DayCountContext context = new DayCountContext(
                    scheduleTerms.couponFrequency(),
                    schedule.cashFlows().stream().flatMap(flow -> flow.referencePeriods().stream()).distinct().toList(),
                    false, terms.getMaturityDate());
            BondYieldConvention convention = new BondYieldConvention(
                    com.bondiq.calculation.pricing.YieldCompoundingMethod.PERIODIC_NOMINAL,
                    scheduleTerms.couponFrequency(),
                    DayCountConventionResolver.fromCode(terms.getDayCountConvention()),
                    context);
            BondPricingRequest request = new BondPricingRequest(scheduleTerms, schedule,
                    valuation.getSettlementDate(), valuation.getMarketYieldDecimal(),
                    convention, false);
            return new BondRiskAnalytics(new BondPricingEngine()).calculate(request).modifiedDuration();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private PortfolioResponse response(Portfolio portfolio) {
        List<PortfolioHoldingResponse> holdings = portfolio.getHoldings().stream()
                .map(holding -> new PortfolioHoldingResponse(holding.getBond().getBondId(),
                        holding.getBond().getInstrumentIdentifier(), holding.getFaceValueHeld(),
                        holding.getCurrency()))
                .toList();
        return new PortfolioResponse(portfolio.getId(), portfolio.getName(),
                portfolio.getBaseCurrency(), portfolio.getDescription(),
                portfolio.getCreatedAt(), holdings);
    }
}
