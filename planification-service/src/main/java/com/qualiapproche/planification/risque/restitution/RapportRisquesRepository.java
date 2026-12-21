package com.qualiapproche.planification.risque.restitution;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RapportRisquesRepository extends JpaRepository<RapportRisques, UUID> {

    List<RapportRisques> findTop30ByDirectionIdOrderByCreatedAtDesc(UUID directionId);
}
