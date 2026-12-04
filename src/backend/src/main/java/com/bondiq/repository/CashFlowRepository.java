package com.bondiq.repository;

import com.bondiq.entity.CashFlow;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public class CashFlowRepository {
    private final CsvStorageService storage;

    public CashFlowRepository(CsvStorageService storage) { this.storage = storage; }

    public List<CashFlow> findAllByBondTerms_IdOrderByPeriodNumberAsc(Long termsId) {
        return storage.read(() -> storage.cashFlows().stream()
                .filter(flow -> flow.getBondTerms().getId().equals(termsId))
                .sorted(Comparator.comparingInt(CashFlow::getPeriodNumber)).toList());
    }

    public List<CashFlow> findAllByBondTerms_Bond_BondIdOrderByBondTerms_VersionNumberAscPeriodNumberAsc(
            String bondId) {
        return storage.read(() -> storage.cashFlows().stream()
                .filter(flow -> flow.getBond().getBondId().equals(bondId))
                .sorted(Comparator.comparingInt((CashFlow flow) -> flow.getBondTerms().getVersionNumber())
                        .thenComparingInt(CashFlow::getPeriodNumber)).toList());
    }

    public boolean existsByBondTerms_Bond_BondId(String bondId) {
        return storage.cashFlows().stream().anyMatch(flow -> flow.getBond().getBondId().equals(bondId));
    }

    public Optional<CashFlow> findById(Long id) {
        return storage.read(() -> storage.cashFlows().stream()
                .filter(flow -> flow.getId().equals(id)).findFirst());
    }

    public CashFlow save(CashFlow flow) {
        return storage.transaction(() -> {
            storage.insertCashFlow(flow);
            storage.markDirty("cashflows");
            return flow;
        });
    }

    public List<CashFlow> saveAll(Iterable<CashFlow> values) {
        return storage.transaction(() -> {
            java.util.ArrayList<CashFlow> saved = new java.util.ArrayList<>();
            for (CashFlow flow : values) {
                storage.insertCashFlow(flow);
                saved.add(flow);
            }
            if (!saved.isEmpty()) storage.markDirty("cashflows");
            return List.copyOf(saved);
        });
    }

    public void deleteAll() {
        storage.transaction(() -> {
            storage.deleteAll("cashflows");
            return null;
        });
    }

    public long count() { return storage.cashFlows().size(); }
}
