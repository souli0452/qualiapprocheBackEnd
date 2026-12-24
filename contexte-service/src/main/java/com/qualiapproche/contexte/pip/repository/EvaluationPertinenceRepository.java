package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.EvaluationPertinence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EvaluationPertinenceRepository extends JpaRepository<EvaluationPertinence, UUID> {

    Page<EvaluationPertinence> findByPartieInteresseeIdAndDirectionId(UUID piId, UUID directionId, Pageable pageable);

    List<EvaluationPertinence> findByPartieInteresseeIdAndDirectionIdOrderByDateEvaluationDesc(
            UUID piId, UUID directionId);
}
