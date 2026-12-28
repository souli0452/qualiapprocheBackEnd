package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.TypeExigence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExigencePIRepository extends JpaRepository<ExigencePI, UUID> {

    Page<ExigencePI> findByDirectionId(UUID directionId, Pageable pageable);

    List<ExigencePI> findByPartieInteresseeIdAndDirectionId(UUID partieId, UUID directionId);

    Optional<ExigencePI> findByReferenceAndDirectionId(String reference, UUID directionId);

    List<ExigencePI> findByDirectionIdAndStatut(UUID directionId, StatutExigence statut);

    List<ExigencePI> findByDirectionIdAndStatutAndDateApplicationLessThanEqual(
            UUID directionId, StatutExigence statut, LocalDate date);

    /** Toutes directions confondues : exigences dont l'échéance est atteinte, sauf déjà satisfaite ou d'une fiche archivée. */
    @Query("""
            select e from ExigencePI e where e.statut = :statut and e.dateEcheance <= :date
            and e.partieInteresseeId in (select p.id from PartieInteressee p where p.archive = false)
            and not exists (select 1 from PriseEnCompte c where c.exigenceId = e.id
                and c.statut = com.qualiapproche.contexte.pip.enumeration.StatutPriseEnCompte.REALISEE)""")
    List<ExigencePI> aRelancer(@Param("statut") StatutExigence statut, @Param("date") LocalDate date);

    // Tableau de bord et synthèse : les exigences d'une fiche archivée ne comptent plus.
    @Query("""
            select count(e) from ExigencePI e where e.directionId = :direction
            and e.partieInteresseeId in (select p.id from PartieInteressee p where p.archive = false)""")
    long compter(@Param("direction") UUID directionId);

    @Query("""
            select count(e) from ExigencePI e where e.directionId = :direction and e.statut = :statut
            and e.partieInteresseeId in (select p.id from PartieInteressee p where p.archive = false)""")
    long compterParStatut(@Param("direction") UUID directionId, @Param("statut") StatutExigence statut);

    /** Échéance passée ; celle du jour court encore. */
    @Query("""
            select count(e) from ExigencePI e where e.directionId = :direction and e.statut = :statut
            and e.dateEcheance < :jour
            and e.partieInteresseeId in (select p.id from PartieInteressee p where p.archive = false)
            and not exists (select 1 from PriseEnCompte c where c.exigenceId = e.id
                and c.statut = com.qualiapproche.contexte.pip.enumeration.StatutPriseEnCompte.REALISEE)""")
    long compterEnRetard(@Param("direction") UUID directionId, @Param("statut") StatutExigence statut,
                         @Param("jour") LocalDate jour);

    @Query("""
            select count(e) from ExigencePI e where e.directionId = :direction and e.type = :type
            and e.partieInteresseeId in (select p.id from PartieInteressee p where p.archive = false)""")
    long compterParType(@Param("direction") UUID directionId, @Param("type") TypeExigence type);
}
