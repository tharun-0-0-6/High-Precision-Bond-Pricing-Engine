package api;

import com.bondiq.BondIqApplication;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.repository.ElasticityObservationRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.io.Reader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = BondIqApplication.class)
@AutoConfigureMockMvc
class ElasticityCalculationApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ElasticityObservationRepository observationRepository;

    @BeforeEach
    void loadSampleObservations() throws Exception {
        observationRepository.deleteAll();
        List<ElasticityObservation> observations = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(dataPath("sample_elasticity_data.csv"));
             CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get().parse(reader)) {
            for (CSVRecord record : parser) {
                observations.add(new ElasticityObservation(
                        record.get("series_id"),
                        record.get("observation_id"),
                        record.get("instrument_or_segment"),
                        LocalDate.parse(record.get("observation_date")),
                        new BigDecimal(record.get("price")),
                        new BigDecimal(record.get("quantity_demanded")),
                        record.get("currency"),
                        record.get("quantity_unit"),
                        record.get("data_status")));
            }
        }
        observationRepository.saveAll(observations);
    }

    @Test
    void exposesConsecutiveObservationModeByDefault() throws Exception {
        mockMvc.perform(post("/api/elasticity/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("CONSECUTIVE_OBSERVATIONS"))
                .andExpect(jsonPath("$.results.length()").value(9))
                .andExpect(jsonPath("$.results[0].calculationMode").value("CONSECUTIVE_OBSERVATIONS"));
    }

    @Test
    void exposesOverallSeriesModeExplicitly() throws Exception {
        mockMvc.perform(post("/api/elasticity/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mode":"OVERALL_SERIES"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("OVERALL_SERIES"))
                .andExpect(jsonPath("$.results.length()").value(3))
                .andExpect(jsonPath("$.results[0].calculationMode").value("OVERALL_SERIES"));
    }

    @Test
    void returnsMeaningfulValidationErrorForMissingSeries() throws Exception {
        mockMvc.perform(post("/api/elasticity/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mode":"OVERALL_SERIES","seriesId":"MISSING"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("MISSING")));
    }

    @Test
    void calculatesUserSuppliedHistoricalPair() throws Exception {
        mockMvc.perform(post("/api/elasticity/calculate-pair")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pairBody("\"dataSource\":\"USER_CSV\"")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("HISTORICAL"))
                .andExpect(jsonPath("$.instrumentIdentifier").value("BOND-TEST"))
                .andExpect(jsonPath("$.priceElasticity").value(-1.10526316))
                .andExpect(jsonPath("$.dataSource").value("USER_CSV"));
    }

    @Test
    void simulatesPairAndReturnsRequiredIllustrativeLabel() throws Exception {
        mockMvc.perform(post("/api/elasticity/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pairBody(null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("SIMULATION"))
                .andExpect(jsonPath("$.priceElasticity").value(-1.10526316))
                .andExpect(jsonPath("$.dataSource").value("USER_SUPPLIED_ASSUMPTIONS"))
                .andExpect(jsonPath("$.resultLabel")
                        .value("Illustrative simulation — not observed market behaviour."));
    }

    @Test
    void rejectsNonPositiveScenarioPrice() throws Exception {
        mockMvc.perform(post("/api/elasticity/calculate-pair")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pairBody("\"dataSource\":\"USER_CSV\"").replace("\"initialPrice\":100", "\"initialPrice\":0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("greater than zero")));
    }

    private String pairBody(String extraField) {
        String source = extraField == null ? "" : "," + extraField;
        return """
                {
                  "instrumentIdentifier":"BOND-TEST",
                  "initialObservationDate":"2026-01-01",
                  "newObservationDate":"2026-02-01",
                  "initialPrice":100,
                  "newPrice":110,
                  "initialQuantity":1000,
                  "newQuantity":900,
                  "currency":"INR",
                  "quantityUnit":"UNITS"%s
                }
                """.formatted(source);
    }

    private Path dataPath(String fileName) {
        return Path.of(System.getProperty("bondiq.projectRoot"), "data", fileName);
    }
}
