package com.bondiq.repository;

import com.bondiq.entity.Valuation;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class ValuationRepository {
    private final CsvStorageService storage;

    public ValuationRepository(CsvStorageService storage) { this.storage = storage; }

    public Optional<Valuation> findById(Long id) {
        return storage.read(() -> storage.valuations().stream()
                .filter(value -> value.getId().equals(id)).findFirst());
    }

    public List<Valuation> findAll() { return storage.valuations(); }

    public List<Valuation> findAllByOrderByValuationDateDesc() {
        return findAll().stream().sorted(Comparator.comparing(Valuation::getValuationDate).reversed()
                .thenComparing(Valuation::getId, Comparator.reverseOrder())).toList();
    }

    public List<Valuation> findAllByBondTerms_Bond_BondIdOrderByValuationDateDesc(String bondId) {
        return findAll().stream().filter(value -> value.getBond().getBondId().equals(bondId))
                .sorted(Comparator.comparing(Valuation::getValuationDate).reversed()
                        .thenComparing(Valuation::getId, Comparator.reverseOrder())).toList();
    }

    public boolean existsByBondTerms_Bond_BondId(String bondId) {
        return findAll().stream().anyMatch(value -> value.getBond().getBondId().equals(bondId));
    }

    public Valuation save(Valuation valuation) {
        return storage.transaction(() -> {
            storage.insertValuation(valuation);
            storage.markDirty("valuations");
            return valuation;
        });
    }

    public Valuation saveAndFlush(Valuation valuation) { return save(valuation); }

    public void deleteAll() {
        storage.transaction(() -> {
            storage.deleteAll("valuations");
            return null;
        });
    }

    public long count() { return findAll().size(); }
}
