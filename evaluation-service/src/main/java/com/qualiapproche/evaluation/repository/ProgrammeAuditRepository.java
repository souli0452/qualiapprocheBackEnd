package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ProgrammeAuditRepository extends JpaRepository<ProgrammeAudit, UUID> {

    List<ProgrammeAudit> findAllByDirectionIdOrderByAnneeDesc(UUID directionId);

    boolean existsByDirectionIdAndAnnee(UUID directionId, int annee);
}
