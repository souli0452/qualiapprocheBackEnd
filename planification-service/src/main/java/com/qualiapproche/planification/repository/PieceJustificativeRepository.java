package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.PieceJustificative;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, UUID> {

    List<PieceJustificative> findAllByResultatMesureIdOrderByCreatedAtAsc(UUID resultatMesureId);

    long countByResultatMesureId(UUID resultatMesureId);
}
