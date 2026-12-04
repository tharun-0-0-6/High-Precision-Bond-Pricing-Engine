package com.bondiq.repository;

import com.bondiq.entity.ElasticityObservation;
import com.bondiq.persistence.CsvStorageService;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Repository
public class ElasticityObservationRepository {
    private final CsvStorageService storage;

    public ElasticityObservationRepository(CsvStorageService storage) { this.storage = storage; }

    public List<ElasticityObservation> findAll() { return storage.elasticityObservations(); }

    public boolean existsByBond_BondId(String bondId) {
        return findAll().stream().anyMatch(value -> value.getBond() != null
                && value.getBond().getBondId().equals(bondId));
    }

    public boolean existsByBond_BondIdAndObservationDateAndSource(
            String bondId, LocalDate date, String source) {
        return findAll().stream().anyMatch(value -> value.getBond() != null
                && value.getBond().getBondId().equals(bondId)
                && value.getObservationDate().equals(date)
                && java.util.Objects.equals(value.getSource(), source));
    }

    public boolean existsBySeriesIdAndObservationId(String seriesId, String observationId) {
        return findAll().stream().anyMatch(value -> value.getSeriesId().equals(seriesId)
                && value.getObservationId().equals(observationId));
    }

    public List<ElasticityObservation> findAllBySeriesIdIsNotNullOrderBySeriesIdAscObservationDateAsc() {
        return findAll().stream().filter(value -> value.getSeriesId() != null)
                .sorted(Comparator.comparing(ElasticityObservation::getSeriesId)
                        .thenComparing(ElasticityObservation::getObservationDate)
                        .thenComparing(ElasticityObservation::getObservationId)).toList();
    }

    public List<ElasticityObservation> findAllBySeriesIdOrderByObservationDateAsc(String seriesId) {
        return findAll().stream().filter(value -> seriesId.equals(value.getSeriesId()))
                .sorted(Comparator.comparing(ElasticityObservation::getObservationDate)
                        .thenComparing(ElasticityObservation::getObservationId)).toList();
    }

    public ElasticityObservation save(ElasticityObservation observation) {
        return storage.transaction(() -> {
            storage.insertElasticityObservation(observation);
            storage.markDirty("elasticity");
            return observation;
        });
    }

    public ElasticityObservation saveAndFlush(ElasticityObservation observation) { return save(observation); }

    public List<ElasticityObservation> saveAll(Iterable<ElasticityObservation> values) {
        return storage.transaction(() -> {
            java.util.ArrayList<ElasticityObservation> saved = new java.util.ArrayList<>();
            for (ElasticityObservation observation : values) {
                storage.insertElasticityObservation(observation);
                saved.add(observation);
            }
            if (!saved.isEmpty()) storage.markDirty("elasticity");
            return List.copyOf(saved);
        });
    }

    public void deleteAll() {
        storage.transaction(() -> {
            storage.deleteAll("elasticity");
            return null;
        });
    }

    public long count() { return findAll().size(); }
}
