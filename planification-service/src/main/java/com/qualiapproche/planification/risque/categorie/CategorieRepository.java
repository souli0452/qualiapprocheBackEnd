package com.qualiapproche.planification.risque.categorie;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CategorieRepository extends JpaRepository<Categorie, UUID> {

    List<Categorie> findAllByDirectionIdOrderByOrdreAscLibelleAsc(UUID directionId);

    boolean existsByDirectionId(UUID directionId);

    List<Categorie> findAllByParentId(UUID parentId);
}
