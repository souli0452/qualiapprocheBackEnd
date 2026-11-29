package com.qualiapproche.planification.pilotage.resultat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, UUID> {

    List<PieceJustificative> findAllByResultatMesureIdOrderByCreatedAtAsc(UUID resultatMesureId);

    long countByResultatMesureId(UUID resultatMesureId);
}
