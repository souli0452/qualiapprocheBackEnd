package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CriterePertinenceRepository extends JpaRepository<CriterePertinence, UUID> {

    List<CriterePertinence> findByDirectionIdAndActifTrueOrderByOrdre(UUID directionId);

    List<CriterePertinence> findByDirectionIdOrderByOrdre(UUID directionId);

    Optional<CriterePertinence> findByCodeAndDirectionId(String code, UUID directionId);
}
