package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.ParametresReevaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ParametresReevaluationRepository extends JpaRepository<ParametresReevaluation, UUID> {

    Optional<ParametresReevaluation> findByDirectionId(UUID directionId);
}
