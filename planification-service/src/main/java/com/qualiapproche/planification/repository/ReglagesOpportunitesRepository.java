package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.ReglagesOpportunites;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReglagesOpportunitesRepository extends JpaRepository<ReglagesOpportunites, UUID> {

    Optional<ReglagesOpportunites> findByDirectionId(UUID directionId);
}
