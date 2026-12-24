package com.qualiapproche.contexte.pip.evaluation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EvaluationSatisfactionRepository extends JpaRepository<EvaluationSatisfaction, UUID> {

    Page<EvaluationSatisfaction> findByPartieInteresseeIdAndDirectionId(UUID piId, UUID directionId, Pageable pageable);

    List<EvaluationSatisfaction> findByRevueIdAndDirectionId(UUID revueId, UUID directionId);
}
