package com.qualiapproche.planification.lien;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SourceReferentielRepository extends JpaRepository<SourceReferentiel, UUID> {

    Optional<SourceReferentiel> findByDirectionIdAndTypeReferentiel(UUID directionId, TypeReferentiel typeReferentiel);
}
