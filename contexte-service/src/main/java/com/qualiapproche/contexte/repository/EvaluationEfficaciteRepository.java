package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface EvaluationEfficaciteRepository extends JpaRepository<EvaluationEfficacite, UUID> {

    List<EvaluationEfficacite> findAllByDirectionIdAndCreatedAtGreaterThanEqualOrderByCreatedAt(UUID directionId, LocalDateTime depuis);

    List<EvaluationEfficacite> findAllByEnjeuIdOrderByCreatedAtDesc(UUID enjeuId);
}
