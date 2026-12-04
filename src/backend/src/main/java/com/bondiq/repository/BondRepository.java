package com.bondiq.repository;

import com.bondiq.entity.Bond;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class BondRepository {
    private final CsvStorageService storage;

    public BondRepository(CsvStorageService storage) { this.storage = storage; }

    public Optional<Bond> findById(String bondId) {
        return storage.read(() -> storage.bonds().stream()
                .filter(bond -> bond.getBondId().equals(bondId)).findFirst());
    }

    public List<Bond> findAll() { return storage.bonds(); }

    public Optional<Bond> findByInstrumentIdentifier(String identifier) {
        return storage.read(() -> storage.bonds().stream()
                .filter(bond -> bond.getInstrumentIdentifier().equals(identifier)).findFirst());
    }

    public boolean existsByInstrumentIdentifier(String identifier) {
        return findByInstrumentIdentifier(identifier).isPresent();
    }

    public boolean existsById(String id) { return findById(id).isPresent(); }

    public Bond save(Bond bond) {
        return storage.transaction(() -> {
            storage.insertBond(bond);
            storage.markDirty("bonds");
            return bond;
        });
    }

    public Bond saveAndFlush(Bond bond) { return save(bond); }

    public List<Bond> saveAll(Iterable<Bond> values) {
        return storage.transaction(() -> {
            java.util.ArrayList<Bond> saved = new java.util.ArrayList<>();
            for (Bond bond : values) {
                storage.insertBond(bond);
                saved.add(bond);
            }
            if (!saved.isEmpty()) storage.markDirty("bonds");
            return List.copyOf(saved);
        });
    }

    public void delete(Bond bond) {
        storage.transaction(() -> {
            storage.removeBond(bond);
            storage.markDirty("bonds");
            return null;
        });
    }

    public void deleteAll() {
        storage.transaction(() -> {
            storage.deleteAll("bonds");
            return null;
        });
    }

    public long count() { return findAll().size(); }
}
