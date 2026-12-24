package com.qualiapproche.contexte.pip.registre;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartieInteresseeRepository extends JpaRepository<PartieInteressee, UUID> {

    Page<PartieInteressee> findByDirectionId(UUID directionId, Pageable pageable);

    List<PartieInteressee> findByDirectionIdAndStatut(UUID directionId, StatutPI statut);

    Optional<PartieInteressee> findByReferenceAndDirectionId(String reference, UUID directionId);

    boolean existsByDenominationIgnoreCaseAndDirectionId(String denomination, UUID directionId);

    long countByDirectionIdAndStatut(UUID directionId, StatutPI statut);
}
