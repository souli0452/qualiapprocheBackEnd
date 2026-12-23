package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.LigneDeJournal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JournalRepository extends JpaRepository<LigneDeJournal, UUID> {

    List<LigneDeJournal> findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(UUID directionId, UUID entiteId);
}
