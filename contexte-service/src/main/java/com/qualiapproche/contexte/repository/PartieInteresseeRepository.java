package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutPI;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartieInteresseeRepository extends JpaRepository<PartieInteressee, UUID>, JpaSpecificationExecutor<PartieInteressee> {

    List<PartieInteressee> findByDirectionIdAndStatut(UUID directionId, StatutPI statut);

    Optional<PartieInteressee> findByReferenceAndDirectionId(String reference, UUID directionId);

    boolean existsByDenominationIgnoreCaseAndDirectionId(String denomination, UUID directionId);

    long countByDirectionId(UUID directionId);

    long countByDirectionIdAndStatut(UUID directionId, StatutPI statut);

    List<PartieInteressee> findByDirectionIdAndStatutOrderByScoreDesc(UUID directionId, StatutPI statut);

    List<PartieInteressee> findByDirectionIdAndStatutAndDateProchainerRevueLessThanEqual(
            UUID directionId, StatutPI statut, LocalDate date);

    /** Toutes directions confondues : revues périodiques échues, une fiche archivée ne se relançant plus. */
    List<PartieInteressee> findByStatutAndArchiveFalseAndDateProchainerRevueLessThanEqual(StatutPI statut, LocalDate date);

    /** Toutes directions confondues : par statut seul. */
    List<PartieInteressee> findByStatutAndArchiveFalse(StatutPI statut);

    // Tableaux de bord : exclure les fiches archivées des compteurs
    long countByDirectionIdAndArchiveFalse(UUID directionId);

    long countByDirectionIdAndStatutAndArchiveFalse(UUID directionId, StatutPI statut);

    long countByDirectionIdAndConfidentielTrueAndArchiveFalse(UUID directionId);

    List<PartieInteressee> findByDirectionIdAndArchiveFalse(UUID directionId);
}
