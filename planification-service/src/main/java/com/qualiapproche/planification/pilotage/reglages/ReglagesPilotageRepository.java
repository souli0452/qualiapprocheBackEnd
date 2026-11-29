package com.qualiapproche.planification.pilotage.reglages;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReglagesPilotageRepository extends JpaRepository<ReglagesPilotage, UUID> {

    Optional<ReglagesPilotage> findByDirectionId(UUID directionId);

    boolean existsByDirectionId(UUID directionId);
}
