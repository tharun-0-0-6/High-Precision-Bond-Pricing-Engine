package com.bondiq.persistence;

import com.bondiq.entity.Bond;
import com.bondiq.entity.BondTerms;
import com.bondiq.entity.CashFlow;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.entity.MarketObservation;
import com.bondiq.entity.Portfolio;
import com.bondiq.entity.PortfolioBond;
import com.bondiq.entity.Valuation;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

@Service
public class CsvStorageService {

    private static final List<String> BOND_HEADERS = List.of(
            "bond_id", "issuer_name", "currency", "face_value", "coupon_rate_pct",
            "coupon_frequency_per_year", "issue_date", "maturity_date", "day_count_convention",
            "business_day_convention", "payment_frequency", "principal_repayment_type",
            "redemption_value_per_100", "is_zero_coupon", "description");
    private static final List<String> MARKET_HEADERS = List.of(
            "market_data_id", "bond_id", "valuation_date", "settlement_date", "market_yield_pct",
            "yield_compounding", "yield_frequency_per_year", "clean_price_per_100",
            "accrued_interest_per_100", "dirty_price_per_100", "price_basis", "data_status");
    private static final List<String> ELASTICITY_HEADERS = List.of(
            "series_id", "observation_id", "observation_date", "instrument_or_segment", "price",
            "quantity_demanded", "currency", "quantity_unit", "data_status");
    private static final List<String> PORTFOLIO_HEADERS = List.of(
            "portfolio_id", "portfolio_name", "owner_reference", "base_currency", "created_date",
            "description", "data_status");
    private static final List<String> HOLDING_HEADERS = List.of(
            "holding_id", "portfolio_id", "bond_id", "quantity_units", "face_value_per_unit",
            "acquisition_date", "cost_price_per_100", "currency", "data_status");
    private static final List<String> VALUATION_HEADERS = List.of(
            "valuation_id", "portfolio_id", "holding_id", "bond_id", "market_data_id",
            "valuation_date", "quantity_units", "face_value_per_unit", "clean_price_per_100",
            "accrued_interest_per_100", "dirty_price_per_100", "clean_market_value",
            "accrued_interest_value", "dirty_market_value", "currency", "data_status");
    private static final List<String> TERMS_HEADERS = List.of(
            "bond_terms_id", "bond_id", "version_number", "face_value", "coupon_rate_pct",
            "issue_date", "maturity_date", "coupon_frequency_per_year", "day_count_convention",
            "business_day_convention", "principal_repayment_type", "redemption_value_per_100",
            "is_zero_coupon", "recorded_at");
    private static final List<String> MARKET_METADATA_HEADERS = List.of(
            "market_data_id", "internal_id", "observation_time", "source", "imported_at");
    private static final List<String> ELASTICITY_METADATA_HEADERS = List.of(
            "observation_id", "internal_id", "bond_id", "source", "market_context");
    private static final List<String> VALUATION_METADATA_HEADERS = List.of(
            "valuation_id", "internal_id", "bond_terms_id", "created_at",
            "calculation_inputs_json", "data_status", "settlement_date", "market_yield_decimal");
    private static final List<String> CASH_FLOW_HEADERS = List.of(
            "cash_flow_id", "bond_id", "bond_terms_id", "period_number", "accrual_start_date",
            "accrual_end_date", "unadjusted_payment_date", "payment_date", "year_fraction",
            "coupon_amount", "principal_amount", "total_amount", "reference_periods_json", "currency");
    private static final List<String> BOND_METADATA_HEADERS =
            List.of("bond_id", "instrument_identifier");

