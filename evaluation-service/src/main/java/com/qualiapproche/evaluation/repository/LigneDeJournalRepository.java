package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.LigneDeJournal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LigneDeJournalRepository extends JpaRepository<LigneDeJournal, UUID> {

    List<LigneDeJournal> findAllByAuditIdOrderByCreatedAtDesc(UUID auditId);
}
