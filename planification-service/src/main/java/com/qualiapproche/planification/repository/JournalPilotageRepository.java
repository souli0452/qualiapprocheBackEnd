package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.JournalPilotage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JournalPilotageRepository extends JpaRepository<JournalPilotage, UUID> {

    Page<JournalPilotage> findAllByDirectionIdAndStructureIdOrderByCreatedAtDesc(UUID directionId, UUID structureId, Pageable pageable);

    Page<JournalPilotage> findAllByDirectionIdAndStructureIdAndEntiteTypeOrderByCreatedAtDesc(UUID directionId, UUID structureId,
                                                                                                String entiteType, Pageable pageable);

    List<JournalPilotage> findAllByEntiteIdOrderByCreatedAtAsc(UUID entiteId);

    /** L'historique d'une fiche, borné à la direction : le plus récent d'abord. */
    List<JournalPilotage> findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(UUID directionId, UUID entiteId);
}
