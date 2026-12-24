package com.qualiapproche.contexte.pip.evaluation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NoteCritereRepository extends JpaRepository<NoteCritere, UUID> {

    List<NoteCritere> findByEvaluationPertinenceId(UUID evalId);
}
