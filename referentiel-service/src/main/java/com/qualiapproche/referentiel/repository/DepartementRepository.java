package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Departement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface DepartementRepository extends JpaRepository<Departement, UUID>,
        JpaSpecificationExecutor<Departement> {
}
