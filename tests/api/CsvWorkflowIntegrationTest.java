package api;

import com.bondiq.BondIqApplication;
import com.bondiq.entity.Bond;
import com.bondiq.entity.CashFlow;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.entity.MarketObservation;
import com.bondiq.entity.Valuation;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.repository.MarketObservationRepository;
import com.bondiq.repository.ValuationRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = BondIqApplication.class)
@AutoConfigureMockMvc
class CsvWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BondRepository bondRepository;

    @Autowired
    private MarketObservationRepository marketObservationRepository;

    @Autowired
    private ElasticityObservationRepository elasticityObservationRepository;

    @Autowired
    private CashFlowRepository cashFlowRepository;

    @Autowired
    private ValuationRepository valuationRepository;

    @BeforeEach
    void clearDatabase() {
        cashFlowRepository.deleteAll();
        valuationRepository.deleteAll();
        marketObservationRepository.deleteAll();
        elasticityObservationRepository.deleteAll();
        bondRepository.deleteAll();
    }

    @Test
    void importsBondMarketAndElasticityCsvWithMatchingIdentifiers() throws Exception {
        String bondCsv = """
                bond_id,instrument_identifier,issuer,currency,face_value,coupon_rate_decimal,issue_date,maturity_date,coupon_frequency,day_count_convention,business_day_convention,redemption_amount
                BOND-TEST,TEST-IDENTIFIER,Test Issuer,USD,1000.00,0.04,2020-01-01,2030-01-01,2,ACT_365_FIXED,FOLLOWING,1000.00
                """;
        mockMvc.perform(multipart("/api/bonds/import")
                        .file(csv("bonds.csv", bondCsv)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1));

        String marketCsv = """
                bond_id,instrument_identifier,observation_date,observation_time,market_yield_decimal,observed_clean_price_per_100,currency,source
                BOND-TEST,TEST-IDENTIFIER,2026-11-30,16:00:00,0.041,99.35,USD,Test Source
                """;
        mockMvc.perform(multipart("/api/market-observations/import")
                        .file(csv("market.csv", marketCsv)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1));

        String elasticityCsv = """
                bond_id,observation_date,price_per_100,quantity,currency,source,market_context
                BOND-TEST,2026-11-30,99.35,1000,USD,Test Source,Observed sample
                """;
        mockMvc.perform(multipart("/api/elasticity-observations/import")
                        .file(csv("elasticity.csv", elasticityCsv)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1));

        mockMvc.perform(get("/api/market-observations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bondId").value("BOND-TEST"))
                .andExpect(jsonPath("$[0].marketYieldDecimal").value(0.041));

        org.junit.jupiter.api.Assertions.assertEquals(1, marketObservationRepository.count());
        org.junit.jupiter.api.Assertions.assertEquals(1, elasticityObservationRepository.count());
    }

    @Test
    void importsAllCommittedSampleFiles() throws Exception {
        Path dataDirectory = Path.of(System.getProperty("bondiq.projectRoot"), "data");
        mockMvc.perform(multipart("/api/bonds/import")
                        .file(csv("sample_bonds.csv", Files.readString(dataDirectory.resolve("sample_bonds.csv")))))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.importedCount").value(8));

        mockMvc.perform(multipart("/api/market-observations/import")
                        .file(csv("sample_market_data.csv",
                                Files.readString(dataDirectory.resolve("sample_market_data.csv")))))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.importedCount").value(8));

        mockMvc.perform(multipart("/api/elasticity-observations/import")
                        .file(csv("sample_elasticity_data.csv",
                                Files.readString(dataDirectory.resolve("sample_elasticity_data.csv")))))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.importedCount").value(12));

        assertEquals(8, bondRepository.count());
        assertEquals(8, marketObservationRepository.count());
        assertEquals(12, elasticityObservationRepository.count());

        Bond bond = bondRepository.findById("BOND001").orElseThrow();
        assertEquals("BOND001", bond.getInstrumentIdentifier());
        assertEquals(0, bond.getCouponRateDecimal().compareTo(new BigDecimal("0.07")));
        assertEquals(0, bond.getRedemptionAmount().compareTo(new BigDecimal("1000.00")));
        assertEquals("BULLET", bond.getPrincipalRepaymentType());
        assertEquals(2, bond.getCouponFrequency());
        assertEquals("THIRTY_360_US", bondRepository.findById("BOND003")
                .orElseThrow().getDayCountConvention());
        assertTrue(bondRepository.findById("BOND004").orElseThrow().isZeroCoupon());

        MarketObservation market = marketObservationRepository.findAll().stream()
                        .filter(row -> "MKT_BOND001".equals(row.getMarketDataId()))
                        .findFirst()
                        .orElseThrow();
        assertEquals(LocalDate.of(2026, 8, 15), market.getObservationDate());
        assertEquals(LocalDate.of(2026, 8, 15), market.getSettlementDate());
        assertEquals(0, market.getMarketYieldDecimal().compareTo(new BigDecimal("0.065")));
        assertEquals(0, market.getObservedCleanPricePer100().compareTo(new BigDecimal("101.07279398")));
        assertEquals(0, market.getDirtyPricePer100().compareTo(new BigDecimal("101.66246789")));
        assertEquals(0, market.getAccruedInterestPer100().compareTo(new BigDecimal("0.58967391")));
        assertEquals("INR", market.getCurrency());
        assertEquals("SYNTHETIC_SAMPLE_DATA", market.getSource());
        assertEquals("PERIODIC_NOMINAL", market.getYieldCompounding());
        assertEquals(2, market.getYieldFrequencyPerYear());
        assertEquals("PER_100_FACE", market.getPriceBasis());
        assertEquals("SYNTHETIC_VERIFIED_TEST_DATA", market.getDataStatus());

        for (MarketObservation row : marketObservationRepository.findAll()) {
            BigDecimal difference = row.getDirtyPricePer100()
                            .subtract(row.getObservedCleanPricePer100().add(row.getAccruedInterestPer100())).abs();
            assertTrue(difference.compareTo(new BigDecimal("0.00000001")) <= 0);
        }
        assertImportedMarketPricesMatchCsv(dataDirectory.resolve("sample_market_data.csv"));

        for (ElasticityObservation row : elasticityObservationRepository.findAll()) {
            assertNull(row.getBond());
            assertTrue(row.getSeriesId().startsWith("ELAST"));
        }
        assertEquals(4, elasticityObservationRepository.findAll().stream()
                        .filter(row -> "ELAST001".equals(row.getSeriesId())).count());
        ElasticityObservation elasticity = elasticityObservationRepository.findAll().stream()
                        .filter(row -> "ELAST001_OBS01".equals(row.getObservationId()))
                        .findFirst()
                        .orElseThrow();
        assertEquals("Illustrative Bond Segment", elasticity.getInstrumentOrSegment());
        assertEquals(0, elasticity.getPrice().compareTo(new BigDecimal("100.00")));
        assertEquals(0, elasticity.getQuantity().compareTo(new BigDecimal("1200")));
        assertEquals("INR", elasticity.getCurrency());
        assertEquals("UNITS", elasticity.getQuantityUnit());
        assertEquals("SYNTHETIC_ILLUSTRATIVE_OBSERVATION", elasticity.getDataStatus());

        mockMvc.perform(multipart("/api/market-observations/import")
                                .file(csv("sample_market_data.csv",
                                        Files.readString(dataDirectory.resolve("sample_market_data.csv")))))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.detail", containsString("duplicate market_data_id")));
        mockMvc.perform(multipart("/api/elasticity-observations/import")
                                .file(csv("sample_elasticity_data.csv",
                                        Files.readString(dataDirectory.resolve("sample_elasticity_data.csv")))))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.detail", containsString("duplicate elasticity observation")));
        assertEquals(8, marketObservationRepository.count());
        assertEquals(12, elasticityObservationRepository.count());
    }

    @Test
    void rejectsMarketCsvWithInstrumentMismatchWithoutPersistingRows() throws Exception {
        bondRepository.save(testBond());
        String marketCsv = """
                bond_id,instrument_identifier,observation_date,observation_time,market_yield_decimal,observed_clean_price_per_100,currency,source
                BOND-TEST,WRONG-IDENTIFIER,2026-11-30,16:00:00,0.041,99.35,USD,Test Source
                """;
        mockMvc.perform(multipart("/api/market-observations/import")
                        .file(csv("market.csv", marketCsv)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("instrument_identifier does not match")));

        org.junit.jupiter.api.Assertions.assertEquals(0, marketObservationRepository.count());
    }

    @Test
    void invalidCsvRowRejectsWholeImportWithRowNumber() throws Exception {
        bondRepository.save(testBond());
        String marketCsv = """
                bond_id,instrument_identifier,observation_date,observation_time,market_yield_decimal,observed_clean_price_per_100,currency,source
                BOND-TEST,TEST-IDENTIFIER,2026-11-29,16:00:00,0.041,99.35,USD,Test Source
                BOND-TEST,TEST-IDENTIFIER,2026-11-30,16:00:00,0.041,invalid,USD,Test Source
                """;
        mockMvc.perform(multipart("/api/market-observations/import")
                        .file(csv("market.csv", marketCsv)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("CSV row 3")))
                .andExpect(jsonPath("$.detail", containsString(
                        "observed_clean_price_per_100 must be a valid decimal number")));

        org.junit.jupiter.api.Assertions.assertEquals(0, marketObservationRepository.count());
    }

    @Test
    void exportsPersistedCashFlowsAndValuationAsCsv() throws Exception {
        Bond bond = bondRepository.save(testBond());
        cashFlowRepository.save(new CashFlow(bond, 1, LocalDate.of(2027, 1, 1),
                new BigDecimal("20.00"), BigDecimal.ZERO, new BigDecimal("20.00"), "USD"));
        Valuation valuation = valuationRepository.save(new Valuation(bond.getCurrentTerms(), null,
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 2),
                new BigDecimal("0.041"), new BigDecimal("99.35"), new BigDecimal("99.55"),
                new BigDecimal("0.20"), "USD", "{\"schemaVersion\":1}",
                Instant.parse("2026-11-30T16:00:00Z")));

        mockMvc.perform(get("/api/reports/cashflows/BOND-TEST/csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("period_number,payment_date")))
                .andExpect(content().string(containsString("BOND-TEST,1,2027-01-01")));

        mockMvc.perform(get("/api/reports/valuation/{id}/csv", valuation.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("valuation_id,bond_id")))
                .andExpect(content().string(containsString("BOND-TEST,TEST-IDENTIFIER")));
    }

    @Test
    void rejectsUnknownBondAndDuplicateMarketObservations() throws Exception {
        String marketHeader = "bond_id,instrument_identifier,observation_date,observation_time,market_yield_decimal,observed_clean_price_per_100,currency,source\n";
        String unknownBond = marketHeader
                + "MISSING,UNKNOWN,2026-11-30,16:00:00,0.041,99.35,USD,Test Source\n";
        mockMvc.perform(multipart("/api/market-observations/import")
                        .file(csv("market.csv", unknownBond)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("unknown bond_id")));

        bondRepository.save(testBond());
        String validRow = marketHeader
                + "BOND-TEST,TEST-IDENTIFIER,2026-11-30,16:00:00,0.041,99.35,USD,Test Source\n";
        MockMultipartFile file = csv("market.csv", validRow);
        mockMvc.perform(multipart("/api/market-observations/import").file(file))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/market-observations/import").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("duplicate market observation")));

        org.junit.jupiter.api.Assertions.assertEquals(1, marketObservationRepository.count());
    }

    private MockMultipartFile csv(String name, String content) {
        return new MockMultipartFile("file", name, "text/csv", content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void assertImportedMarketPricesMatchCsv(Path csvPath) throws Exception {
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .get()
                .parse(Files.newBufferedReader(csvPath, StandardCharsets.UTF_8))) {
            for (CSVRecord expected : parser) {
                MarketObservation actual = marketObservationRepository.findAll().stream()
                        .filter(row -> expected.get("market_data_id").equals(row.getMarketDataId()))
                        .findFirst()
                        .orElseThrow();
                assertEquals(0, actual.getObservedCleanPricePer100()
                        .compareTo(new BigDecimal(expected.get("clean_price_per_100"))));
                assertEquals(0, actual.getDirtyPricePer100()
                        .compareTo(new BigDecimal(expected.get("dirty_price_per_100"))));
                assertEquals(0, actual.getAccruedInterestPer100()
                        .compareTo(new BigDecimal(expected.get("accrued_interest_per_100"))));
            }
        }
    }

    private Bond testBond() {
        return new Bond("BOND-TEST", "TEST-IDENTIFIER", "Test Issuer", "USD",
                new BigDecimal("1000.00"), new BigDecimal("0.04"), LocalDate.of(2020, 1, 1),
                LocalDate.of(2030, 1, 1), 2, "ACT_365_FIXED", "FOLLOWING",
                new BigDecimal("1000.00"));
    }
}
