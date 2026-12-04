package com.bondiq.repository;

import com.bondiq.entity.Portfolio;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PortfolioRepository {
    private final CsvStorageService storage;

    public PortfolioRepository(CsvStorageService storage) { this.storage = storage; }

    public List<Portfolio> findAll() { return storage.portfolios(); }

    public Optional<Portfolio> findById(Long id) {
        return storage.read(() -> storage.portfolios().stream()
                .filter(portfolio -> portfolio.getId().equals(id)).findFirst());
    }

    public Portfolio save(Portfolio portfolio) {
        return storage.transaction(() -> {
            storage.insertPortfolio(portfolio);
            storage.markDirty("portfolios");
            return portfolio;
        });
    }

    public Portfolio saveAndFlush(Portfolio portfolio) { return save(portfolio); }

    public void deleteAll() {
        storage.transaction(() -> {
            storage.deleteAll("portfolios");
            return null;
        });
    }

    public long count() { return findAll().size(); }
}
