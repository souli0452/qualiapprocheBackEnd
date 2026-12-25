package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.InstanceCircuitPI;
import com.qualiapproche.contexte.pip.enumeration.TypeCircuitPI;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstanceCircuitPIRepository extends JpaRepository<InstanceCircuitPI, UUID> {

    List<InstanceCircuitPI> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId);

    Optional<InstanceCircuitPI> findByPartieInteresseeIdAndTypeCircuitAndStatut(
            UUID partieInteresseeId, TypeCircuitPI typeCircuit, String statut);

    List<InstanceCircuitPI> findByDirectionIdAndStatut(UUID directionId, String statut);
}
