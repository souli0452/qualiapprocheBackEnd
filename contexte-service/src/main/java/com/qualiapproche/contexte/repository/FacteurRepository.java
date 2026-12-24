package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Facteur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FacteurRepository extends JpaRepository<Facteur, UUID> {

    List<Facteur> findAllByAnalyseIdOrderByCode(UUID analyseId);

    Optional<Facteur> findByIdAndAnalyseId(UUID id, UUID analyseId);

    List<Facteur> findAllByEnjeuId(UUID enjeuId);

    boolean existsByEnjeuId(UUID enjeuId);

    void deleteAllByAnalyseId(UUID analyseId);
}
