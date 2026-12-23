package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.PlanTraitement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PlanTraitementRepository extends JpaRepository<PlanTraitement, UUID> {

    Optional<PlanTraitement> findByEnjeuId(UUID enjeuId);
}
