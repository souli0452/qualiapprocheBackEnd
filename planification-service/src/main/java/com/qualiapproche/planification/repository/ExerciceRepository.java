package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Exercice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExerciceRepository extends JpaRepository<Exercice, UUID> {

    List<Exercice> findAllByDirectionIdOrderByAnneeDesc(UUID directionId);

    Optional<Exercice> findByDirectionIdAndAnnee(UUID directionId, int annee);
}
