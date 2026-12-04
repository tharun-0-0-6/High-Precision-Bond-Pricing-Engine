package com.bondiq.repository;

import com.bondiq.entity.BondTerms;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.Optional;

@Repository
public class BondTermsRepository {
    private final CsvStorageService storage;

    public BondTermsRepository(CsvStorageService storage) { this.storage = storage; }

    public Optional<BondTerms> findById(Long id) {
        return storage.read(() -> storage.bondTerms().stream()
                .filter(terms -> terms.getId().equals(id)).findFirst());
    }

    public Optional<BondTerms> findByBond_BondIdAndVersionNumber(String bondId, int versionNumber) {
        return storage.read(() -> storage.bondTerms().stream()
                .filter(terms -> terms.getBond().getBondId().equals(bondId)
                        && terms.getVersionNumber() == versionNumber).findFirst());
    }

    public Optional<BondTerms> findFirstByBond_BondIdOrderByVersionNumberDesc(String bondId) {
        return storage.read(() -> storage.bondTerms().stream()
                .filter(terms -> terms.getBond().getBondId().equals(bondId))
                .max(Comparator.comparingInt(BondTerms::getVersionNumber)));
    }
}
