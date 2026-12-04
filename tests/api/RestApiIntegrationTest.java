package api;

import com.bondiq.BondIqApplication;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.CashFlowRepository;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.repository.MarketObservationRepository;
import com.bondiq.repository.PortfolioRepository;
import com.bondiq.repository.ValuationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = BondIqApplication.class)
@AutoConfigureMockMvc
class RestApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BondRepository bondRepository;

    @Autowired
    private CashFlowRepository cashFlowRepository;

    @Autowired
    private ElasticityObservationRepository elasticityObservationRepository;

    @Autowired
    private MarketObservationRepository marketObservationRepository;

    @Autowired
    private PortfolioRepository portfolioRepository;

    @Autowired
    private ValuationRepository valuationRepository;

    @BeforeEach
    void clearRecords() {
        valuationRepository.deleteAll();
        cashFlowRepository.deleteAll();
        marketObservationRepository.deleteAll();
        portfolioRepository.deleteAll();
        elasticityObservationRepository.deleteAll();
        bondRepository.deleteAll();
    }

    @Test
    void createsRetrievesVersionsAndSafelyDeletesBonds() throws Exception {
        mockMvc.perform(post("/api/bonds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bondBody("0.08")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bondId").value("API-BOND"))
                .andExpect(jsonPath("$.termsVersion").value(1));

        mockMvc.perform(get("/api/bonds/API-BOND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instrumentIdentifier").value("API-INSTR"));
        mockMvc.perform(get("/api/bonds"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(put("/api/bonds/API-BOND")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bondBody("0.09")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.termsVersion").value(2));
        mockMvc.perform(delete("/api/bonds/API-BOND"))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/bonds/MISSING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail", containsString("was not found")));
    }

    @Test
    void createsListsMarketObservationsAndGeneratesCashFlows() throws Exception {
        createBond();
        mockMvc.perform(post("/api/market-observations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bondId":"API-BOND",
                                  "observationDate":"2025-01-14",
                                  "marketYieldDecimal":0.045,
                                  "observedCleanPricePer100":101.25,
                                  "currency":"USD",
                                  "source":"API test"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bondId").value("API-BOND"));
        mockMvc.perform(get("/api/market-observations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(delete("/api/bonds/API-BOND"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/bonds/API-BOND/cashflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"termsVersion":1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].couponAmount").isNumber());
        mockMvc.perform(post("/api/bonds/UNKNOWN/cashflows")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void pricesSolvesYieldCalculatesRiskAndPersistsHistory() throws Exception {
        createBond();
        mockMvc.perform(post("/api/valuations/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valuation.valuationId").isNumber())
                .andExpect(jsonPath("$.valuation.bondId").value("API-BOND"))
                .andExpect(jsonPath("$.valuation.dirtyPricePer100").isNumber());

        mockMvc.perform(post("/api/valuations/ytm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "valuation":%s,
                                  "observedMarketPrice":100,
                                  "marketPriceType":"CLEAN",
                                  "quoteUnit":"PRICE_PER_100",
                                  "lowerYieldBound":-0.1,
                                  "upperYieldBound":0.5,
                                  "priceTolerance":0.000001,
                                  "maxIterations":200
                                }
                                """.formatted(valuationInputs())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONVERGED"))
                .andExpect(jsonPath("$.annualYieldDecimal").isNumber())
                .andExpect(jsonPath("$.valuation.valuationId").isNumber());

        mockMvc.perform(post("/api/valuations/risk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "valuation":%s,
                                  "annualYieldDecimal":0.045,
                                  "yieldChange":0.005,
                                  "derivativeStep":0.0001
                                }
                                """.formatted(valuationInputs())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.modifiedDuration").isNumber())
                .andExpect(jsonPath("$.convexity").isNumber())
                .andExpect(jsonPath("$.actualRepricedPricePer100").isNumber())
                .andExpect(jsonPath("$.actualChangePer100").isNumber());

        mockMvc.perform(get("/api/valuations/history")
                        .param("bondId", "API-BOND")
                        .param("fromDate", "2025-01-14")
                        .param("toDate", "2025-01-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void batchValuationReturnsSuccessfulAndRejectedResults() throws Exception {
        createBond();
        String valid = priceBody();
        String invalid = valid.replace("\"bondId\":\"API-BOND\"", "\"bondId\":\"MISSING-BOND\"");
        mockMvc.perform(post("/api/valuations/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valuations\":[%s,%s]}".formatted(valid, invalid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestedCount").value(2))
                .andExpect(jsonPath("$.successfulCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.rejected[0].bondId").value("MISSING-BOND"))
                .andExpect(jsonPath("$.valuations[0].valuation.bondId").value("API-BOND"));
    }

    @Test
    void createsAndValuesPortfolioFromPersistedBondValuations() throws Exception {
        createBond();
        mockMvc.perform(post("/api/valuations/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceBody()))
                .andExpect(status().isOk());

        var creation = mockMvc.perform(post("/api/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Test portfolio",
                                  "baseCurrency":"USD",
                                  "holdings":[{"bondId":"API-BOND","faceValueHeld":500}]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.holdings.length()").value(1))
                .andReturn();
        long portfolioId = objectMapper.readTree(creation.getResponse().getContentAsString())
                .get("id").asLong();
        mockMvc.perform(get("/api/portfolios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/portfolios/{id}/valuation", portfolioId)
                        .param("asOfDate", "2025-01-14"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMarketValue").isNumber())
                .andExpect(jsonPath("$.positions[0].dirtyPricePer100").isNumber());
    }

    @Test
    void returnsStructuredValidationErrorsAndRejectsUnsupportedCurrencyMix() throws Exception {
        mockMvc.perform(post("/api/bonds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bondId":"","currency":"US"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors").exists());
        createBond();
        mockMvc.perform(post("/api/portfolios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"Invalid portfolio",
                                  "baseCurrency":"EUR",
                                  "holdings":[{"bondId":"API-BOND","faceValueHeld":100}]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("currency conversion")));
    }

    @Test
    void reportsCalculationErrorsAndNonConvergentYieldsWithoutInventingAResult() throws Exception {
        createBond();
        mockMvc.perform(post("/api/valuations/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(priceBody().replace("\"annualYieldDecimal\":0.045",
                                "\"annualYieldDecimal\":-2")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(post("/api/valuations/ytm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "valuation":%s,
                                  "observedMarketPrice":10000,
                                  "marketPriceType":"DIRTY",
                                  "quoteUnit":"PRICE_PER_100",
                                  "lowerYieldBound":-0.1,
                                  "upperYieldBound":0.5,
                                  "priceTolerance":0.000001,
                                  "maxIterations":100
                                }
                                """.formatted(valuationInputs())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NOT_BRACKETED"))
                .andExpect(jsonPath("$.annualYieldDecimal").doesNotExist());
    }

    private void createBond() throws Exception {
        mockMvc.perform(post("/api/bonds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bondBody("0.08")))
                .andExpect(status().isCreated());
    }

    private String bondBody(String couponRate) {
        return """
                {
                  "bondId":"API-BOND",
                  "instrumentIdentifier":"API-INSTR",
                  "issuer":"API Issuer",
                  "currency":"USD",
                  "faceValue":1000,
                  "couponRateDecimal":%s,
                  "issueDate":"2024-01-15",
                  "maturityDate":"2026-01-15",
                  "couponFrequency":2,
                  "dayCountConvention":"ACT_365_FIXED",
                  "businessDayConvention":"FOLLOWING",
                  "redemptionAmount":1000,
                  "zeroCoupon":false
                }
                """.formatted(couponRate);
    }

    private String priceBody() {
        return """
                {
                  "valuation":%s,
                  "annualYieldDecimal":0.045
                }
                """.formatted(valuationInputs());
    }

    private String valuationInputs() {
        return """
                {
                  "bondId":"API-BOND",
                  "termsVersion":1,
                  "valuationDate":"2025-01-14",
                  "settlementDate":"2025-01-15",
                  "yieldCompounding":"PERIODIC_NOMINAL",
                  "yieldFrequencyPerYear":2,
                  "yieldTimeDayCountConvention":"ACT_365_FIXED"
                }
                """;
    }
}
