package com.bondiq.service;

import com.bondiq.calculation.schedule.DayCountConventionResolver;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.dto.BondRequest;
import com.bondiq.dto.BondResponse;
import com.bondiq.entity.Bond;
import com.bondiq.entity.BondTerms;
import com.bondiq.exception.ConflictException;
import com.bondiq.exception.ResourceNotFoundException;
import com.bondiq.persistence.CsvStorageService;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.repository.MarketObservationRepository;
import com.bondiq.repository.PortfolioBondRepository;
import com.bondiq.repository.ValuationRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class BondApiService {

    private final BondRepository bondRepository;
    private final MarketObservationRepository marketObservationRepository;
    private final CashFlowRepository cashFlowRepository;
    private final ValuationRepository valuationRepository;
    private final PortfolioBondRepository portfolioBondRepository;
    private final ElasticityObservationRepository elasticityObservationRepository;
    private final CsvStorageService storage;

    public BondApiService(BondRepository bondRepository,
                          MarketObservationRepository marketObservationRepository,
                          CashFlowRepository cashFlowRepository,
                          ValuationRepository valuationRepository,
                          PortfolioBondRepository portfolioBondRepository,
                          ElasticityObservationRepository elasticityObservationRepository,
                          CsvStorageService storage) {
        this.bondRepository = bondRepository;
        this.marketObservationRepository = marketObservationRepository;
        this.cashFlowRepository = cashFlowRepository;
        this.valuationRepository = valuationRepository;
        this.portfolioBondRepository = portfolioBondRepository;
        this.elasticityObservationRepository = elasticityObservationRepository;
        this.storage = storage;
    }
    public List<BondResponse> findAll() {
        return bondRepository.findAll().stream().map(this::response).toList();
    }
    public BondResponse findById(String bondId) {
        return response(requireBond(bondId));
    }
    public BondResponse create(BondRequest request) {
        return storage.transaction(() -> createInTransaction(request));
    }

    private BondResponse createInTransaction(BondRequest request) {
        if (bondRepository.existsById(request.bondId())) {
            throw new ConflictException("Bond " + request.bondId() + " already exists");
        }
        if (bondRepository.existsByInstrumentIdentifier(request.instrumentIdentifier())) {
            throw new ConflictException("Instrument identifier is already in use");
        }
        Bond bond = new Bond(request.bondId(), request.instrumentIdentifier(), request.issuer(),
                request.currency(), request.faceValue(), request.couponRateDecimal(),
                request.issueDate(), request.maturityDate(), request.couponFrequency(),
                canonicalDayCount(request.dayCountConvention()),
                BusinessDayConvention.fromCode(request.businessDayConvention()).name(),
                request.redemptionAmount(), request.principalRepaymentType(), request.zeroCoupon());
        return response(bondRepository.save(bond));
    }
    public BondResponse update(String bondId, BondRequest request) {
        return storage.transaction(() -> updateInTransaction(bondId, request));
    }

    private BondResponse updateInTransaction(String bondId, BondRequest request) {
        Bond bond = requireBond(bondId);
        if (!bondId.equals(request.bondId())) {
            throw new IllegalArgumentException("Bond id in the request must match the path id");
        }
        boolean identityOrCurrencyChanged = !bond.getInstrumentIdentifier()
                .equals(request.instrumentIdentifier())
                || !bond.getCurrency().equals(request.currency());
        if (identityOrCurrencyChanged && hasLinkedRecords(bondId)) {
            throw new ConflictException(
                    "Instrument identifier and currency cannot change after historical records exist");
        }
        bondRepository.findByInstrumentIdentifier(request.instrumentIdentifier())
                .filter(existing -> !existing.getBondId().equals(bondId))
                .ifPresent(existing -> {
                    throw new ConflictException("Instrument identifier is already in use");
                });

        bond.updateMetadata(request.instrumentIdentifier(), request.issuer(), request.currency());
        BondTerms current = bond.getCurrentTerms();
        String dayCount = canonicalDayCount(request.dayCountConvention());
        String businessDay = BusinessDayConvention.fromCode(request.businessDayConvention()).name();
        boolean termsChanged = current.getFaceValue().compareTo(request.faceValue()) != 0
                || current.getCouponRateDecimal().compareTo(request.couponRateDecimal()) != 0
                || !current.getIssueDate().equals(request.issueDate())
                || !current.getMaturityDate().equals(request.maturityDate())
                || current.getCouponFrequency() != request.couponFrequency()
                || !current.getDayCountConvention().equals(dayCount)
                || !current.getBusinessDayConvention().equals(businessDay)
                || current.getRedemptionAmount().compareTo(request.redemptionAmount()) != 0
                || !Objects.equals(current.getPrincipalRepaymentType(), request.principalRepaymentType())
                || current.isZeroCoupon() != resolveZeroCoupon(request);
        if (termsChanged) {
            bond.addTermsVersion(new BondTerms(bond, current.getVersionNumber() + 1,
                    request.faceValue(), request.couponRateDecimal(), request.issueDate(),
                    request.maturityDate(), request.couponFrequency(), dayCount,
                    businessDay, request.redemptionAmount(),
                    request.principalRepaymentType(), request.zeroCoupon(), Instant.now()));
        }
        return response(bondRepository.save(bond));
    }
    public void delete(String bondId) {
        storage.transaction(() -> {
            deleteInTransaction(bondId);
            return null;
        });
    }

    private void deleteInTransaction(String bondId) {
        Bond bond = requireBond(bondId);
        if (marketObservationRepository.existsByBond_BondId(bondId)
                || cashFlowRepository.existsByBondTerms_Bond_BondId(bondId)
                || valuationRepository.existsByBondTerms_Bond_BondId(bondId)
                || portfolioBondRepository.existsByBond_BondId(bondId)
                || elasticityObservationRepository.existsByBond_BondId(bondId)) {
            throw new ConflictException("Bond has historical observations, cash flows, valuations, or portfolio holdings");
        }
        bondRepository.delete(bond);
    }

    private Bond requireBond(String bondId) {
        return bondRepository.findById(bondId)
                .orElseThrow(() -> new ResourceNotFoundException("Bond " + bondId + " was not found"));
    }

    private BondResponse response(Bond bond) {
        BondTerms terms = bond.getCurrentTerms();
        return new BondResponse(bond.getBondId(), bond.getInstrumentIdentifier(), bond.getIssuer(),
                bond.getCurrency(), terms.getVersionNumber(), terms.getFaceValue(),
                terms.getCouponRateDecimal(), terms.getIssueDate(), terms.getMaturityDate(),
                terms.getCouponFrequency(), terms.getDayCountConvention(),
                terms.getBusinessDayConvention(), terms.getRedemptionAmount(),
                terms.getPrincipalRepaymentType(), terms.isZeroCoupon(), terms.getRecordedAt());
    }

    private String canonicalDayCount(String code) {
        return DayCountConventionResolver.toCode(DayCountConventionResolver.fromCode(code));
    }

    private boolean hasLinkedRecords(String bondId) {
        return marketObservationRepository.existsByBond_BondId(bondId)
                || cashFlowRepository.existsByBondTerms_Bond_BondId(bondId)
                || valuationRepository.existsByBondTerms_Bond_BondId(bondId)
                || portfolioBondRepository.existsByBond_BondId(bondId)
                || elasticityObservationRepository.existsByBond_BondId(bondId);
    }

    private boolean resolveZeroCoupon(BondRequest request) {
        return request.zeroCoupon() == null
                ? request.couponRateDecimal().signum() == 0
                : request.zeroCoupon();
    }
}
