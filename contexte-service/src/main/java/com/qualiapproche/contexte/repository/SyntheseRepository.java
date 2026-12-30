package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Synthese;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface SyntheseRepository extends JpaRepository<Synthese, UUID>, JpaSpecificationExecutor<Synthese> {

    Optional<Synthese> findFirstByDirectionIdOrderByPeriodeFinDesc(UUID directionId);
}
