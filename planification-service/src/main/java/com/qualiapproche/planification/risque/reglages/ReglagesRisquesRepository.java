package com.qualiapproche.planification.risque.reglages;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReglagesRisquesRepository extends JpaRepository<ReglagesRisques, UUID> {

    Optional<ReglagesRisques> findByDirectionId(UUID directionId);
}
