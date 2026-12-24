package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.DeclarationClimat;
import com.qualiapproche.contexte.enumeration.StatutClimat;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeclarationClimatRepository extends JpaRepository<DeclarationClimat, UUID> {

    Optional<DeclarationClimat> findFirstByDirectionIdAndStatutIn(UUID directionId, Collection<StatutClimat> statuts);

    List<DeclarationClimat> findAllByDirectionIdOrderByCreatedAtDesc(UUID directionId);

    List<DeclarationClimat> findAllByStatut(StatutClimat statut);
}
