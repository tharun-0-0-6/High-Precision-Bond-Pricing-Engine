package com.bondiq.repository;

import com.bondiq.entity.MarketObservation;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class MarketObservationRepository {
    private final CsvStorageService storage;

    public MarketObservationRepository(CsvStorageService storage) { this.storage = storage; }

    public List<MarketObservation> findAll() { return storage.marketObservations(); }

    public List<MarketObservation> findAllByOrderByObservationDateDescObservationTimeDesc() {
        return findAll().stream().sorted(Comparator
                .comparing(MarketObservation::getObservationDate).reversed()
                .thenComparing(MarketObservation::getObservationTime,
                        Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }

    public Optional<MarketObservation> findById(Long id) {
        return storage.read(() -> storage.marketObservations().stream()
                .filter(value -> value.getId().equals(id)).findFirst());
    }

    public boolean existsByMarketDataId(String id) {
        return findAll().stream().anyMatch(value -> value.getMarketDataId().equals(id));
    }

    public boolean existsByBond_BondId(String bondId) {
        return findAll().stream().anyMatch(value -> value.getBond().getBondId().equals(bondId));
    }

    public boolean existsByBond_BondIdAndObservationDateAndObservationTimeAndSource(
            String bondId, LocalDate date, LocalTime time, String source) {
        return findAll().stream().anyMatch(value -> value.getBond().getBondId().equals(bondId)
                && value.getObservationDate().equals(date)
                && java.util.Objects.equals(value.getObservationTime(), time)
                && value.getSource().equals(source));
    }

    public MarketObservation save(MarketObservation observation) {
        return storage.transaction(() -> {
            storage.insertMarketObservation(observation);
            storage.markDirty("market");
            return observation;
        });
    }

    public MarketObservation saveAndFlush(MarketObservation observation) { return save(observation); }

    public List<MarketObservation> saveAll(Iterable<MarketObservation> values) {
        return storage.transaction(() -> {
            java.util.ArrayList<MarketObservation> saved = new java.util.ArrayList<>();
            for (MarketObservation observation : values) {
                storage.insertMarketObservation(observation);
                saved.add(observation);
            }
            if (!saved.isEmpty()) storage.markDirty("market");
            return List.copyOf(saved);
        });
    }

    public void deleteAll() {
        storage.transaction(() -> {
            storage.deleteAll("market");
            return null;
        });
    }

    public long count() { return findAll().size(); }
}
