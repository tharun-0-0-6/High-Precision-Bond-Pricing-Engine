package integration;

import com.bondiq.entity.Bond;
import com.bondiq.persistence.CsvStorageService;
import com.bondiq.repository.BondRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvStorageServiceTest {

    private static final List<String> SUPPLIED_FILES = List.of(
            "sample_bonds.csv", "sample_market_data.csv", "sample_elasticity_data.csv",
            "expected_elasticity_results.csv", "sample_portfolios.csv",
            "sample_portfolio_bonds.csv", "sample_valuation_history.csv");

    @TempDir
    Path temporaryDirectory;

    @Test
    void loadsSuppliedDataAndLeavesEverySourceFileUntouched() throws Exception {
        Path source = Path.of(System.getProperty("bondiq.projectRoot"), "data");
        Path copy = temporaryDirectory.resolve("data");
        Files.createDirectories(copy);
        for (String fileName : SUPPLIED_FILES) {
            Files.copy(source.resolve(fileName), copy.resolve(fileName));
        }
        byte[][] expectedContents = new byte[SUPPLIED_FILES.size()][];
        for (int i = 0; i < SUPPLIED_FILES.size(); i++) {
            expectedContents[i] = Files.readAllBytes(copy.resolve(SUPPLIED_FILES.get(i)));
        }

        CsvStorageService storage = new CsvStorageService(copy.toString());
        storage.initialize();
        try {
            assertEquals(8, storage.bonds().size());
            assertEquals(8, storage.marketObservations().size());
            assertEquals(12, storage.elasticityObservations().size());
            assertEquals(3, storage.portfolios().size());
            assertEquals(8, storage.portfolioBonds().size());
            assertEquals(8, storage.valuations().size());
            assertEquals("SYNTHETIC_SAMPLE_DATA", storage.marketObservations().get(0).getSource());
            assertEquals("BOND001", storage.bonds().get(0).getInstrumentIdentifier());
            assertEquals("PORT001", storage.portfolios().get(0).getExternalId());
        } finally {
            storage.close();
        }

        for (int i = 0; i < SUPPLIED_FILES.size(); i++) {
            assertArrayEquals(expectedContents[i], Files.readAllBytes(copy.resolve(SUPPLIED_FILES.get(i))),
                    SUPPLIED_FILES.get(i) + " must not be changed during startup");
        }
    }

    @Test
    void createsOnlyCorrectHeadersForMissingStorageFiles() {
        Path copy = temporaryDirectory.resolve("empty-data");
        CsvStorageService storage = new CsvStorageService(copy.toString());
        storage.initialize();
        try {
            assertTrue(storage.bonds().isEmpty());
            assertTrue(storage.marketObservations().isEmpty());
            assertTrue(storage.portfolios().isEmpty());
            assertTrue(Files.exists(copy.resolve("sample_bonds.csv")));
            assertFalse(Files.exists(copy.resolve("expected_elasticity_results.csv")));
        } finally {
            storage.close();
        }
    }

    @Test
    void reportsMalformedRowsWithFileAndRowNumber() throws Exception {
        Path source = Path.of(System.getProperty("bondiq.projectRoot"), "data");
        Path copy = temporaryDirectory.resolve("malformed-data");
        Files.createDirectories(copy);
        for (String fileName : List.of("sample_bonds.csv", "sample_market_data.csv",
                "sample_elasticity_data.csv", "sample_portfolios.csv",
                "sample_portfolio_bonds.csv", "sample_valuation_history.csv")) {
            Files.copy(source.resolve(fileName), copy.resolve(fileName));
        }
        String content = Files.readString(copy.resolve("sample_bonds.csv"));
        Files.writeString(copy.resolve("sample_bonds.csv"), content.replace("1000.00,7.0000", "invalid,7.0000"));

        CsvStorageService storage = new CsvStorageService(copy.toString());
        IllegalStateException failure = assertThrows(IllegalStateException.class, storage::initialize);
        assertTrue(failure.getMessage().contains("sample_bonds.csv, row 2"));
    }

    @Test
    void persistsWritesWithBackupsAndReloadsSavedData() throws Exception {
        Path copy = temporaryDirectory.resolve("write-data");
        CsvStorageService storage = new CsvStorageService(copy.toString());
        storage.initialize();
        try {
            byte[] original = Files.readAllBytes(copy.resolve("sample_bonds.csv"));
            BondRepository repository = new BondRepository(storage);
            repository.save(new Bond(
                    "WRITE-TEST", "WRITE-TEST-IDENTIFIER", "Test Issuer", "USD",
                    new BigDecimal("1000"), new BigDecimal("0.05"),
                    LocalDate.of(2024, 1, 1), LocalDate.of(2029, 1, 1), 2,
                    "ACT_365_FIXED", "UNADJUSTED", new BigDecimal("1000")));
            assertEquals(1, repository.count());
            assertArrayEquals(original, Files.readAllBytes(copy.resolve("sample_bonds.csv.bak")));
        } finally {
            storage.close();
        }

        CsvStorageService reloaded = new CsvStorageService(copy.toString());
        reloaded.initialize();
        try {
            assertEquals(1, reloaded.bonds().size());
            assertEquals("WRITE-TEST-IDENTIFIER", reloaded.bonds().get(0).getInstrumentIdentifier());
        } finally {
            reloaded.close();
        }
    }

    @Test
    void failedTransactionRestoresInMemoryAndOnDiskState() throws Exception {
        Path copy = temporaryDirectory.resolve("rollback-data");
        CsvStorageService storage = new CsvStorageService(copy.toString());
        storage.initialize();
        try {
            byte[] original = Files.readAllBytes(copy.resolve("sample_bonds.csv"));
            assertThrows(IllegalStateException.class, () -> storage.transaction(() -> {
                storage.insertBond(new Bond(
                        "ROLLBACK-TEST", "ROLLBACK-TEST-IDENTIFIER", "Test Issuer", "USD",
                        new BigDecimal("1000"), new BigDecimal("0.05"),
                        LocalDate.of(2024, 1, 1), LocalDate.of(2029, 1, 1), 2,
                        "ACT_365_FIXED", "UNADJUSTED", new BigDecimal("1000")));
                storage.markDirty("bonds");
                throw new IllegalStateException("Simulated transaction failure");
            }));
            assertTrue(storage.bonds().isEmpty());
            assertArrayEquals(original, Files.readAllBytes(copy.resolve("sample_bonds.csv")));
        } finally {
            storage.close();
        }
    }

    @Test
    void preventsAnotherWriterFromOpeningTheSameDataDirectory() {
        Path copy = temporaryDirectory.resolve("locked-data");
        CsvStorageService first = new CsvStorageService(copy.toString());
        first.initialize();
        try {
            CsvStorageService second = new CsvStorageService(copy.toString());
            IllegalStateException failure = assertThrows(IllegalStateException.class, second::initialize);
            assertTrue(failure.getMessage().contains("Another BondIQ process"));
        } finally {
            first.close();
        }
    }
}
