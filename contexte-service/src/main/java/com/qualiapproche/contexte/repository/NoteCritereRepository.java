package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.NoteCriterePI;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NoteCritereRepository extends JpaRepository<NoteCriterePI, UUID> {

    List<NoteCriterePI> findByEvaluationPertinenceId(UUID evalId);
}
