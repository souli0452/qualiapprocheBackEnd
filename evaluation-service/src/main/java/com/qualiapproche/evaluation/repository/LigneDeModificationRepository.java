package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.LigneDeModification;
import com.qualiapproche.evaluation.enumeration.StatutDemande;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface LigneDeModificationRepository extends JpaRepository<LigneDeModification, UUID> {

    /** Une demande de ce statut porte-t-elle sur cet audit ? */
    boolean existsByAuditIdAndDemandeStatut(UUID auditId, StatutDemande statut);
}
