package com.bondiq.repository;

import com.bondiq.entity.PortfolioBond;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;

@Repository
public class PortfolioBondRepository {
    private final CsvStorageService storage;

    public PortfolioBondRepository(CsvStorageService storage) { this.storage = storage; }

    public List<PortfolioBond> findAllByPortfolio_IdOrderByIdAsc(Long portfolioId) {
        return storage.read(() -> storage.portfolioBonds().stream()
                .filter(holding -> holding.getPortfolio().getId().equals(portfolioId))
                .sorted(Comparator.comparing(PortfolioBond::getId)).toList());
    }

    public boolean existsByBond_BondId(String bondId) {
        return storage.portfolioBonds().stream()
                .anyMatch(holding -> holding.getBond().getBondId().equals(bondId));
    }
}
