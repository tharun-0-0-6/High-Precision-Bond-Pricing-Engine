package unit.elasticity;

import com.bondiq.dto.ElasticityCalculationMode;
import com.bondiq.dto.ElasticityCalculationRequest;
import com.bondiq.dto.ElasticityCalculationResponse;
import com.bondiq.dto.ElasticityPairRequest;
import com.bondiq.dto.ElasticityScenarioMode;
import com.bondiq.dto.ElasticityScenarioResponse;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.service.ElasticityCalculationService;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.Reader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ElasticityCalculationServiceTest {

    @Mock
    private ElasticityObservationRepository repository;

    private ElasticityCalculationService service;
    private List<ElasticityObservation> sampleObservations;

    @BeforeEach
    void setUp() throws Exception {
        service = new ElasticityCalculationService(repository);
        sampleObservations = loadSampleObservations();
    }

    @Test
    void calculatesAllConsecutiveResultsFromExpectedFixture() throws Exception {
        when(repository.findAllBySeriesIdIsNotNullOrderBySeriesIdAscObservationDateAsc())
                .thenReturn(sampleObservations);

        ElasticityCalculationResponse response = service.calculate(new ElasticityCalculationRequest(
                ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, null));

        assertEquals(ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, response.mode());
        assertEquals(9, response.results().size());

        try (Reader reader = Files.newBufferedReader(dataPath("expected_elasticity_results.csv"));
             CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get().parse(reader)) {
            List<CSVRecord> expectedRows = parser.getRecords();
            assertEquals(expectedRows.size(), response.results().size());
            for (int i = 0; i < expectedRows.size(); i++) {
                CSVRecord expected = expectedRows.get(i);
                var actual = response.results().get(i);
                assertEquals(expected.get("series_id"), actual.seriesId());
                assertEquals(LocalDate.parse(expected.get("from_observation_date")), actual.fromObservationDate());
                assertEquals(LocalDate.parse(expected.get("to_observation_date")), actual.toObservationDate());
                assertDecimal(expected.get("price_1"), actual.price1());
                assertDecimal(expected.get("price_2"), actual.price2());
                assertDecimal(expected.get("quantity_1"), actual.quantity1());
                assertDecimal(expected.get("quantity_2"), actual.quantity2());
                assertDecimal(expected.get("midpoint_price_change_pct"), actual.midpointPriceChangePct());
                assertDecimal(expected.get("midpoint_quantity_change_pct"), actual.midpointQuantityChangePct());
                assertDecimal(expected.get("price_elasticity"), actual.priceElasticity());
                assertEquals(expected.get("interpretation"), actual.interpretation().name());
            }
        }
    }

    @Test
    void calculatesOneOverallFirstToLastResultPerSeries() {
        when(repository.findAllBySeriesIdIsNotNullOrderBySeriesIdAscObservationDateAsc())
                .thenReturn(sampleObservations);

        ElasticityCalculationResponse response = service.calculate(new ElasticityCalculationRequest(
                ElasticityCalculationMode.OVERALL_SERIES, null));

        assertEquals(ElasticityCalculationMode.OVERALL_SERIES, response.mode());
        assertEquals(3, response.results().size());
        assertDecimal("-1.16216216", response.results().get(0).priceElasticity());
        assertDecimal("-1.15555556", response.results().get(1).priceElasticity());
        assertDecimal("-1.69658120", response.results().get(2).priceElasticity());
    }

    @Test
    void rejectsMissingSeriesObservations() {
        when(repository.findAllBySeriesIdOrderByObservationDateAsc("MISSING")).thenReturn(List.of());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new ElasticityCalculationRequest(
                        ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, "MISSING")));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("MISSING"));
    }

    @Test
    void rejectsDuplicateObservationDatesWithinASeries() {
        List<ElasticityObservation> observations = List.of(
                observation("S1", "O1", "2026-01-01", "100", "10"),
                observation("S1", "O2", "2026-01-01", "101", "9"));
        when(repository.findAllBySeriesIdOrderByObservationDateAsc("S1")).thenReturn(observations);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new ElasticityCalculationRequest(
                        ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, "S1")));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("duplicate observation date"));
    }

    @Test
    void rejectsSeriesWithInsufficientObservations() {
        when(repository.findAllBySeriesIdOrderByObservationDateAsc("S1"))
                .thenReturn(List.of(observation("S1", "O1", "2026-01-01", "100", "10")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new ElasticityCalculationRequest(
                        ElasticityCalculationMode.OVERALL_SERIES, "S1")));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("at least two observations"));
    }

    @Test
    void rejectsZeroPriceChangeInsteadOfReturningUndefinedElasticity() {
        when(repository.findAllBySeriesIdOrderByObservationDateAsc("S1")).thenReturn(List.of(
                observation("S1", "O1", "2026-01-01", "100", "10"),
                observation("S1", "O2", "2026-02-01", "100", "9")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new ElasticityCalculationRequest(
                        ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, "S1")));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("price did not change"));
    }

    @Test
    void rejectsZeroQuantityAverageInsteadOfReturningUndefinedElasticity() {
        when(repository.findAllBySeriesIdOrderByObservationDateAsc("S1")).thenReturn(List.of(
                observation("S1", "O1", "2026-01-01", "100", "0"),
                observation("S1", "O2", "2026-02-01", "101", "0")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new ElasticityCalculationRequest(
                        ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, "S1")));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("both quantities are zero"));
    }

    @Test
    void rejectsIncompatibleQuantityUnits() {
        when(repository.findAllBySeriesIdOrderByObservationDateAsc("S1")).thenReturn(List.of(
                new ElasticityObservation("S1", "O1", "Segment", LocalDate.parse("2026-01-01"),
                        new BigDecimal("100"), new BigDecimal("10"), "INR", "UNITS", "SYNTHETIC"),
                new ElasticityObservation("S1", "O2", "Segment", LocalDate.parse("2026-02-01"),
                        new BigDecimal("101"), new BigDecimal("9"), "INR", "TONNES", "SYNTHETIC")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new ElasticityCalculationRequest(
                        ElasticityCalculationMode.CONSECUTIVE_OBSERVATIONS, "S1")));

        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("quantity unit"));
    }

    @Test
    void calculatesThePromptSixMidpointExampleInHistoricalMode() {
        ElasticityScenarioResponse result = service.calculatePair(pairRequest(
                "100", "110", "1000", "900", "SOURCE-X"));

        assertEquals(ElasticityScenarioMode.HISTORICAL, result.mode());
        assertDecimal("-1.10526316", result.priceElasticity());
        assertEquals("INR", result.currency());
        assertEquals("SOURCE-X", result.dataSource());
        assertEquals("Historical user-supplied observations", result.resultLabel());
    }

    @Test
    void keepsPositiveElasticityWhenPriceAndQuantityMoveTogether() {
        ElasticityScenarioResponse result = service.calculatePair(pairRequest(
                "100", "110", "1000", "1200", "SOURCE-X"));

        assertDecimal("1.90909091", result.priceElasticity());
        assertEquals("ELASTIC", result.interpretation().name());
    }

    @Test
    void returnsZeroElasticityWhenQuantityDoesNotChange() {
        ElasticityScenarioResponse result = service.calculatePair(pairRequest(
                "100", "110", "1000", "1000", "SOURCE-X"));

        assertDecimal("0.00000000", result.priceElasticity());
        assertEquals("INELASTIC", result.interpretation().name());
    }

    @Test
    void marksSimulationAsIllustrativeAndUsesNonMarketSource() {
        ElasticityScenarioResponse result = service.simulate(pairRequest(
                "100", "110", "1000", "900", null));

        assertEquals(ElasticityScenarioMode.SIMULATION, result.mode());
        assertEquals("USER_SUPPLIED_ASSUMPTIONS", result.dataSource());
        assertEquals("Illustrative simulation — not observed market behaviour.", result.resultLabel());
        assertDecimal("-1.10526316", result.priceElasticity());
    }

    @Test
    void rejectsNonPositivePricesAndUnchangedPrices() {
        assertThrows(IllegalArgumentException.class,
                () -> service.calculatePair(pairRequest("0", "110", "1000", "900", "SOURCE-X")));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.calculatePair(pairRequest("100", "100", "1000", "900", "SOURCE-X")));
        org.junit.jupiter.api.Assertions.assertTrue(error.getMessage().contains("price did not change"));
    }

    @Test
    void rejectsHistoricalDataWithoutSourceOrChronologicalDates() {
        ElasticityPairRequest missingSource = pairRequest("100", "110", "1000", "900", " ");
        assertThrows(IllegalArgumentException.class, () -> service.calculatePair(missingSource));
        ElasticityPairRequest reversedDates = new ElasticityPairRequest(
                "BOND-TEST", LocalDate.parse("2026-02-01"), LocalDate.parse("2026-01-01"),
                new BigDecimal("100"), new BigDecimal("110"), new BigDecimal("1000"),
                new BigDecimal("900"), "INR", "UNITS", "SOURCE-X");
        assertThrows(IllegalArgumentException.class, () -> service.calculatePair(reversedDates));
    }

    private List<ElasticityObservation> loadSampleObservations() throws Exception {
        Map<String, List<CSVRecord>> recordsBySeries = new TreeMap<>();
        try (Reader reader = Files.newBufferedReader(dataPath("sample_elasticity_data.csv"));
             CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get().parse(reader)) {
            for (CSVRecord record : parser) {
                recordsBySeries.computeIfAbsent(record.get("series_id"), ignored -> new ArrayList<>()).add(record);
            }
        }
        return recordsBySeries.values().stream()
                .flatMap(List::stream)
                .map(record -> new ElasticityObservation(
                        record.get("series_id"),
                        record.get("observation_id"),
                        record.get("instrument_or_segment"),
                        LocalDate.parse(record.get("observation_date")),
                        new BigDecimal(record.get("price")),
                        new BigDecimal(record.get("quantity_demanded")),
                        record.get("currency"),
                        record.get("quantity_unit"),
                        record.get("data_status")))
                .collect(Collectors.toList());
    }

    private Path dataPath(String fileName) {
        return Path.of(System.getProperty("bondiq.projectRoot"), "data", fileName);
    }

    private ElasticityObservation observation(String series, String id, String date, String price, String quantity) {
        return new ElasticityObservation(series, id, "Segment", LocalDate.parse(date),
                new BigDecimal(price), new BigDecimal(quantity), "INR", "UNITS", "SYNTHETIC");
    }

    private ElasticityPairRequest pairRequest(String price1, String price2,
                                              String quantity1, String quantity2, String source) {
        return new ElasticityPairRequest(
                "BOND-TEST",
                LocalDate.parse("2026-01-01"),
                LocalDate.parse("2026-02-01"),
                new BigDecimal(price1),
                new BigDecimal(price2),
                new BigDecimal(quantity1),
                new BigDecimal(quantity2),
                "INR",
                "UNITS",
                source);
    }

    private void assertDecimal(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected " + expected + " but was " + actual);
    }
}
