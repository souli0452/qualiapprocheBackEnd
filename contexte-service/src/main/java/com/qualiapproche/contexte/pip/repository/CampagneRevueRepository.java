package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.CampagneRevue;
import com.qualiapproche.contexte.pip.enumeration.StatutCampagneRevue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampagneRevueRepository extends JpaRepository<CampagneRevue, UUID> {

    List<CampagneRevue> findByDirectionIdOrderByAnneeDescCycleDesc(UUID directionId);

    List<CampagneRevue> findByDirectionIdAndStatut(UUID directionId, StatutCampagneRevue statut);

    Optional<CampagneRevue> findByDirectionIdAndAnneeAndCycle(UUID directionId, int annee, int cycle);

    long countByDirectionId(UUID directionId);
}
