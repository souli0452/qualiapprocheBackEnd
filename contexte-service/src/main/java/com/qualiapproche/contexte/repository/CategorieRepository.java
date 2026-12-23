package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Categorie;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategorieRepository extends JpaRepository<Categorie, UUID> {

    List<Categorie> findAllByDirectionIdOrderByOrdreAscLibelleAsc(UUID directionId);

    Optional<Categorie> findByIdAndDirectionId(UUID id, UUID directionId);

    Optional<Categorie> findByDirectionIdAndCode(UUID directionId, String code);
}
