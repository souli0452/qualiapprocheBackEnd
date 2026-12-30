package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Perimetre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

/** Les périmètres d'analyse du module Risques. */
public interface PerimetreRepository extends JpaRepository<Perimetre, UUID>, JpaSpecificationExecutor<Perimetre> {

    boolean existsByDirectionIdAndReference(UUID directionId, String reference);
}
