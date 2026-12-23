package com.qualiapproche.workflow.repository;

import com.qualiapproche.workflow.model.DescriptionDeDossier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DescriptionDeDossierRepository extends JpaRepository<DescriptionDeDossier, String> {
}