    private final String configuredDataDirectory;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);
    private final ThreadLocal<Integer> transactionDepth = ThreadLocal.withInitial(() -> 0);
    private final Set<String> dirtyTables = new HashSet<>();
    private final List<Bond> bonds = new ArrayList<>();
    private final List<MarketObservation> marketObservations = new ArrayList<>();
    private final List<ElasticityObservation> elasticityObservations = new ArrayList<>();
    private final List<Portfolio> portfolios = new ArrayList<>();
    private final List<PortfolioBond> portfolioBonds = new ArrayList<>();
    private final List<Valuation> valuations = new ArrayList<>();
    private final List<CashFlow> cashFlows = new ArrayList<>();
    private final List<BondTerms> bondTerms = new ArrayList<>();
    private final Map<String, Map<String, String>> marketMetadata = new HashMap<>();
    private final Map<String, Map<String, String>> elasticityMetadata = new HashMap<>();
    private final Map<String, Map<String, String>> valuationMetadata = new HashMap<>();
    private final Map<String, String> bondMetadata = new HashMap<>();
    private final Map<String, Map<String, String>> originalBondRows = new HashMap<>();
    private final Map<String, Long> originalBondTermIds = new HashMap<>();
    private final Set<Long> termIds = new HashSet<>();

    private Path dataDirectory;
    private FileChannel lockChannel;
    private FileLock fileLock;
    private long nextTermsId = 1;
    private long nextMarketId = 1;
    private long nextElasticityId = 1;
    private long nextPortfolioId = 1;
    private long nextHoldingId = 1;
    private long nextValuationId = 1;
    private long nextCashFlowId = 1;

    public CsvStorageService(@Value("${bondiq.data-directory:}") String configuredDataDirectory) {
        this.configuredDataDirectory = configuredDataDirectory == null ? "" : configuredDataDirectory.trim();
    }

    @PostConstruct
    public void initialize() {
        lock.writeLock().lock();
        try {
            dataDirectory = resolveDataDirectory(configuredDataDirectory);
            Files.createDirectories(dataDirectory);
            acquireWriterLock();
            for (CsvTable table : CsvTable.values()) {
                ensureHeaderOnlyFile(table);
            }
            loadAll();
        } catch (IOException exception) {
            releaseWriterLock();
            throw new IllegalStateException("Unable to initialize CSV storage in " + dataDirectory, exception);
        } catch (RuntimeException exception) {
            releaseWriterLock();
            throw exception;
        } finally {
            lock.writeLock().unlock();
        }
    }

    @PreDestroy
    public void close() {
        releaseWriterLock();
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public List<Bond> bonds() { return read(() -> List.copyOf(bonds)); }
    public List<MarketObservation> marketObservations() { return read(() -> List.copyOf(marketObservations)); }
    public List<ElasticityObservation> elasticityObservations() { return read(() -> List.copyOf(elasticityObservations)); }
    public List<Portfolio> portfolios() { return read(() -> List.copyOf(portfolios)); }
    public List<PortfolioBond> portfolioBonds() { return read(() -> List.copyOf(portfolioBonds)); }
    public List<Valuation> valuations() { return read(() -> List.copyOf(valuations)); }
    public List<CashFlow> cashFlows() { return read(() -> List.copyOf(cashFlows)); }
    public List<BondTerms> bondTerms() { return read(() -> List.copyOf(bondTerms)); }

    public <T> T read(Supplier<T> action) {
        lock.readLock().lock();
        try {
            return action.get();
        } finally {
            lock.readLock().unlock();
        }
    }

    public <T> T transaction(Supplier<T> action) {
        lock.writeLock().lock();
        int depth = transactionDepth.get();
        boolean outermost = depth == 0;
        transactionDepth.set(depth + 1);
        try {
            T result = action.get();
            if (outermost) {
                persistDirtyTables();
            }
            return result;
        } catch (RuntimeException | Error exception) {
            if (outermost) {
                try {
                    loadAll();
                } catch (RuntimeException reloadException) {
                    exception.addSuppressed(reloadException);
                }
            }
            throw exception;
        } finally {
            transactionDepth.set(depth);
            if (depth == 0) {
                transactionDepth.remove();
            }
            lock.writeLock().unlock();
        }
    }

    public void markDirty(String table) {
        if (transactionDepth.get() == 0) {
            throw new IllegalStateException("CSV table changes must be made inside a storage transaction");
        }
        dirtyTables.add(table);
    }

    public void insertBond(Bond bond) {
        if (!bonds.contains(bond)) {
            bonds.add(bond);
        }
        for (BondTerms terms : bond.getTermsHistory()) {
            if (!bondTerms.contains(terms)) {
                if (terms.getId() == null) {
                    terms.assignId(nextTermsId++);
                }
                bondTerms.add(terms);
            }
        }
    }

    public void removeBond(Bond bond) { bonds.remove(bond); }
    public void insertMarketObservation(MarketObservation observation) {
        if (observation.getId() == null) observation.assignId(nextMarketId++);
        if (observation.getMarketDataId() == null || observation.getMarketDataId().isBlank()) {
            observation.assignMarketDataId(String.format("MKT_API_%05d", observation.getId()));
        }
        if (!marketObservations.contains(observation)) marketObservations.add(observation);
    }
    public void insertElasticityObservation(ElasticityObservation observation) {
        if (observation.getId() == null) observation.assignId(nextElasticityId++);
        if (observation.getSeriesId() == null || observation.getSeriesId().isBlank()) {
            String bondId = observation.getBond() == null ? "USER" : observation.getBond().getBondId();
            observation.assignSeriesDetails("BOND-" + bondId, String.format("OBS%05d", observation.getId()),
                    observation.getBond() == null ? "User supplied segment"
                            : observation.getBond().getInstrumentIdentifier(), "UNITS", observation.getSource());
        }
        if (!elasticityObservations.contains(observation)) elasticityObservations.add(observation);
    }
    public void insertPortfolio(Portfolio portfolio) {
        if (portfolio.getId() == null) portfolio.assignId(nextPortfolioId++);
        if (portfolio.getExternalId() == null || portfolio.getExternalId().isBlank()) {
            portfolio.setExternalId(String.format("PORT%03d", portfolio.getId()));
        }
        for (PortfolioBond holding : portfolio.getHoldings()) {
            if (holding.getId() == null) holding.assignId(nextHoldingId++);
            if (holding.getHoldingId() == null || holding.getHoldingId().isBlank()) {
                holding.setHoldingId(String.format("HOLD%03d", holding.getId()));
            }
            if (!portfolioBonds.contains(holding)) portfolioBonds.add(holding);
        }
        if (!portfolios.contains(portfolio)) portfolios.add(portfolio);
    }
    public void removePortfolio(Portfolio portfolio) {
        portfolios.remove(portfolio);
        portfolioBonds.removeIf(holding -> holding.getPortfolio().equals(portfolio));
    }

    public void removePortfolioHolding(Portfolio portfolio, String bondId) {
        portfolioBonds.removeIf(holding -> holding.getPortfolio().equals(portfolio)
                && holding.getBond().getBondId().equals(bondId));
    }
    public void insertValuation(Valuation valuation) {
        if (valuation.getId() == null) valuation.assignId(nextValuationId++);
        if (valuation.getExternalId() == null || valuation.getExternalId().isBlank()) {
            valuation.setExternalId(String.format("VAL%03d", valuation.getId()));
        }
        if (!valuations.contains(valuation)) valuations.add(valuation);
    }
    public void insertCashFlow(CashFlow cashFlow) {
        if (cashFlow.getId() == null) cashFlow.assignId(nextCashFlowId++);
        if (!cashFlows.contains(cashFlow)) cashFlows.add(cashFlow);
    }

    public void deleteAll(String table) {
        switch (table) {
            case "bonds" -> {
                bonds.clear(); bondTerms.clear(); bondMetadata.clear(); originalBondRows.clear();
                originalBondTermIds.clear(); termIds.clear(); nextTermsId = 1;
            }
            case "market" -> { marketObservations.clear(); marketMetadata.clear(); nextMarketId = 1; }
            case "elasticity" -> { elasticityObservations.clear(); elasticityMetadata.clear(); nextElasticityId = 1; }
            case "portfolios" -> {
                portfolios.clear(); portfolioBonds.clear(); nextPortfolioId = 1; nextHoldingId = 1;
            }
            case "valuations" -> { valuations.clear(); valuationMetadata.clear(); nextValuationId = 1; }
            case "cashflows" -> { cashFlows.clear(); nextCashFlowId = 1; }
            default -> throw new IllegalArgumentException("Unknown CSV table: " + table);
        }
        markDirty(table);
    }

    public void removeCashFlow(CashFlow cashFlow) { cashFlows.remove(cashFlow); }
    public void removeValuation(Valuation valuation) { valuations.remove(valuation); }
    public void removeMarketObservation(MarketObservation observation) { marketObservations.remove(observation); }
    public void removeElasticityObservation(ElasticityObservation observation) { elasticityObservations.remove(observation); }

    private void loadAll() {
        bonds.clear();
        marketObservations.clear();
        elasticityObservations.clear();
        portfolios.clear();
        portfolioBonds.clear();
        valuations.clear();
        cashFlows.clear();
        bondTerms.clear();
        marketMetadata.clear();
        elasticityMetadata.clear();
        valuationMetadata.clear();
        bondMetadata.clear();
        originalBondRows.clear();
        originalBondTermIds.clear();
        termIds.clear();
        nextTermsId = nextMarketId = nextElasticityId = nextPortfolioId = 1;
        nextHoldingId = nextValuationId = nextCashFlowId = 1;

        loadBondMetadata();
        loadBonds();
        loadMarketMetadata();
        loadMarketObservations();
        loadElasticityMetadata();
        loadElasticityObservations();
        loadPortfolios();
        loadPortfolioHoldings();
        loadValuationMetadata();
        loadValuations();
        loadCashFlows();
        validateRelationships();
        dirtyTables.clear();
    }

    private void loadBondMetadata() {
        Set<String> identifiers = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.BOND_METADATA)) {
            long number = rowNumber(row);
            String bondId = required(row, "bond_id", CsvTable.BOND_METADATA, number);
            String identifier = required(row, "instrument_identifier", CsvTable.BOND_METADATA, number);
            if (bondMetadata.putIfAbsent(bondId, identifier) != null) {
                fail(CsvTable.BOND_METADATA, number, "duplicate bond_id " + bondId);
            }
            if (!identifiers.add(identifier)) {
                fail(CsvTable.BOND_METADATA, number, "duplicate instrument_identifier " + identifier);
            }
        }
    }

    private void loadBonds() {
        Map<String, List<Map<String, String>>> versions = new LinkedHashMap<>();
        for (Map<String, String> row : rows(CsvTable.TERMS)) {
            String bondId = required(row, "bond_id", CsvTable.TERMS, rowNumber(row));
            versions.computeIfAbsent(bondId, ignored -> new ArrayList<>()).add(row);
        }
        for (Map<String, String> row : rows(CsvTable.BONDS)) {
            long number = rowNumber(row);
            String bondId = required(row, "bond_id", CsvTable.BONDS, number);
            String issuer = required(row, "issuer_name", CsvTable.BONDS, number);
            String currency = currency(required(row, "currency", CsvTable.BONDS, number),
                    CsvTable.BONDS, number);
            BigDecimal faceValue = decimal(row, "face_value", CsvTable.BONDS, number);
            BigDecimal couponRate = decimal(row, "coupon_rate_pct", CsvTable.BONDS, number).movePointLeft(2);
            LocalDate issueDate = date(row, "issue_date", CsvTable.BONDS, number);
            LocalDate maturityDate = date(row, "maturity_date", CsvTable.BONDS, number);
            int frequency = integer(row, "coupon_frequency_per_year", CsvTable.BONDS, number);
            int paymentFrequency = integer(row, "payment_frequency", CsvTable.BONDS, number);
            if (frequency != paymentFrequency) fail(CsvTable.BONDS, number, "payment_frequency must match coupon frequency");
            BigDecimal redemptionValue = decimal(row, "redemption_value_per_100", CsvTable.BONDS, number);
            String dayCount = required(row, "day_count_convention", CsvTable.BONDS, number);
            if (dayCount.equals("30_360_US")) dayCount = "THIRTY_360_US";
            String businessDay = required(row, "business_day_convention", CsvTable.BONDS, number);
            String repaymentType = required(row, "principal_repayment_type", CsvTable.BONDS, number);
            boolean zeroCoupon = bool(row, "is_zero_coupon", CsvTable.BONDS, number);
            List<Map<String, String>> history = versions.remove(bondId);
            history = history == null ? List.of() : history.stream()
                    .sorted(Comparator.comparingInt(value -> integer(value, "version_number", CsvTable.TERMS, rowNumber(value))))
                    .toList();
            Bond bond;
            if (history.isEmpty()) {
                bond = new Bond(bondId, bondMetadata.getOrDefault(bondId, bondId), issuer, currency, faceValue, couponRate, issueDate,
                        maturityDate, frequency, dayCount, businessDay,
                        faceValue.multiply(redemptionValue).movePointLeft(2), repaymentType, zeroCoupon);
                BondTerms initialTerms = new BondTerms(bond, 1, faceValue, couponRate, issueDate,
                        maturityDate, frequency, dayCount, businessDay,
                        faceValue.multiply(redemptionValue).movePointLeft(2), repaymentType,
                        zeroCoupon, Instant.EPOCH);
                assignTermsId(initialTerms, nextTermsId++);
                bond.restoreTermsHistory(List.of(initialTerms));
            } else {
                Map<String, String> first = history.get(0);
                bond = new Bond(bondId, bondMetadata.getOrDefault(bondId, bondId), issuer, currency,
                        decimal(first, "face_value", CsvTable.TERMS, rowNumber(first)),
                        decimal(first, "coupon_rate_pct", CsvTable.TERMS, rowNumber(first)).movePointLeft(2),
                        date(first, "issue_date", CsvTable.TERMS, rowNumber(first)),
                        date(first, "maturity_date", CsvTable.TERMS, rowNumber(first)),
                        integer(first, "coupon_frequency_per_year", CsvTable.TERMS, rowNumber(first)),
                        required(first, "day_count_convention", CsvTable.TERMS, rowNumber(first)),
                        required(first, "business_day_convention", CsvTable.TERMS, rowNumber(first)),
                        decimal(first, "face_value", CsvTable.TERMS, rowNumber(first))
                                .multiply(decimal(first, "redemption_value_per_100", CsvTable.TERMS, rowNumber(first)))
                                .movePointLeft(2),
                        required(first, "principal_repayment_type", CsvTable.TERMS, rowNumber(first)),
                        bool(first, "is_zero_coupon", CsvTable.TERMS, rowNumber(first)));
                List<BondTerms> restoredTerms = history.stream()
                        .map(termRow -> termsFromRow(bond, termRow)).toList();
                bond.restoreTermsHistory(restoredTerms);
                if (bond.getCurrentTerms().getVersionNumber() != history.size()) {
                    fail(CsvTable.TERMS, rowNumber(history.get(history.size() - 1)), "term versions must start at 1 and be consecutive");
                }
                validateCurrentBondRow(bond, row, number);
            }
            bond.setDescription(row.get("description"));
            originalBondRows.put(bondId, Map.copyOf(row));
            originalBondTermIds.put(bondId, bond.getCurrentTerms().getId());
            if (bonds.stream().anyMatch(existing -> existing.getBondId().equals(bondId))) {
                fail(CsvTable.BONDS, number, "duplicate bond_id " + bondId);
            }
            if (bonds.stream().anyMatch(existing -> existing.getInstrumentIdentifier()
                    .equals(bond.getInstrumentIdentifier()))) {
                fail(CsvTable.BONDS, number, "duplicate instrument identifier " + bond.getInstrumentIdentifier());
            }
            bonds.add(bond);
            bondTerms.addAll(bond.getTermsHistory());
        }
        if (!versions.isEmpty()) {
            throw new IllegalStateException("File bond_terms_history.csv references unknown bond_id "
                    + versions.keySet().iterator().next());
        }
        for (String bondId : bondMetadata.keySet()) {
            if (bonds.stream().noneMatch(bond -> bond.getBondId().equals(bondId))) {
                throw new IllegalStateException("File bond_metadata.csv references unknown bond_id " + bondId);
            }
        }
    }

    private void validateCurrentBondRow(Bond bond, Map<String, String> row, long number) {
        BondTerms current = bond.getCurrentTerms();
        BigDecimal rowFace = decimal(row, "face_value", CsvTable.BONDS, number);
        BigDecimal rowCoupon = decimal(row, "coupon_rate_pct", CsvTable.BONDS, number).movePointLeft(2);
        BigDecimal rowRedemption = rowFace.multiply(
                decimal(row, "redemption_value_per_100", CsvTable.BONDS, number)).movePointLeft(2);
        if (current.getFaceValue().compareTo(rowFace) != 0
                || current.getCouponRateDecimal().compareTo(rowCoupon) != 0
                || !current.getIssueDate().equals(date(row, "issue_date", CsvTable.BONDS, number))
                || !current.getMaturityDate().equals(date(row, "maturity_date", CsvTable.BONDS, number))
                || current.getCouponFrequency() != integer(row, "coupon_frequency_per_year", CsvTable.BONDS, number)
                || current.getRedemptionAmount().compareTo(rowRedemption) != 0) {
            fail(CsvTable.BONDS, number, "current bond terms do not match bond_terms_history.csv");
        }
    }

    private void loadTermsRow(BondTerms terms, Map<String, String> row) {
        long id = longValue(row, "bond_terms_id", CsvTable.TERMS, rowNumber(row));
        if (id <= 0 || !termIds.add(id)) {
            fail(CsvTable.TERMS, rowNumber(row), "bond_terms_id must be unique and positive");
        }
        terms.assignId(id);
        nextTermsId = Math.max(nextTermsId, id + 1);
    }

    private BondTerms termsFromRow(Bond bond, Map<String, String> row) {
        long number = rowNumber(row);
        int version = integer(row, "version_number", CsvTable.TERMS, number);
        BigDecimal face = decimal(row, "face_value", CsvTable.TERMS, number);
        BigDecimal coupon = decimal(row, "coupon_rate_pct", CsvTable.TERMS, number).movePointLeft(2);
        BigDecimal redemption = face.multiply(
                decimal(row, "redemption_value_per_100", CsvTable.TERMS, number)).movePointLeft(2);
        BondTerms terms = new BondTerms(bond, version, face, coupon,
                date(row, "issue_date", CsvTable.TERMS, number),
                date(row, "maturity_date", CsvTable.TERMS, number),
                integer(row, "coupon_frequency_per_year", CsvTable.TERMS, number),
                required(row, "day_count_convention", CsvTable.TERMS, number),
                required(row, "business_day_convention", CsvTable.TERMS, number),
                redemption, required(row, "principal_repayment_type", CsvTable.TERMS, number),
                bool(row, "is_zero_coupon", CsvTable.TERMS, number),
                instant(row.get("recorded_at"), CsvTable.TERMS, number));
        loadTermsRow(terms, row);
        return terms;
    }

    private void assignTermsId(BondTerms terms, long id) {
        terms.assignId(id);
        termIds.add(id);
    }

    private void loadMarketMetadata() {
        for (Map<String, String> row : rows(CsvTable.MARKET_METADATA)) {
            String id = required(row, "market_data_id", CsvTable.MARKET_METADATA, rowNumber(row));
            if (marketMetadata.putIfAbsent(id, row) != null) {
                fail(CsvTable.MARKET_METADATA, rowNumber(row), "duplicate market_data_id " + id);
            }
        }
    }

    private void loadMarketObservations() {
        Set<String> ids = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.MARKET)) {
            long number = rowNumber(row);
            String id = required(row, "market_data_id", CsvTable.MARKET, number);
            String bondId = required(row, "bond_id", CsvTable.MARKET, number);
            Bond bond = findBond(bondId, CsvTable.MARKET, number);
            if (!ids.add(id)) fail(CsvTable.MARKET, number, "duplicate market_data_id " + id);
            LocalDate valuationDate = date(row, "valuation_date", CsvTable.MARKET, number);
            LocalDate settlementDate = date(row, "settlement_date", CsvTable.MARKET, number);
            BigDecimal clean = decimal(row, "clean_price_per_100", CsvTable.MARKET, number);
            BigDecimal accrued = decimal(row, "accrued_interest_per_100", CsvTable.MARKET, number);
            BigDecimal dirty = decimal(row, "dirty_price_per_100", CsvTable.MARKET, number);
            if (clean.signum() <= 0 || accrued.signum() < 0 || dirty.signum() <= 0
                    || dirty.subtract(clean.add(accrued)).abs().compareTo(new BigDecimal("0.00000001")) > 0) {
                fail(CsvTable.MARKET, number, "prices must be valid and dirty price must equal clean price plus accrued interest");
            }
            int freq = integer(row, "yield_frequency_per_year", CsvTable.MARKET, number);
            String priceBasis = required(row, "price_basis", CsvTable.MARKET, number);
            if (!Set.of(1, 2, 4, 12).contains(freq) || !priceBasis.equals("PER_100_FACE")) {
                fail(CsvTable.MARKET, number, "unsupported yield frequency or price basis");
            }
            Map<String, String> metadata = marketMetadata.get(id);
            long internalId = metadata == null ? nextMarketId : longValue(metadata, "internal_id", CsvTable.MARKET_METADATA, rowNumber(metadata));
            if (internalId <= 0 || marketObservations.stream().anyMatch(value -> value.getId() == internalId)) {
                fail(CsvTable.MARKET, number, "market observation internal_id must be unique and positive");
            }
            nextMarketId = Math.max(nextMarketId, internalId + 1);
            MarketObservation observation = new MarketObservation(bond, valuationDate, nullableTime(metadata == null ? null : metadata.get("observation_time")),
                    decimal(row, "market_yield_pct", CsvTable.MARKET, number).movePointLeft(2),
                    clean, bond.getCurrency(), metadata == null ? "SYNTHETIC_SAMPLE_DATA"
                    : required(metadata, "source", CsvTable.MARKET_METADATA, rowNumber(metadata)),
                    metadata == null ? Instant.EPOCH
                            : instant(metadata.get("imported_at"), CsvTable.MARKET_METADATA, rowNumber(metadata)),
                    id, settlementDate, dirty, accrued,
                    required(row, "yield_compounding", CsvTable.MARKET, number), freq,
                    priceBasis, required(row, "data_status", CsvTable.MARKET, number));
            observation.assignId(internalId);
            marketObservations.add(observation);
        }
        for (String id : marketMetadata.keySet()) {
            if (!ids.contains(id)) throw new IllegalStateException(
                    "File market_observation_metadata.csv references unknown market_data_id " + id);
        }
    }

    private void loadElasticityMetadata() {
        for (Map<String, String> row : rows(CsvTable.ELASTICITY_METADATA)) {
            String id = required(row, "observation_id", CsvTable.ELASTICITY_METADATA, rowNumber(row));
            if (elasticityMetadata.putIfAbsent(id, row) != null) {
                fail(CsvTable.ELASTICITY_METADATA, rowNumber(row), "duplicate observation_id " + id);
            }
        }
    }

    private void loadElasticityObservations() {
        Set<String> keys = new HashSet<>();
        Set<String> observationIds = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.ELASTICITY)) {
            long number = rowNumber(row);
            String seriesId = required(row, "series_id", CsvTable.ELASTICITY, number);
            String observationId = required(row, "observation_id", CsvTable.ELASTICITY, number);
            if (!keys.add(seriesId + "|" + observationId) || !observationIds.add(observationId)) {
                fail(CsvTable.ELASTICITY, number, "duplicate elasticity observation identifier");
            }
            BigDecimal price = decimal(row, "price", CsvTable.ELASTICITY, number);
            BigDecimal quantity = decimal(row, "quantity_demanded", CsvTable.ELASTICITY, number);
            if (price.signum() <= 0 || quantity.signum() < 0) {
                fail(CsvTable.ELASTICITY, number, "price must be positive and quantity must not be negative");
            }
            Map<String, String> metadata = elasticityMetadata.get(observationId);
            Bond bond = metadata == null || blank(metadata.get("bond_id"))
                    ? null : findBond(metadata.get("bond_id"), CsvTable.ELASTICITY_METADATA, rowNumber(metadata));
            long id = metadata == null ? nextElasticityId
                    : longValue(metadata, "internal_id", CsvTable.ELASTICITY_METADATA, rowNumber(metadata));
            if (id <= 0 || elasticityObservations.stream().anyMatch(value -> value.getId() == id)) {
                fail(CsvTable.ELASTICITY, number, "elasticity internal_id must be unique and positive");
            }
            nextElasticityId = Math.max(nextElasticityId, id + 1);
            ElasticityObservation observation = new ElasticityObservation(bond, seriesId, observationId,
                    required(row, "instrument_or_segment", CsvTable.ELASTICITY, number),
                    date(row, "observation_date", CsvTable.ELASTICITY, number), price, quantity,
                    currency(required(row, "currency", CsvTable.ELASTICITY, number), CsvTable.ELASTICITY, number),
                    metadata == null ? null : metadata.get("source"),
                    metadata == null ? null : metadata.get("market_context"),
                    required(row, "quantity_unit", CsvTable.ELASTICITY, number),
                    required(row, "data_status", CsvTable.ELASTICITY, number));
            observation.assignId(id);
            elasticityObservations.add(observation);
        }
        for (String id : elasticityMetadata.keySet()) {
            if (!observationIds.contains(id)) {
                throw new IllegalStateException("File elasticity_metadata.csv references unknown observation_id " + id);
            }
        }
    }

    private void loadPortfolios() {
        Set<String> ids = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.PORTFOLIOS)) {
            long number = rowNumber(row);
            String externalId = required(row, "portfolio_id", CsvTable.PORTFOLIOS, number);
            if (!ids.add(externalId)) fail(CsvTable.PORTFOLIOS, number, "duplicate portfolio_id " + externalId);
            Portfolio portfolio = new Portfolio(required(row, "portfolio_name", CsvTable.PORTFOLIOS, number),
                    currency(required(row, "base_currency", CsvTable.PORTFOLIOS, number), CsvTable.PORTFOLIOS, number),
                    row.get("description"),
                    date(row, "created_date", CsvTable.PORTFOLIOS, number).atStartOfDay().toInstant(ZoneOffset.UTC));
            portfolio.assignId(nextPortfolioId++);
            portfolio.setExternalId(externalId);
            portfolio.setOwnerReference(row.get("owner_reference"));
            portfolio.setDataStatus(row.get("data_status"));
            portfolios.add(portfolio);
        }
    }

    private void loadPortfolioHoldings() {
        Set<String> ids = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.HOLDINGS)) {
            long number = rowNumber(row);
            String holdingId = required(row, "holding_id", CsvTable.HOLDINGS, number);
            String portfolioId = required(row, "portfolio_id", CsvTable.HOLDINGS, number);
            String bondId = required(row, "bond_id", CsvTable.HOLDINGS, number);
            if (!ids.add(holdingId)) fail(CsvTable.HOLDINGS, number, "duplicate holding_id " + holdingId);
            Portfolio portfolio = findPortfolio(portfolioId, number);
            Bond bond = findBond(bondId, CsvTable.HOLDINGS, number);
            BigDecimal units = decimal(row, "quantity_units", CsvTable.HOLDINGS, number);
            BigDecimal facePerUnit = decimal(row, "face_value_per_unit", CsvTable.HOLDINGS, number);
            BigDecimal held = units.multiply(facePerUnit);
            String currency = currency(required(row, "currency", CsvTable.HOLDINGS, number), CsvTable.HOLDINGS, number);
            if (units.signum() <= 0 || facePerUnit.signum() <= 0
                    || !currency.equals(bond.getCurrency()) || !currency.equals(portfolio.getBaseCurrency())) {
                fail(CsvTable.HOLDINGS, number, "holding quantity, face value, or currency is invalid");
            }
            PortfolioBond holding = portfolio.addBond(bond, held, units, facePerUnit,
                    date(row, "acquisition_date", CsvTable.HOLDINGS, number),
                    optionalDecimal(row.get("cost_price_per_100"), CsvTable.HOLDINGS, number),
                    holdingId, row.get("data_status"));
            holding.assignId(nextHoldingId++);
            portfolioBonds.add(holding);
        }
    }

    private void loadValuationMetadata() {
        for (Map<String, String> row : rows(CsvTable.VALUATION_METADATA)) {
            String id = required(row, "valuation_id", CsvTable.VALUATION_METADATA, rowNumber(row));
            if (valuationMetadata.putIfAbsent(id, row) != null) {
                fail(CsvTable.VALUATION_METADATA, rowNumber(row), "duplicate valuation_id " + id);
            }
        }
    }

    private void loadValuations() {
        Set<String> ids = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.VALUATIONS)) {
            long number = rowNumber(row);
            String externalId = required(row, "valuation_id", CsvTable.VALUATIONS, number);
            if (!ids.add(externalId)) fail(CsvTable.VALUATIONS, number, "duplicate valuation_id " + externalId);
            Bond bond = findBond(required(row, "bond_id", CsvTable.VALUATIONS, number), CsvTable.VALUATIONS, number);
            Map<String, String> metadata = valuationMetadata.get(externalId);
            BondTerms terms = metadata == null ? bond.getCurrentTerms()
                    : findTerms(longValue(metadata, "bond_terms_id", CsvTable.VALUATION_METADATA, rowNumber(metadata)));
            String marketDataId = row.get("market_data_id");
            MarketObservation market = blank(marketDataId) ? null : findMarket(marketDataId, number);
            if (market != null && !market.getBond().getBondId().equals(bond.getBondId())) {
                fail(CsvTable.VALUATIONS, number, "market_data_id belongs to a different bond");
            }
            String portfolioId = row.get("portfolio_id");
            String holdingId = row.get("holding_id");
            if (!blank(portfolioId) || !blank(holdingId)) {
                if (blank(portfolioId) || blank(holdingId)) {
                    fail(CsvTable.VALUATIONS, number, "portfolio_id and holding_id must be provided together");
                }
                PortfolioBond holding = findHolding(holdingId, number);
                if (!holding.getPortfolio().getExternalId().equals(portfolioId)
                        || !holding.getBond().getBondId().equals(bond.getBondId())) {
                    fail(CsvTable.VALUATIONS, number, "valuation holding must match its portfolio and bond");
                }
            }
            String currency = currency(required(row, "currency", CsvTable.VALUATIONS, number), CsvTable.VALUATIONS, number);
            if (!bond.getCurrency().equals(currency)) fail(CsvTable.VALUATIONS, number, "valuation currency must match bond");
            BigDecimal quantity = decimal(row, "quantity_units", CsvTable.VALUATIONS, number);
            BigDecimal facePerUnit = decimal(row, "face_value_per_unit", CsvTable.VALUATIONS, number);
            BigDecimal clean = decimal(row, "clean_price_per_100", CsvTable.VALUATIONS, number);
            BigDecimal accrued = decimal(row, "accrued_interest_per_100", CsvTable.VALUATIONS, number);
            BigDecimal dirty = decimal(row, "dirty_price_per_100", CsvTable.VALUATIONS, number);
            validateValuationValues(row, number, quantity, facePerUnit, clean, accrued, dirty);
            long id = metadata == null ? nextValuationId
                    : longValue(metadata, "internal_id", CsvTable.VALUATION_METADATA, rowNumber(metadata));
            if (id <= 0 || valuations.stream().anyMatch(value -> value.getId() == id)) {
                fail(CsvTable.VALUATIONS, number, "valuation internal_id must be unique and positive");
            }
            nextValuationId = Math.max(nextValuationId, id + 1);
            Valuation valuation = new Valuation(terms, market,
                    date(row, "valuation_date", CsvTable.VALUATIONS, number),
                    metadata == null
                            ? (market == null ? date(row, "valuation_date", CsvTable.VALUATIONS, number)
                                    : market.getSettlementDate())
                            : date(metadata, "settlement_date", CsvTable.VALUATION_METADATA, rowNumber(metadata)),
                    metadata == null
                            ? (market == null ? BigDecimal.ZERO : market.getMarketYieldDecimal())
                            : decimal(metadata, "market_yield_decimal", CsvTable.VALUATION_METADATA, rowNumber(metadata)),
                    clean, dirty, accrued, currency,
                    metadata == null ? "{}" : required(metadata, "calculation_inputs_json",
                            CsvTable.VALUATION_METADATA, rowNumber(metadata)),
                    metadata == null ? date(row, "valuation_date", CsvTable.VALUATIONS, number)
                            .atStartOfDay().toInstant(ZoneOffset.UTC)
                            : instant(metadata.get("created_at"), CsvTable.VALUATION_METADATA, rowNumber(metadata)));
            valuation.assignId(id);
            valuation.setExternalId(externalId);
            valuation.setDataStatus(row.get("data_status"));
            valuation.setPortfolioSnapshot(blank(portfolioId) ? null : portfolioId,
                    blank(holdingId) ? null : holdingId, quantity, facePerUnit);
            valuations.add(valuation);
        }
        for (String id : valuationMetadata.keySet()) {
            if (!ids.contains(id)) throw new IllegalStateException(
                    "File valuation_metadata.csv references unknown valuation_id " + id);
        }
    }

    private void validateValuationValues(Map<String, String> row, long number,
                                         BigDecimal quantity, BigDecimal facePerUnit,
                                         BigDecimal clean, BigDecimal accrued, BigDecimal dirty) {
        if (quantity.signum() <= 0 || facePerUnit.signum() <= 0 || clean.signum() <= 0
                || accrued.signum() < 0 || dirty.signum() <= 0
                || dirty.subtract(clean.add(accrued)).abs().compareTo(new BigDecimal("0.00000001")) > 0) {
            fail(CsvTable.VALUATIONS, number, "valuation quantities and prices must be valid; dirty price must equal clean plus accrued");
        }
        BigDecimal face = quantity.multiply(facePerUnit);
        validateMoney(row, "clean_market_value", face.multiply(clean).movePointLeft(2), number);
        validateMoney(row, "accrued_interest_value", face.multiply(accrued).movePointLeft(2), number);
        validateMoney(row, "dirty_market_value", face.multiply(dirty).movePointLeft(2), number);
    }

    private void validateMoney(Map<String, String> row, String column, BigDecimal expected, long number) {
        BigDecimal actual = decimal(row, column, CsvTable.VALUATIONS, number);
        if (actual.setScale(2, RoundingMode.HALF_UP).compareTo(expected.setScale(2, RoundingMode.HALF_UP)) != 0) {
            fail(CsvTable.VALUATIONS, number, column + " does not match the recorded prices and holding size");
        }
    }

    private void loadCashFlows() {
        Set<String> unique = new HashSet<>();
        for (Map<String, String> row : rows(CsvTable.CASH_FLOWS)) {
            long number = rowNumber(row);
            Bond bond = findBond(required(row, "bond_id", CsvTable.CASH_FLOWS, number), CsvTable.CASH_FLOWS, number);
            BondTerms terms = findTerms(longValue(row, "bond_terms_id", CsvTable.CASH_FLOWS, number));
            int period = integer(row, "period_number", CsvTable.CASH_FLOWS, number);
            if (terms.getBond() != bond || period < 1 || !unique.add(terms.getId() + "|" + period)) {
                fail(CsvTable.CASH_FLOWS, number, "cash flow must have a unique terms version and positive period");
            }
            CashFlow flow = CashFlow.restore(terms, period,
                    optionalDate(row.get("accrual_start_date"), CsvTable.CASH_FLOWS, number),
                    optionalDate(row.get("accrual_end_date"), CsvTable.CASH_FLOWS, number),
                    optionalDate(row.get("unadjusted_payment_date"), CsvTable.CASH_FLOWS, number),
                    date(row, "payment_date", CsvTable.CASH_FLOWS, number),
                    optionalDecimal(row.get("year_fraction"), CsvTable.CASH_FLOWS, number),
                    decimal(row, "coupon_amount", CsvTable.CASH_FLOWS, number),
                    decimal(row, "principal_amount", CsvTable.CASH_FLOWS, number),
                    decimal(row, "total_amount", CsvTable.CASH_FLOWS, number),
                    row.get("reference_periods_json"),
                    currency(required(row, "currency", CsvTable.CASH_FLOWS, number), CsvTable.CASH_FLOWS, number));
            long id = longValue(row, "cash_flow_id", CsvTable.CASH_FLOWS, number);
            flow.assignId(id);
            nextCashFlowId = Math.max(nextCashFlowId, id + 1);
            cashFlows.add(flow);
        }
    }

    private void validateRelationships() {
        for (MarketObservation observation : marketObservations) {
            if (!observation.getBond().getCurrency().equals(observation.getCurrency())) {
                throw new IllegalStateException("Market observation " + observation.getMarketDataId()
                        + " currency does not match its bond");
            }
        }
        for (PortfolioBond holding : portfolioBonds) {
            if (!holding.getBond().getCurrency().equals(holding.getCurrency())) {
                throw new IllegalStateException("Portfolio holding " + holding.getHoldingId()
                        + " currency does not match its bond");
            }
        }
    }

    private void persistDirtyTables() {
        if (dirtyTables.isEmpty()) return;
        List<CsvTable> pending = new ArrayList<>();
        for (String table : dirtyTables) {
            switch (table) {
                case "bonds" -> pending.addAll(List.of(CsvTable.BONDS, CsvTable.TERMS, CsvTable.BOND_METADATA));
                case "market" -> pending.addAll(List.of(CsvTable.MARKET, CsvTable.MARKET_METADATA));
                case "elasticity" -> pending.addAll(List.of(CsvTable.ELASTICITY, CsvTable.ELASTICITY_METADATA));
                case "portfolios" -> pending.addAll(List.of(CsvTable.PORTFOLIOS, CsvTable.HOLDINGS));
                case "valuations" -> pending.addAll(List.of(CsvTable.VALUATIONS, CsvTable.VALUATION_METADATA));
                case "cashflows" -> pending.add(CsvTable.CASH_FLOWS);
                default -> throw new IllegalArgumentException("Unknown CSV table: " + table);
            }
        }
        List<CsvTable> ordered = pending.stream().distinct().toList();
        Map<Path, Path> temporaryFiles = new LinkedHashMap<>();
        List<Path> replaced = new ArrayList<>();
        try {
            for (CsvTable table : ordered) {
                Path target = dataDirectory.resolve(table.fileName);
                Path temp = Files.createTempFile(dataDirectory, table.fileName + ".", ".tmp");
                Files.writeString(temp, serialize(table), StandardCharsets.UTF_8,
                        StandardOpenOption.TRUNCATE_EXISTING);
                try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                    channel.force(true);
                }
                temporaryFiles.put(target, temp);
            }
            for (Map.Entry<Path, Path> entry : temporaryFiles.entrySet()) {
                Path target = entry.getKey();
                Path backup = target.resolveSibling(target.getFileName() + ".bak");
                if (Files.exists(target)) Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(entry.getValue(), target, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException exception) {
                    throw new IOException("Atomic replacement is not supported for " + target, exception);
                }
                replaced.add(target);
            }
            dirtyTables.clear();
        } catch (IOException exception) {
            rollbackFiles(replaced);
            throw new IllegalStateException("Unable to persist CSV changes; previous files were restored", exception);
        } finally {
            for (Path temp : temporaryFiles.values()) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    temp.toFile().deleteOnExit();
                }
            }
        }
    }

    private void rollbackFiles(List<Path> replaced) {
        for (Path target : replaced) {
            Path backup = target.resolveSibling(target.getFileName() + ".bak");
            try {
                if (Files.exists(backup)) {
                    Path temp = Files.createTempFile(dataDirectory, target.getFileName() + ".rollback.", ".tmp");
                    Files.copy(backup, temp, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.deleteIfExists(target);
                }
            } catch (IOException rollbackException) {
                throw new IllegalStateException("Unable to restore CSV backup " + backup, rollbackException);
            }
        }
    }

    private String serialize(CsvTable table) throws IOException {
        List<Object[]> rows = switch (table) {
            case BONDS -> serializeBonds();
            case BOND_METADATA -> serializeBondMetadata();
            case TERMS -> serializeTerms();
            case MARKET -> serializeMarket();
            case MARKET_METADATA -> serializeMarketMetadata();
            case ELASTICITY -> serializeElasticity();
            case ELASTICITY_METADATA -> serializeElasticityMetadata();
            case PORTFOLIOS -> serializePortfolios();
            case HOLDINGS -> serializeHoldings();
            case VALUATIONS -> serializeValuations();
            case VALUATION_METADATA -> serializeValuationMetadata();
            case CASH_FLOWS -> serializeCashFlows();
        };
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder()
                .setHeader(table.headers.toArray(String[]::new)).setRecordSeparator("\n").get())) {
            for (Object[] row : rows) printer.printRecord(row);
        }
        return writer.toString();
    }

    private List<Object[]> serializeBonds() {
        return bonds.stream().map(bond -> {
            BondTerms terms = bond.getCurrentTerms();
            Map<String, String> original = originalBondRows.get(bond.getBondId());
            boolean unchangedTerms = original != null
                    && java.util.Objects.equals(originalBondTermIds.get(bond.getBondId()), terms.getId());
            return new Object[]{bond.getBondId(), bond.getIssuer(), bond.getCurrency(), terms.getFaceValue(),
                    terms.getCouponRateDecimal().movePointRight(2), terms.getCouponFrequency(),
                    terms.getIssueDate(), terms.getMaturityDate(),
                    unchangedTerms ? original.get("day_count_convention") : terms.getDayCountConvention(),
                    terms.getBusinessDayConvention(), terms.getCouponFrequency(),
                    terms.getPrincipalRepaymentType() == null ? "BULLET" : terms.getPrincipalRepaymentType(),
                    unchangedTerms ? original.get("redemption_value_per_100")
                            : terms.getRedemptionAmount().multiply(BigDecimal.valueOf(100))
                            .divide(terms.getFaceValue(), 12, RoundingMode.HALF_UP),
                    terms.isZeroCoupon(), bond.getDescription()};
        }).toList();
    }

    private List<Object[]> serializeTerms() {
        return bondTerms.stream().map(terms -> new Object[]{terms.getId(), terms.getBond().getBondId(),
                terms.getVersionNumber(), terms.getFaceValue(), terms.getCouponRateDecimal().movePointRight(2),
                terms.getIssueDate(), terms.getMaturityDate(), terms.getCouponFrequency(),
                terms.getDayCountConvention(), terms.getBusinessDayConvention(),
                terms.getPrincipalRepaymentType() == null ? "BULLET" : terms.getPrincipalRepaymentType(),
                terms.getRedemptionAmount().multiply(BigDecimal.valueOf(100))
                        .divide(terms.getFaceValue(), 12, RoundingMode.HALF_UP),
                terms.isZeroCoupon(), terms.getRecordedAt()}).toList();
    }

    private List<Object[]> serializeBondMetadata() {
        return bonds.stream()
                .map(bond -> new Object[]{bond.getBondId(), bond.getInstrumentIdentifier()})
                .toList();
    }

    private List<Object[]> serializeMarket() {
        return marketObservations.stream().map(observation -> new Object[]{
                observation.getMarketDataId(), observation.getBond().getBondId(),
                observation.getObservationDate(), observation.getSettlementDate() == null
                ? observation.getObservationDate() : observation.getSettlementDate(),
                observation.getMarketYieldDecimal().movePointRight(2), defaultIfNull(observation.getYieldCompounding(), "PERIODIC_NOMINAL"),
                observation.getYieldFrequencyPerYear() == null ? observation.getBond().getCouponFrequency()
                        : observation.getYieldFrequencyPerYear(),
                observation.getObservedCleanPricePer100(),
                observation.getAccruedInterestPer100() == null ? BigDecimal.ZERO : observation.getAccruedInterestPer100(),
                observation.getDirtyPricePer100() == null ? observation.getObservedCleanPricePer100()
                        .add(observation.getAccruedInterestPer100() == null ? BigDecimal.ZERO : observation.getAccruedInterestPer100())
                        : observation.getDirtyPricePer100(),
                defaultIfNull(observation.getPriceBasis(), "PER_100_FACE"),
                defaultIfNull(observation.getDataStatus(), "APPLICATION_DATA")}).toList();
    }

    private List<Object[]> serializeMarketMetadata() {
        return marketObservations.stream().map(observation -> new Object[]{observation.getMarketDataId(),
                observation.getId(), observation.getObservationTime(), observation.getSource(),
                observation.getImportedAt()}).toList();
    }

    private List<Object[]> serializeElasticity() {
        return elasticityObservations.stream().map(observation -> new Object[]{
                observation.getSeriesId(), observation.getObservationId(), observation.getObservationDate(),
                observation.getInstrumentOrSegment(), observation.getPricePer100(), observation.getQuantity(),
                observation.getCurrency(), defaultIfNull(observation.getQuantityUnit(), "UNITS"),
                defaultIfNull(observation.getDataStatus(), "APPLICATION_DATA")}).toList();
    }

    private List<Object[]> serializeElasticityMetadata() {
        return elasticityObservations.stream().filter(observation -> observation.getBond() != null
                || observation.getSource() != null || observation.getMarketContext() != null)
                .map(observation -> new Object[]{observation.getObservationId(), observation.getId(),
                        observation.getBond() == null ? "" : observation.getBond().getBondId(),
                        observation.getSource(), observation.getMarketContext()}).toList();
    }

    private List<Object[]> serializePortfolios() {
        return portfolios.stream().map(portfolio -> new Object[]{portfolio.getExternalId(),
                portfolio.getName(), portfolio.getOwnerReference(), portfolio.getBaseCurrency(),
                portfolio.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate(),
                portfolio.getDescription(), defaultIfNull(portfolio.getDataStatus(), "APPLICATION_DATA")}).toList();
    }

    private List<Object[]> serializeHoldings() {
        return portfolioBonds.stream().map(holding -> new Object[]{holding.getHoldingId(),
                holding.getPortfolio().getExternalId(), holding.getBond().getBondId(),
                holding.getQuantityUnits(), holding.getFaceValuePerUnit(), holding.getAcquisitionDate(),
                holding.getCostPricePer100(), holding.getCurrency(),
                defaultIfNull(holding.getDataStatus(), "APPLICATION_DATA")}).toList();
    }

    private List<Object[]> serializeValuations() {
        return valuations.stream().map(valuation -> {
            BigDecimal quantity = valuation.getQuantityUnits() == null
                    ? BigDecimal.ONE : valuation.getQuantityUnits();
            BigDecimal faceValue = valuation.getFaceValuePerUnit() == null
                    ? valuation.getBondTerms().getFaceValue() : valuation.getFaceValuePerUnit();
            BigDecimal face = quantity.multiply(faceValue);
            return new Object[]{valuation.getExternalId(),
                    defaultIfNull(valuation.getPortfolioExternalId(), ""),
                    defaultIfNull(valuation.getHoldingExternalId(), ""),
                    valuation.getBond().getBondId(),
                    valuation.getMarketObservation() == null ? "" : valuation.getMarketObservation().getMarketDataId(),
                    valuation.getValuationDate(), quantity, faceValue, valuation.getCleanPricePer100(),
                    valuation.getAccruedInterestPer100(), valuation.getDirtyPricePer100(),
                    money(face.multiply(valuation.getCleanPricePer100()).movePointLeft(2)),
                    money(face.multiply(valuation.getAccruedInterestPer100()).movePointLeft(2)),
                    money(face.multiply(valuation.getDirtyPricePer100()).movePointLeft(2)),
                    valuation.getCurrency(), defaultIfNull(valuation.getDataStatus(), "APPLICATION_CALCULATED")};
        }).toList();
    }

    private List<Object[]> serializeValuationMetadata() {
        return valuations.stream().map(valuation -> new Object[]{valuation.getExternalId(),
                valuation.getId(), valuation.getBondTerms().getId(), valuation.getCreatedAt(),
                valuation.getCalculationInputsJson(), defaultIfNull(valuation.getDataStatus(), "APPLICATION_CALCULATED"),
                valuation.getSettlementDate(), valuation.getMarketYieldDecimal()}).toList();
    }

    private List<Object[]> serializeCashFlows() {
        return cashFlows.stream().map(flow -> new Object[]{flow.getId(), flow.getBond().getBondId(),
                flow.getBondTerms().getId(), flow.getPeriodNumber(), flow.getAccrualStartDate(),
                flow.getAccrualEndDate(), flow.getUnadjustedPaymentDate(), flow.getPaymentDate(),
                flow.getYearFraction(), flow.getCouponAmount(), flow.getPrincipalAmount(),
                flow.getTotalAmount(), flow.getReferencePeriodsJson(), flow.getCurrency()}).toList();
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private List<Map<String, String>> rows(CsvTable table) {
        Path file = dataDirectory.resolve(table.fileName);
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
                     .setTrim(true).get().parse(reader)) {
            if (!parser.getHeaderNames().equals(table.headers)) {
                throw new IllegalStateException("File " + table.fileName + " must have exact headers: "
                        + String.join(",", table.headers));
            }
            List<Map<String, String>> result = new ArrayList<>();
            for (CSVRecord record : parser) {
                long rowNumber = record.getRecordNumber() + 1;
                if (!record.isConsistent()) fail(table, rowNumber, "row has a different number of values than the header");
                Map<String, String> row = new HashMap<>();
                for (String header : table.headers) row.put(header, record.get(header).trim());
                row.put("__row", Long.toString(rowNumber));
                result.add(row);
            }
            return result;
        } catch (IOException | IllegalArgumentException exception) {
            if (exception instanceof IllegalStateException stateException) throw stateException;
            throw new IllegalStateException("Unable to read " + table.fileName + ": " + exception.getMessage(), exception);
        }
    }

    private long rowNumber(Map<String, String> row) {
        return Long.parseLong(row.getOrDefault("__row", "2"));
    }

    private String required(Map<String, String> row, String column, CsvTable table, long number) {
        String value = row.get(column);
        if (blank(value)) fail(table, number, column + " is required");
        return value.trim();
    }

    private BigDecimal decimal(Map<String, String> row, String column, CsvTable table, long number) {
        String value = required(row, column, table, number);
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            fail(table, number, column + " must be a valid decimal number");
            throw exception;
        }
    }

    private BigDecimal optionalDecimal(String value, CsvTable table, long number) {
        if (blank(value)) return null;
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            fail(table, number, "numeric value must be a valid decimal number");
            throw exception;
        }
    }

    private int integer(Map<String, String> row, String column, CsvTable table, long number) {
        try {
            return Integer.parseInt(required(row, column, table, number));
        } catch (NumberFormatException exception) {
            fail(table, number, column + " must be an integer");
            throw exception;
        }
    }

    private long longValue(Map<String, String> row, String column, CsvTable table, long number) {
        try {
            return Long.parseLong(required(row, column, table, number));
        } catch (NumberFormatException exception) {
            fail(table, number, column + " must be an integer");
            throw exception;
        }
    }

    private LocalDate date(Map<String, String> row, String column, CsvTable table, long number) {
        try {
            return LocalDate.parse(required(row, column, table, number));
        } catch (DateTimeParseException exception) {
            fail(table, number, column + " must use ISO date format YYYY-MM-DD");
            throw exception;
        }
    }

    private LocalDate optionalDate(String value, CsvTable table, long number) {
        if (blank(value)) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            fail(table, number, "date must use ISO date format YYYY-MM-DD");
            throw exception;
        }
    }

    private LocalTime nullableTime(String value) {
        if (blank(value)) return null;
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new IllegalStateException("Invalid observation_time in market_observation_metadata.csv", exception);
        }
    }

    private Instant instant(String value, CsvTable table, long number) {
        try {
            return Instant.parse(required(Map.of("value", value == null ? "" : value),
                    "value", table, number));
        } catch (DateTimeParseException exception) {
            fail(table, number, "timestamp must use ISO-8601 format");
            throw exception;
        }
    }

    private boolean bool(Map<String, String> row, String column, CsvTable table, long number) {
        String value = required(row, column, table, number);
        if (value.equalsIgnoreCase("true")) return true;
        if (value.equalsIgnoreCase("false")) return false;
        fail(table, number, column + " must be true or false");
        return false;
    }

    private String currency(String value, CsvTable table, long number) {
        if (value == null || !value.matches("[A-Z]{3}")) {
            fail(table, number, "currency must be a three-letter uppercase code");
        }
        return value;
    }

    private Bond findBond(String id, CsvTable table, long number) {
        return bonds.stream().filter(bond -> bond.getBondId().equals(id)).findFirst()
                .orElseThrow(() -> rowException(table, number, "unknown bond_id " + id));
    }

    private Portfolio findPortfolio(String id, long number) {
        return portfolios.stream().filter(portfolio -> portfolio.getExternalId().equals(id)).findFirst()
                .orElseThrow(() -> rowException(CsvTable.HOLDINGS, number, "unknown portfolio_id " + id));
    }

    private PortfolioBond findHolding(String id, long number) {
        return portfolioBonds.stream().filter(holding -> holding.getHoldingId().equals(id)).findFirst()
                .orElseThrow(() -> rowException(CsvTable.VALUATIONS, number, "unknown holding_id " + id));
    }

    private MarketObservation findMarket(String id, long number) {
        return marketObservations.stream().filter(observation -> observation.getMarketDataId().equals(id))
                .findFirst().orElseThrow(() -> rowException(CsvTable.VALUATIONS, number,
                        "unknown market_data_id " + id));
    }

    private BondTerms findTerms(long id) {
        return bondTerms.stream().filter(terms -> terms.getId() == id).findFirst()
                .orElseThrow(() -> new IllegalStateException("Unknown bond_terms_id " + id));
    }

    private boolean blank(String value) { return value == null || value.isBlank(); }
    private String defaultIfNull(String value, String fallback) { return value == null ? fallback : value; }

    private void fail(CsvTable table, long number, String message) {
        throw rowException(table, number, message);
    }

    private IllegalStateException rowException(CsvTable table, long number, String message) {
        return new IllegalStateException("File " + table.fileName + ", row " + number + ": " + message);
    }

    private Path resolveDataDirectory(String configured) {
        if (!configured.isBlank()) return Path.of(configured).toAbsolutePath().normalize();
        String projectRoot = System.getProperty("bondiq.projectRoot");
        if (projectRoot != null && !projectRoot.isBlank()) {
            return Path.of(projectRoot, "data").toAbsolutePath().normalize();
        }
        List<Path> starts = new ArrayList<>();
        starts.add(Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize());
        try {
            Path codeLocation = Path.of(CsvStorageService.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            starts.add(Files.isDirectory(codeLocation) ? codeLocation : codeLocation.getParent());
        } catch (java.net.URISyntaxException exception) {
            throw new IllegalStateException("Unable to resolve the application code location", exception);
        }
        for (Path start : starts) {
            for (Path candidate = start; candidate != null; candidate = candidate.getParent()) {
                if (Files.exists(candidate.resolve("data").resolve("sample_bonds.csv"))) {
                    return candidate.resolve("data");
                }
            }
        }
        Path current = starts.get(0);
        return current.resolve("data");
    }

    private void acquireWriterLock() throws IOException {
        Path lockFile = dataDirectory.resolve(".bondiq.lock");
        lockChannel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            fileLock = lockChannel.tryLock();
        } catch (OverlappingFileLockException exception) {
            fileLock = null;
        }
        if (fileLock == null) {
            throw new IllegalStateException("Another BondIQ process is already using CSV directory " + dataDirectory);
        }
    }

    private void releaseWriterLock() {
        try {
            if (fileLock != null && fileLock.isValid()) fileLock.release();
        } catch (IOException ignored) {
            // The operating system releases the lock when the process exits.
        }
        try {
            if (lockChannel != null && lockChannel.isOpen()) lockChannel.close();
        } catch (IOException ignored) {
            // The operating system releases the channel when the process exits.
        }
    }

    private void ensureHeaderOnlyFile(CsvTable table) throws IOException {
        Path file = dataDirectory.resolve(table.fileName);
        if (Files.exists(file)) return;
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer,
                CSVFormat.DEFAULT.builder().setHeader(table.headers.toArray(String[]::new)).get())) {
        }
        try {
            Files.writeString(file, writer.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        } catch (java.nio.file.FileAlreadyExistsException ignored) {
            // A concurrent creator won the race before the process lock was acquired.
        }
    }

    private enum CsvTable {
        BONDS("sample_bonds.csv", BOND_HEADERS),
        BOND_METADATA("bond_metadata.csv", BOND_METADATA_HEADERS),
        MARKET("sample_market_data.csv", MARKET_HEADERS),
        ELASTICITY("sample_elasticity_data.csv", ELASTICITY_HEADERS),
        PORTFOLIOS("sample_portfolios.csv", PORTFOLIO_HEADERS),
        HOLDINGS("sample_portfolio_bonds.csv", HOLDING_HEADERS),
        VALUATIONS("sample_valuation_history.csv", VALUATION_HEADERS),
        TERMS("bond_terms_history.csv", TERMS_HEADERS),
        MARKET_METADATA("market_observation_metadata.csv", MARKET_METADATA_HEADERS),
        ELASTICITY_METADATA("elasticity_metadata.csv", ELASTICITY_METADATA_HEADERS),
        VALUATION_METADATA("valuation_metadata.csv", VALUATION_METADATA_HEADERS),
        CASH_FLOWS("cashflows.csv", CASH_FLOW_HEADERS);

        private final String fileName;
        private final List<String> headers;

        CsvTable(String fileName, List<String> headers) {
            this.fileName = fileName;
            this.headers = headers;
        }
    }
}
