package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ProgrammeAuditRepository extends JpaRepository<ProgrammeAudit, UUID>, JpaSpecificationExecutor<ProgrammeAudit> {

    boolean existsByDirectionIdAndAnnee(UUID directionId, int annee);
}
