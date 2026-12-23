package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.MethodeEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MethodeEvaluationRepository extends JpaRepository<MethodeEvaluation, UUID> {

    Optional<MethodeEvaluation> findByDirectionIdAndActiveTrue(UUID directionId);

    List<MethodeEvaluation> findAllByDirectionIdOrderByNumeroDesc(UUID directionId);
}
