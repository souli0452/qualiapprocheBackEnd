package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.LigneDeJournal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface JournalRepository extends JpaRepository<LigneDeJournal, UUID> {

    List<LigneDeJournal> findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(UUID directionId, UUID entiteId);

    /** Ce que la validation a changé aux fiches d'une direction : pertinence, priorité, archivage. */
    List<LigneDeJournal> findAllByDirectionIdAndEntiteTypeAndChampInAndCreatedAtGreaterThanEqualOrderByCreatedAt(
            UUID directionId, String entiteType, Collection<String> champs, LocalDateTime depuis);
}
