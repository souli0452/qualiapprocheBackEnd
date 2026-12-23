package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Evaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvaluationRepository extends JpaRepository<Evaluation, UUID> {

    List<Evaluation> findAllByEnjeuIdOrderByCreatedAtDesc(UUID enjeuId);

    Optional<Evaluation> findFirstByEnjeuIdOrderByCreatedAtDesc(UUID enjeuId);
}
