package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartieInteresseeRepository extends JpaRepository<PartieInteressee, UUID> {

    Page<PartieInteressee> findByDirectionId(UUID directionId, Pageable pageable);

    List<PartieInteressee> findByDirectionIdAndStatut(UUID directionId, StatutPI statut);

    Optional<PartieInteressee> findByReferenceAndDirectionId(String reference, UUID directionId);

    boolean existsByDenominationIgnoreCaseAndDirectionId(String denomination, UUID directionId);

    long countByDirectionId(UUID directionId);

    long countByDirectionIdAndStatut(UUID directionId, StatutPI statut);

    List<PartieInteressee> findByDirectionIdAndStatutOrderByScoreDesc(UUID directionId, StatutPI statut);

    List<PartieInteressee> findByDirectionIdAndStatutAndDateProchainerRevueLessThanEqual(
            UUID directionId, StatutPI statut, LocalDate date);

    /** Toutes directions confondues : revues périodiques échues (C7). */
    List<PartieInteressee> findByStatutAndDateProchainerRevueLessThanEqual(StatutPI statut, LocalDate date);

    /** Toutes directions confondues : par statut seul (C7). */
    List<PartieInteressee> findByStatut(StatutPI statut);

    // L13 — tableaux de bord : exclure les fiches archivées des compteurs
    long countByDirectionIdAndArchiveFalse(UUID directionId);

    long countByDirectionIdAndStatutAndArchiveFalse(UUID directionId, StatutPI statut);

    long countByDirectionIdAndConfidentielTrueAndArchiveFalse(UUID directionId);

    List<PartieInteressee> findByDirectionIdAndArchiveFalse(UUID directionId);
}
