package com.qualiapproche.planification.repository;

import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.planification.entities.PropositionRemontee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PropositionRemonteeRepository
        extends JpaRepository<PropositionRemontee, UUID>, JpaSpecificationExecutor<PropositionRemontee> {

    Optional<PropositionRemontee> findByDeclarationId(UUID declarationId);

    Optional<PropositionRemontee> findByIdAndDirectionId(UUID id, UUID directionId);

    boolean existsByDirectionIdAndReference(UUID directionId, String reference);

    List<PropositionRemontee> findAllByDirectionIdOrderByRecueLeDesc(UUID directionId);

    List<PropositionRemontee> findAllByDirectionIdAndStatutOrderByRecueLeDesc(UUID directionId, StatutRemontee statut);

    List<PropositionRemontee> findAllByStatutAndEcheanceQualificationLeLessThanEqual(StatutRemontee statut,
                                                                                     Instant echeance);
}
