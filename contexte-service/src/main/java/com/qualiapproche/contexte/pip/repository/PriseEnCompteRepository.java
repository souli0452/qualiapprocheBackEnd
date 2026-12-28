package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.PriseEnCompte;
import com.qualiapproche.contexte.pip.enumeration.StatutPriseEnCompte;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriseEnCompteRepository extends JpaRepository<PriseEnCompte, UUID> {

    List<PriseEnCompte> findByExigenceId(UUID exigenceId);

    Optional<PriseEnCompte> findByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);

    Page<PriseEnCompte> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId, Pageable pageable);

    /** Les prises en compte menées à ce statut, celles des fiches archivées exceptées. */
    @Query("""
            select count(p) from PriseEnCompte p where p.directionId = :direction and p.statut = :statut
            and p.partieInteresseeId in (select i.id from PartieInteressee i where i.archive = false)""")
    long compterParStatut(@Param("direction") UUID directionId, @Param("statut") StatutPriseEnCompte statut);

    boolean existsByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);
}
