package api;

import com.bondiq.BondIqApplication;
import com.bondiq.calculation.daycount.ActActIcmaDayCount;
import com.bondiq.calculation.daycount.DayCountContext;
import com.bondiq.calculation.pricing.BondPricingEngine;
import com.bondiq.calculation.pricing.BondPricingRequest;
import com.bondiq.calculation.pricing.BondYieldConvention;
import com.bondiq.calculation.pricing.YieldCompoundingMethod;
import com.bondiq.calculation.schedule.BondScheduleTerms;
import com.bondiq.calculation.schedule.BusinessDayConvention;
import com.bondiq.calculation.schedule.CashFlowScheduleEngine;
import com.bondiq.calculation.schedule.ScheduleOptions;
import com.bondiq.entity.Bond;
import com.bondiq.entity.BondTerms;
import com.bondiq.entity.CashFlow;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.entity.MarketObservation;
import com.bondiq.entity.Portfolio;
import com.bondiq.entity.Valuation;
import com.bondiq.persistence.CsvStorageService;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.repository.MarketObservationRepository;
import com.bondiq.repository.PortfolioRepository;
import com.bondiq.repository.ValuationRepository;
import com.bondiq.service.ValuationPersistenceService;
import com.bondiq.service.ValuationReplayService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = BondIqApplication.class)
class PersistenceIntegrationTest {

    @Autowired private BondRepository bondRepository;
    @Autowired private MarketObservationRepository marketObservationRepository;
    @Autowired private CashFlowRepository cashFlowRepository;
    @Autowired private ValuationRepository valuationRepository;
    @Autowired private PortfolioRepository portfolioRepository;
    @Autowired private ElasticityObservationRepository elasticityObservationRepository;
    @Autowired private ValuationPersistenceService valuationPersistenceService;
    @Autowired private CsvStorageService storage;
    @Autowired private ObjectMapper objectMapper;

    @TempDir
    private Path tempDirectory;

    @BeforeEach
    void clearStorage() {
        valuationRepository.deleteAll();
        cashFlowRepository.deleteAll();
        marketObservationRepository.deleteAll();
        portfolioRepository.deleteAll();
        elasticityObservationRepository.deleteAll();
        bondRepository.deleteAll();
    }

