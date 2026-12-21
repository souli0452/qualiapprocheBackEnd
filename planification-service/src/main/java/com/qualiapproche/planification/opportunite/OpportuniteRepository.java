package com.qualiapproche.planification.opportunite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface OpportuniteRepository extends JpaRepository<Opportunite, UUID> {

    boolean existsByDirectionIdAndReference(UUID directionId, String reference);

    List<Opportunite> findAllByDirectionIdOrderByReferenceDesc(UUID directionId);

    List<Opportunite> findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(UUID directionId, UUID processusId);

    List<Opportunite> findAllByStatutAndDateReexamenLessThanEqual(StatutOpportunite statut, LocalDate jour);

    long countByCategorieId(UUID categorieId);

    /** Recopie le chemin d'une catégorie renommée sur les opportunités qui la portent. */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "update Opportunite o set o.categorie = :libelle where o.categorieId = :categorieId")
    int renommerCategorie(@org.springframework.data.repository.query.Param("categorieId") UUID categorieId,
                          @org.springframework.data.repository.query.Param("libelle") String libelle);
}
