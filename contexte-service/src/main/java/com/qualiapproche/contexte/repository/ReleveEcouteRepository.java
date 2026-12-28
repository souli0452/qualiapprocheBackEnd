package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.ReleveEcoute;
import com.qualiapproche.contexte.enumeration.StatutReleveEcoute;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface ReleveEcouteRepository extends JpaRepository<ReleveEcoute, UUID>, JpaSpecificationExecutor<ReleveEcoute> {

    Page<ReleveEcoute> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId, Pageable pageable);

    Page<ReleveEcoute> findByDirectionIdAndStatut(UUID directionId, StatutReleveEcoute statut, Pageable pageable);

    Optional<ReleveEcoute> findByReferenceAndDirectionId(String reference, UUID directionId);

    long countByDirectionIdAndStatut(UUID directionId, StatutReleveEcoute statut);

    long countByDirectionIdAndDateReleveBetween(UUID directionId, LocalDate du, LocalDate au);

    long countByDirectionIdAndDateReleveGreaterThanEqual(UUID directionId, LocalDate depuis);
}
