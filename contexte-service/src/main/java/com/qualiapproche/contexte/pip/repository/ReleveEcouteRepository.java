package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.ReleveEcoute;
import com.qualiapproche.contexte.pip.enumeration.StatutReleveEcoute;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface ReleveEcouteRepository extends JpaRepository<ReleveEcoute, UUID> {

    Page<ReleveEcoute> findByDirectionId(UUID directionId, Pageable pageable);

    Page<ReleveEcoute> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId, Pageable pageable);

    Page<ReleveEcoute> findByDirectionIdAndStatut(UUID directionId, StatutReleveEcoute statut, Pageable pageable);

    Optional<ReleveEcoute> findByReferenceAndDirectionId(String reference, UUID directionId);

    long countByDirectionIdAndStatut(UUID directionId, StatutReleveEcoute statut);

    long countByDirectionIdAndDateReleveBetween(UUID directionId, LocalDate du, LocalDate au);

    long countByDirectionIdAndDateReleveGreaterThanEqual(UUID directionId, LocalDate depuis);
}