    @Test
    void persistsAndReloadsFinancialRecordsAndRetainsValuationTermsVersion() throws Exception {
        LocalDate issueDate = LocalDate.of(2024, 1, 15);
        LocalDate maturityDate = LocalDate.of(2026, 1, 15);
        Bond bond = bondRepository.saveAndFlush(new Bond("BOND-PERSIST", "PERSIST-IDENTIFIER",
                "Persistence Issuer", "USD", new BigDecimal("1000.00"),
                new BigDecimal("0.08"), issueDate, maturityDate, 2, "ACT_ACT_ICMA",
                "FOLLOWING", new BigDecimal("1000.00")));
        BondTerms originalTerms = bond.getCurrentTerms();

        MarketObservation marketObservation = marketObservationRepository.saveAndFlush(
                new MarketObservation(bond, LocalDate.of(2025, 1, 14), null,
                        new BigDecimal("0.045"), new BigDecimal("101.25"), "USD",
                        "Integration fixture", Instant.parse("2025-01-14T16:00:00Z")));

        BondScheduleTerms scheduleTerms = new BondScheduleTerms(
                originalTerms.getFaceValue(), originalTerms.getCouponRateDecimal(),
                originalTerms.getIssueDate(), originalTerms.getMaturityDate(),
                originalTerms.getCouponFrequency(), new ActActIcmaDayCount(),
                BusinessDayConvention.FOLLOWING, originalTerms.getRedemptionAmount());
        var schedule = new CashFlowScheduleEngine().generate(scheduleTerms, ScheduleOptions.defaults());
        LocalDate settlementDate = LocalDate.of(2025, 1, 15);
        DayCountContext yieldTimeContext = DayCountContext.icma(2, schedule.cashFlows().stream()
                .flatMap(flow -> flow.referencePeriods().stream())
                .distinct()
                .toList());
        BondPricingRequest pricingRequest = new BondPricingRequest(scheduleTerms, schedule,
                settlementDate, new BigDecimal("0.045"),
                new BondYieldConvention(YieldCompoundingMethod.PERIODIC_NOMINAL, 2,
                        new ActActIcmaDayCount(), yieldTimeContext), false);
        var pricingResult = new BondPricingEngine().price(pricingRequest);

        Valuation valuation = valuationPersistenceService.persistValuation(originalTerms.getId(),
                marketObservation.getId(), LocalDate.of(2025, 1, 14), "USD",
                pricingRequest, pricingResult);
        Portfolio portfolio = new Portfolio("Persistence Portfolio", "USD",
                "Persistence integration fixture", Instant.parse("2025-01-14T16:00:00Z"));
        portfolio.addBond(bond, new BigDecimal("500.00"));
        portfolioRepository.saveAndFlush(portfolio);

        elasticityObservationRepository.saveAndFlush(new ElasticityObservation(
                bond, LocalDate.of(2025, 1, 14), new BigDecimal("101.25"),
                new BigDecimal("250"), "USD", "Integration fixture", "primary"));

        bond.addTermsVersion(new BondTerms(bond, 2, originalTerms.getFaceValue(),
                new BigDecimal("0.09"), originalTerms.getIssueDate(), originalTerms.getMaturityDate(),
                originalTerms.getCouponFrequency(), originalTerms.getDayCountConvention(),
                originalTerms.getBusinessDayConvention(), originalTerms.getRedemptionAmount(),
                originalTerms.getPrincipalRepaymentType(), false,
                Instant.parse("2027-01-01T00:00:00Z")));
        bondRepository.saveAndFlush(bond);

        Path restartedData = tempDirectory.resolve("restarted-data");
        Files.createDirectories(restartedData);
        try (var files = Files.list(storage.getDataDirectory())) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".csv")).toList()) {
                Files.copy(file, restartedData.resolve(file.getFileName()));
            }
        }
        CsvStorageService restartedStorage = new CsvStorageService(restartedData.toString());
        restartedStorage.initialize();
        try {
            BondTerms latestTerms = restartedStorage.bondTerms().stream()
                    .filter(terms -> terms.getBond().getBondId().equals("BOND-PERSIST"))
                    .max(Comparator.comparingInt(BondTerms::getVersionNumber)).orElseThrow();
            Valuation reloadedValuation = restartedStorage.valuations().stream()
                    .filter(value -> value.getId().equals(valuation.getId())).findFirst().orElseThrow();
            JsonNode inputs = objectMapper.readTree(reloadedValuation.getCalculationInputsJson());
            var replayedResult = new ValuationReplayService(new ValuationRepository(restartedStorage),
                    new CashFlowRepository(restartedStorage), objectMapper).replay(valuation.getId());
            List<CashFlow> reloadedCashFlows = restartedStorage.cashFlows().stream()
                    .filter(flow -> flow.getBond().getBondId().equals("BOND-PERSIST")).toList();
            Portfolio reloadedPortfolio = restartedStorage.portfolios().stream()
                    .filter(value -> value.getId().equals(portfolio.getId())).findFirst().orElseThrow();
            ElasticityObservation reloadedElasticity = restartedStorage.elasticityObservations().stream()
                    .filter(row -> "BOND-PERSIST".equals(row.getBond().getBondId()))
                    .findFirst().orElseThrow();

            assertEquals(2, latestTerms.getVersionNumber());
            assertEquals(1, reloadedValuation.getBondTerms().getVersionNumber());
            assertEquals(marketObservation.getId(), reloadedValuation.getMarketObservation().getId());
            assertEquals("PERIODIC_NOMINAL", inputs.at("/yieldConvention/compoundingMethod").asText());
            assertEquals("ACT_ACT_ICMA", inputs.at("/yieldConvention/timeDayCountConventionCode").asText());
            assertTrue(inputs.at("/yieldConvention/timeDayCountContext/referenceCouponPeriods").size() > 0);
            assertEquals(schedule.cashFlows().size(), inputs.get("cashFlowCount").asInt());
            assertEquals(schedule.cashFlows().size(), reloadedCashFlows.size());
            assertNotNull(reloadedCashFlows.get(0).getAccrualStartDate());
            assertTrue(!"[]".equals(reloadedCashFlows.get(0).getReferencePeriodsJson()));
            assertEquals("PERSIST-IDENTIFIER",
                    reloadedPortfolio.getHoldings().get(0).getBond().getInstrumentIdentifier());
            assertEquals(0, new BigDecimal("101.25").compareTo(reloadedElasticity.getPricePer100()));
            assertEquals(0, pricingResult.cleanPricePer100()
                    .compareTo(reloadedValuation.getCleanPricePer100()));
            assertEquals(0, pricingResult.dirtyPricePer100()
                    .compareTo(replayedResult.dirtyPricePer100()),
                    () -> "original=" + pricingResult.dirtyPricePer100()
                            + ", replayed=" + replayedResult.dirtyPricePer100());
            assertEquals(0, pricingResult.cleanPricePer100()
                    .compareTo(replayedResult.cleanPricePer100()));
            assertEquals(0, pricingResult.accruedInterestPer100()
                    .compareTo(replayedResult.accruedInterestPer100()));
        } finally {
            restartedStorage.close();
        }
    }
}
