package com.qualiapproche.planification.lien;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExigencePIRefRepository extends JpaRepository<ExigencePIRef, UUID> {

    Optional<ExigencePIRef> findByDirectionIdAndIdExterne(UUID directionId, String idExterne);

    List<ExigencePIRef> findAllByDirectionId(UUID directionId);

    List<ExigencePIRef> findAllByDirectionIdAndObsoleteFalseOrderByLibelle(UUID directionId);
}
