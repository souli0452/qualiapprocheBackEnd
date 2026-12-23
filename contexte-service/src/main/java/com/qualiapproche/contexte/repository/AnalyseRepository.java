package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Analyse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface AnalyseRepository extends JpaRepository<Analyse, UUID>, JpaSpecificationExecutor<Analyse> {

    Optional<Analyse> findByIdAndDirectionId(UUID id, UUID directionId);
}
