package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Exigence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface ExigenceRepository extends JpaRepository<Exigence, UUID>,
        JpaSpecificationExecutor<Exigence> {
}
