package com.qualiapproche.planification.pilotage.export;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ExportRapportRepository extends JpaRepository<ExportRapport, UUID> {

    List<ExportRapport> findTop20ByDirectionIdAndStructureIdOrderByCreatedAtDesc(UUID directionId, UUID structureId);
}
