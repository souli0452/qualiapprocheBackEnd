package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Synthese;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SyntheseRepository extends JpaRepository<Synthese, UUID> {

    List<Synthese> findAllByDirectionIdOrderByCreatedAtDesc(UUID directionId);

    Optional<Synthese> findFirstByDirectionIdOrderByPeriodeFinDesc(UUID directionId);
}
