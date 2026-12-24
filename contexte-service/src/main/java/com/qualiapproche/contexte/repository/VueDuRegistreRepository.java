package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.VueDuRegistre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VueDuRegistreRepository extends JpaRepository<VueDuRegistre, UUID> {

    List<VueDuRegistre> findAllByDirectionIdAndUtilisateurIdOrderByNom(UUID directionId, String utilisateurId);

    Optional<VueDuRegistre> findByIdAndDirectionIdAndUtilisateurId(UUID id, UUID directionId, String utilisateurId);
}
