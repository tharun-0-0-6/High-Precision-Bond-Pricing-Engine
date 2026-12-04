package com.bondiq.service;

import com.bondiq.dto.ImportResult;
import com.bondiq.dto.MarketObservationResponse;
import com.bondiq.entity.Bond;
import com.bondiq.entity.ElasticityObservation;
import com.bondiq.entity.MarketObservation;
import com.bondiq.repository.BondRepository;
import com.bondiq.repository.ElasticityObservationRepository;
import com.bondiq.repository.MarketObservationRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class CsvImportService {

    private static final List<String> LEGACY_BOND_HEADERS = List.of(
            "bond_id", "instrument_identifier", "issuer", "currency", "face_value",
            "coupon_rate_decimal", "issue_date", "maturity_date", "coupon_frequency",
            "day_count_convention", "business_day_convention", "redemption_amount");
    private static final List<String> SAMPLE_BOND_HEADERS = List.of(
            "bond_id", "issuer_name", "currency", "face_value", "coupon_rate_pct",
            "coupon_frequency_per_year", "issue_date", "maturity_date", "day_count_convention",
            "business_day_convention", "payment_frequency", "principal_repayment_type",
            "redemption_value_per_100", "is_zero_coupon", "description");
    private static final List<String> LEGACY_MARKET_HEADERS = List.of(
            "bond_id", "instrument_identifier", "observation_date", "observation_time",
            "market_yield_decimal", "observed_clean_price_per_100", "currency", "source");
    private static final List<String> SAMPLE_MARKET_HEADERS = List.of(
            "market_data_id", "bond_id", "valuation_date", "settlement_date", "market_yield_pct",
            "yield_compounding", "yield_frequency_per_year", "clean_price_per_100",
            "accrued_interest_per_100", "dirty_price_per_100", "price_basis", "data_status");
    private static final List<String> LEGACY_ELASTICITY_HEADERS = List.of(
            "bond_id", "observation_date", "price_per_100", "quantity", "currency", "source",
            "market_context");
    private static final List<String> SAMPLE_ELASTICITY_HEADERS = List.of(
            "series_id", "observation_id", "observation_date", "instrument_or_segment", "price",
            "quantity_demanded", "currency", "quantity_unit", "data_status");

    private static final String SAMPLE_MARKET_SOURCE = "SYNTHETIC_SAMPLE_DATA";
    private static final BigDecimal PRICE_TOLERANCE = new BigDecimal("0.00000001");
    private static final Set<String> DAY_COUNT_CONVENTIONS = Set.of(
            "ACT_365_FIXED", "ACT_360", "ACT_ACT_ISDA", "ACT_ACT_ICMA",
            "THIRTY_360_US", "THIRTY_E_360", "THIRTY_E_360_ISDA");
    private static final Set<String> BUSINESS_DAY_CONVENTIONS = Set.of(
            "UNADJUSTED", "FOLLOWING", "MODIFIED_FOLLOWING", "PRECEDING", "MODIFIED_PRECEDING");
    private static final Set<Integer> SUPPORTED_FREQUENCIES = Set.of(1, 2, 4, 12);
    private static final Set<String> PRINCIPAL_REPAYMENT_TYPES = Set.of("BULLET");

    private final BondRepository bondRepository;
    private final MarketObservationRepository marketObservationRepository;
    private final ElasticityObservationRepository elasticityObservationRepository;

    public CsvImportService(BondRepository bondRepository,
                            MarketObservationRepository marketObservationRepository,
                            ElasticityObservationRepository elasticityObservationRepository) {
        this.bondRepository = bondRepository;
        this.marketObservationRepository = marketObservationRepository;
        this.elasticityObservationRepository = elasticityObservationRepository;
    }
    public ImportResult importBonds(MultipartFile file) {
        ParsedCsv csv = parse(file, List.of(LEGACY_BOND_HEADERS, SAMPLE_BOND_HEADERS));
        boolean sampleFormat = csv.headers().contains("coupon_rate_pct");
        List<Bond> bonds = new ArrayList<>();
        Set<String> bondIds = new HashSet<>();
        Set<String> instrumentIdentifiers = new HashSet<>();

        for (CSVRecord record : csv.records()) {
            String bondId = required(record, "bond_id");
            String instrumentIdentifier = sampleFormat ? bondId : required(record, "instrument_identifier");
            String issuer = required(record, sampleFormat ? "issuer_name" : "issuer");
            String currency = currency(record, "currency");
            BigDecimal faceValue = decimal(record, "face_value");
            BigDecimal couponRate = sampleFormat
                    ? decimal(record, "coupon_rate_pct").movePointLeft(2)
                    : decimal(record, "coupon_rate_decimal");
            LocalDate issueDate = date(record, "issue_date");
            LocalDate maturityDate = date(record, "maturity_date");
            int frequency = integer(record, sampleFormat ? "coupon_frequency_per_year" : "coupon_frequency");
            String dayCount = required(record, "day_count_convention");
            if (dayCount.equals("30_360_US")) {
                dayCount = "THIRTY_360_US";
            }
            String businessDay = required(record, "business_day_convention");
            BigDecimal redemptionAmount;
            String repaymentType;
            boolean zeroCoupon;

            if (sampleFormat) {
                BigDecimal redemptionValuePer100 = decimal(record, "redemption_value_per_100");
                redemptionAmount = faceValue.multiply(redemptionValuePer100).movePointLeft(2);
                repaymentType = required(record, "principal_repayment_type");
                zeroCoupon = booleanValue(record, "is_zero_coupon");
                int paymentFrequency = integer(record, "payment_frequency");
                if (paymentFrequency != frequency) {
                    invalid(record, "payment_frequency must match coupon_frequency_per_year");
                }
            } else {
                redemptionAmount = decimal(record, "redemption_amount");
                repaymentType = null;
                zeroCoupon = couponRate.signum() == 0;
            }

            if (!bondIds.add(bondId) || bondRepository.existsById(bondId)) {
                invalid(record, "duplicate bond_id: " + bondId);
            }
            if (!instrumentIdentifiers.add(instrumentIdentifier)
                    || bondRepository.existsByInstrumentIdentifier(instrumentIdentifier)) {
                invalid(record, "duplicate instrument_identifier: " + instrumentIdentifier);
            }
            if (faceValue.signum() <= 0 || couponRate.signum() < 0 || redemptionAmount.signum() <= 0) {
                invalid(record, "face_value and redemption must be positive; coupon rate cannot be negative");
            }
            if (!issueDate.isBefore(maturityDate)) {
                invalid(record, "issue_date must be earlier than maturity_date");
            }
            if (!SUPPORTED_FREQUENCIES.contains(frequency)) {
                invalid(record, "coupon frequency must be one of 1, 2, 4, or 12");
            }
            if (!DAY_COUNT_CONVENTIONS.contains(dayCount)) {
                invalid(record, "unsupported day_count_convention: " + dayCount);
            }
            if (!BUSINESS_DAY_CONVENTIONS.contains(businessDay)) {
                invalid(record, "unsupported business_day_convention: " + businessDay);
            }
            if (sampleFormat && !PRINCIPAL_REPAYMENT_TYPES.contains(repaymentType)) {
                invalid(record, "unsupported principal_repayment_type: " + repaymentType);
            }
            if (zeroCoupon != (couponRate.signum() == 0)) {
                invalid(record, "is_zero_coupon must agree with whether coupon_rate_pct is zero");
            }

            bonds.add(new Bond(bondId, instrumentIdentifier, issuer, currency, faceValue,
                    couponRate, issueDate, maturityDate, frequency, dayCount, businessDay,
                    redemptionAmount, repaymentType, zeroCoupon));
        }

        bondRepository.saveAll(bonds);
        return new ImportResult(bonds.size());
    }
    public List<MarketObservationResponse> listMarketObservations() {
        return marketObservationRepository.findAllByOrderByObservationDateDescObservationTimeDesc()
                .stream()
                .map(observation -> new MarketObservationResponse(observation.getId(),
                        observation.getBond().getBondId(), observation.getBond().getInstrumentIdentifier(),
                        observation.getObservationDate(), observation.getObservationTime(),
                        observation.getMarketYieldDecimal(), observation.getObservedCleanPricePer100(),
                        observation.getCurrency(), observation.getSource(), observation.getImportedAt(),
                        observation.getMarketDataId(), observation.getSettlementDate(),
                        observation.getDirtyPricePer100(), observation.getAccruedInterestPer100(),
                        observation.getYieldCompounding(), observation.getYieldFrequencyPerYear(),
                        observation.getPriceBasis(), observation.getDataStatus()))
                .toList();
    }
    public ImportResult importMarketObservations(MultipartFile file) {
        ParsedCsv csv = parse(file, List.of(LEGACY_MARKET_HEADERS, SAMPLE_MARKET_HEADERS));
        boolean sampleFormat = csv.headers().contains("market_data_id");
        List<MarketObservation> observations = new ArrayList<>();
        Set<String> observationKeys = new HashSet<>();
        List<ImportResult.ImportedRow> importedRows = new ArrayList<>();
        List<ImportResult.RejectedRow> rejectedRows = new ArrayList<>();
        Instant importedAt = Instant.now();

        for (CSVRecord record : csv.records()) {
            try {
                String bondId = required(record, "bond_id");
                Bond bond = bondRepository.findById(bondId)
                        .orElseThrow(() -> rowError(record, "unknown bond_id: " + bondId));
                LocalDate observationDate = date(record, sampleFormat ? "valuation_date" : "observation_date");
                LocalTime observationTime = sampleFormat ? null : time(record, "observation_time");
                BigDecimal marketYield = sampleFormat
                        ? decimal(record, "market_yield_pct").movePointLeft(2)
                        : decimal(record, "market_yield_decimal");
                BigDecimal cleanPrice = decimal(record,
                        sampleFormat ? "clean_price_per_100" : "observed_clean_price_per_100");
                String currency;
                String source;
                String marketDataId = null;
                LocalDate settlementDate = null;
                BigDecimal dirtyPrice = null;
                BigDecimal accruedInterest = null;
                String yieldCompounding = null;
                Integer yieldFrequency = null;
                String priceBasis = null;
                String dataStatus = null;

                if (sampleFormat) {
                    marketDataId = required(record, "market_data_id");
                    settlementDate = date(record, "settlement_date");
                    dirtyPrice = decimal(record, "dirty_price_per_100");
                    accruedInterest = decimal(record, "accrued_interest_per_100");
                    yieldCompounding = required(record, "yield_compounding");
                    yieldFrequency = integer(record, "yield_frequency_per_year");
                    priceBasis = required(record, "price_basis");
                    dataStatus = required(record, "data_status");
                    currency = bond.getCurrency();
                    source = SAMPLE_MARKET_SOURCE;
                } else {
                    String instrumentIdentifier = required(record, "instrument_identifier");
                    if (!bond.getInstrumentIdentifier().equals(instrumentIdentifier)) {
                        invalid(record, "instrument_identifier does not match bond_id " + bondId);
                    }
                    currency = currency(record, "currency");
                    source = required(record, "source");
                    if (!bond.getCurrency().equals(currency)) {
                        invalid(record, "currency does not match bond " + bondId);
                    }
                }

                if (cleanPrice.signum() <= 0) invalid(record, "clean price per 100 must be positive");
                if (sampleFormat) {
                    if (settlementDate.isAfter(observationDate)) invalid(record, "settlement_date must not be after valuation_date");
                    if (dirtyPrice.signum() <= 0 || accruedInterest.signum() < 0) invalid(record, "dirty_price_per_100 must be positive and accrued_interest_per_100 cannot be negative");
                    if (dirtyPrice.subtract(cleanPrice.add(accruedInterest)).abs().compareTo(PRICE_TOLERANCE) > 0) invalid(record, "dirty_price_per_100 must equal clean_price_per_100 plus accrued_interest_per_100");
                    if (!SUPPORTED_FREQUENCIES.contains(yieldFrequency)) invalid(record, "yield_frequency_per_year must be one of 1, 2, 4, or 12");
                    if (!priceBasis.equals("PER_100_FACE")) invalid(record, "unsupported price_basis: " + priceBasis);
                }

                String key = sampleFormat ? marketDataId
                        : bondId + "|" + observationDate + "|" + observationTime + "|" + source;
                boolean duplicate = !observationKeys.add(key);
                if (sampleFormat) duplicate |= marketObservationRepository.existsByMarketDataId(marketDataId);
                else duplicate |= marketObservationRepository.existsByBond_BondIdAndObservationDateAndObservationTimeAndSource(
                        bondId, observationDate, observationTime, source);
                if (duplicate) invalid(record, sampleFormat
                        ? "duplicate market_data_id: " + marketDataId
                        : "duplicate market observation for bond, date, time, and source");

                observations.add(new MarketObservation(bond, observationDate, observationTime,
                        marketYield, cleanPrice, currency, source, importedAt, marketDataId,
                        settlementDate, dirtyPrice, accruedInterest, yieldCompounding,
                        yieldFrequency, priceBasis, dataStatus));
                importedRows.add(new ImportResult.ImportedRow(rowNumber(record),
                        sampleFormat ? marketDataId : bondId + "@" + observationDate));
            } catch (ResponseStatusException exception) {
                rejectedRows.add(new ImportResult.RejectedRow(rowNumber(record),
                        exception.getReason() == null ? "Invalid CSV row" : exception.getReason()));
            } catch (RuntimeException exception) {
                String detail = exception.getMessage();
                rejectedRows.add(new ImportResult.RejectedRow(rowNumber(record),
                        detail == null || detail.isBlank() ? "Invalid CSV row" : detail));
            }
        }

        if (!rejectedRows.isEmpty()) {
            ImportResult.RejectedRow first = rejectedRows.get(0);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "CSV row " + first.rowNumber() + ": " + first.reason());
        }
        marketObservationRepository.saveAll(observations);
        return new ImportResult(observations.size(), rejectedRows.size(),
                List.copyOf(importedRows), List.copyOf(rejectedRows));
    }
    public ImportResult importElasticityObservations(MultipartFile file) {
        ParsedCsv csv = parse(file, List.of(LEGACY_ELASTICITY_HEADERS, SAMPLE_ELASTICITY_HEADERS));
        boolean sampleFormat = csv.headers().contains("series_id");
        List<ElasticityObservation> observations = new ArrayList<>();
        Set<String> observationKeys = new HashSet<>();

        for (CSVRecord record : csv.records()) {
            if (sampleFormat) {
                String seriesId = required(record, "series_id");
                String observationId = required(record, "observation_id");
                String instrumentOrSegment = required(record, "instrument_or_segment");
                LocalDate observationDate = date(record, "observation_date");
                BigDecimal price = decimal(record, "price");
                BigDecimal quantity = decimal(record, "quantity_demanded");
                String currency = currency(record, "currency");
                String quantityUnit = required(record, "quantity_unit");
                String dataStatus = required(record, "data_status");
                if (price.signum() <= 0 || quantity.signum() < 0) {
                    invalid(record, "price must be positive and quantity_demanded cannot be negative");
                }
                String key = seriesId + "|" + observationId;
                if (!observationKeys.add(key)
                        || elasticityObservationRepository.existsBySeriesIdAndObservationId(seriesId, observationId)) {
                    invalid(record, "duplicate elasticity observation for series_id and observation_id");
                }
                observations.add(new ElasticityObservation(seriesId, observationId, instrumentOrSegment,
                        observationDate, price, quantity, currency, quantityUnit, dataStatus));
            } else {
                String bondId = required(record, "bond_id");
                Bond bond = bondRepository.findById(bondId)
                        .orElseThrow(() -> rowError(record, "unknown bond_id: " + bondId));
                LocalDate observationDate = date(record, "observation_date");
                BigDecimal price = decimal(record, "price_per_100");
                BigDecimal quantity = decimal(record, "quantity");
                String currency = currency(record, "currency");
                String source = required(record, "source");
                String marketContext = required(record, "market_context");
                if (price.signum() <= 0 || quantity.signum() < 0) {
                    invalid(record, "price_per_100 must be positive and quantity cannot be negative");
                }
                if (!bond.getCurrency().equals(currency)) {
                    invalid(record, "currency does not match bond " + bondId);
                }
                String key = bondId + "|" + observationDate + "|" + source;
                if (!observationKeys.add(key) || elasticityObservationRepository
                        .existsByBond_BondIdAndObservationDateAndSource(bondId, observationDate, source)) {
                    invalid(record, "duplicate elasticity observation for bond, date, and source");
                }
                observations.add(new ElasticityObservation(bond, observationDate, price, quantity,
                        currency, source, marketContext));
            }
        }

        elasticityObservationRepository.saveAll(observations);
        return new ImportResult(observations.size());
    }

    private ParsedCsv parse(MultipartFile file, List<List<String>> acceptedHeaderFormats) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV file must not be empty");
        }
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .get()
                .parse(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            List<String> headers = parser.getHeaderNames();
            boolean supportedHeaders = acceptedHeaderFormats.stream()
                    .anyMatch(expected -> sameHeaders(headers, expected));
            if (!supportedHeaders) {
                String supported = acceptedHeaderFormats.stream()
                        .map(headersForFormat -> String.join(",", headersForFormat))
                        .reduce((first, second) -> first + " OR " + second)
                        .orElse("");
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "CSV header must match a supported format: " + supported);
            }
            List<CSVRecord> records = parser.getRecords();
            if (records.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV must contain at least one data row");
            }
            for (CSVRecord record : records) {
                if (!record.isConsistent()) {
                    invalid(record, "row has a different number of values than the header");
                }
            }
            return new ParsedCsv(List.copyOf(headers), records);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read CSV file", exception);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid CSV header or syntax", exception);
        }
    }

    private boolean sameHeaders(List<String> actual, List<String> expected) {
        return actual.size() == expected.size()
                && new HashSet<>(actual).size() == actual.size()
                && new HashSet<>(actual).equals(new HashSet<>(expected));
    }

    private String required(CSVRecord record, String column) {
        String value = record.get(column).trim();
        if (value.isEmpty()) {
            invalid(record, column + " is required");
        }
        return value;
    }

    private String currency(CSVRecord record, String column) {
        String value = required(record, column).toUpperCase();
        if (!value.matches("[A-Z]{3}")) {
            invalid(record, column + " must be a three-letter currency code");
        }
        return value;
    }

    private BigDecimal decimal(CSVRecord record, String column) {
        try {
            return new BigDecimal(required(record, column));
        } catch (NumberFormatException exception) {
            throw rowError(record, column + " must be a valid decimal number");
        }
    }

    private int integer(CSVRecord record, String column) {
        try {
            return Integer.parseInt(required(record, column));
        } catch (NumberFormatException exception) {
            throw rowError(record, column + " must be an integer");
        }
    }

    private boolean booleanValue(CSVRecord record, String column) {
        String value = required(record, column);
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        throw rowError(record, column + " must be true or false");
    }

    private LocalDate date(CSVRecord record, String column) {
        try {
            return LocalDate.parse(required(record, column));
        } catch (DateTimeParseException exception) {
            throw rowError(record, column + " must use ISO date format YYYY-MM-DD");
        }
    }

    private LocalTime time(CSVRecord record, String column) {
        try {
            return LocalTime.parse(required(record, column));
        } catch (DateTimeParseException exception) {
            throw rowError(record, column + " must use ISO time format HH:mm:ss");
        }
    }

    private void invalid(CSVRecord record, String message) {
        throw rowError(record, message);
    }

    private int rowNumber(CSVRecord record) {
        return (int) record.getRecordNumber() + 1;
    }

    private ResponseStatusException rowError(CSVRecord record, String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "CSV row " + (record.getRecordNumber() + 1) + ": " + message);
    }

    private record ParsedCsv(List<String> headers, List<CSVRecord> records) {
    }
}
