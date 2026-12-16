package com.qualiapproche.planification.risque;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RisqueRepository extends JpaRepository<Risque, UUID> {

    boolean existsByDirectionIdAndReference(UUID directionId, String reference);

    List<Risque> findAllByDirectionIdOrderByReferenceDesc(UUID directionId);

    List<Risque> findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(UUID directionId, UUID processusId);
}
