package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.ExportRapport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ExportRapportRepository extends JpaRepository<ExportRapport, UUID> {

    List<ExportRapport> findTop20ByDirectionIdAndStructureIdOrderByCreatedAtDesc(UUID directionId, UUID structureId);
}
