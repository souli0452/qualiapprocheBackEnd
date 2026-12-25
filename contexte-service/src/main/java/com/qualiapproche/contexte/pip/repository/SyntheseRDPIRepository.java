package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.SyntheseRDPI;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SyntheseRDPIRepository extends JpaRepository<SyntheseRDPI, UUID> {

    List<SyntheseRDPI> findByDirectionIdOrderByAnneeDescCycleDesc(UUID directionId);

    Optional<SyntheseRDPI> findByDirectionIdAndAnneeAndCycle(UUID directionId, int annee, int cycle);

    Optional<SyntheseRDPI> findTopByDirectionIdOrderByAnneeDescCycleDesc(UUID directionId);
}
