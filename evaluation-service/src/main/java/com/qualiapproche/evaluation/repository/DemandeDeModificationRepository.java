package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.DemandeDeModification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DemandeDeModificationRepository extends JpaRepository<DemandeDeModification, UUID> {

    List<DemandeDeModification> findAllByProgrammeIdOrderByCreatedAtDesc(UUID programmeId);
}
