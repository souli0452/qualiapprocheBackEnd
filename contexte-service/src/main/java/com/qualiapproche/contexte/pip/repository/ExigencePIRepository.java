package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.TypeExigence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExigencePIRepository extends JpaRepository<ExigencePI, UUID> {

    Page<ExigencePI> findByDirectionId(UUID directionId, Pageable pageable);

    List<ExigencePI> findByPartieInteresseeIdAndDirectionId(UUID partieId, UUID directionId);

    Optional<ExigencePI> findByReferenceAndDirectionId(String reference, UUID directionId);

    List<ExigencePI> findByDirectionIdAndStatut(UUID directionId, StatutExigence statut);

    long countByDirectionId(UUID directionId);

    long countByDirectionIdAndStatut(UUID directionId, StatutExigence statut);

    List<ExigencePI> findByDirectionIdAndStatutAndDateApplicationLessThanEqual(
            UUID directionId, StatutExigence statut, LocalDate date);

    /** Toutes directions confondues : exigences dont l'échéance est atteinte ou dépassée (L4). */
    List<ExigencePI> findByStatutAndDateEcheanceLessThanEqual(StatutExigence statut, LocalDate date);

    // L13 — tableaux de bord : compter les exigences en retard par date_echeance (et non date_application)
    long countByDirectionIdAndStatutAndDateEcheanceLessThanEqual(UUID directionId, StatutExigence statut,
                                                                  LocalDate date);

    long countByDirectionIdAndType(UUID directionId, TypeExigence type);
}
