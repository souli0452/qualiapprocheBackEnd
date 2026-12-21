package com.qualiapproche.planification.risque;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RisqueRepository extends JpaRepository<Risque, UUID> {

    boolean existsByDirectionIdAndReference(UUID directionId, String reference);

    List<Risque> findAllByDirectionIdOrderByReferenceDesc(UUID directionId);

    List<Risque> findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(UUID directionId, UUID processusId);

    /** Les risques d'un statut, non archivés, dont la prochaine revue tombe au plus tard ce jour-là. */
    List<Risque> findAllByStatutAndArchiveFalseAndDateProchaineRevueLessThanEqual(StatutRisque statut, java.time.LocalDate jour);

    /** Les traitements ouverts dont l'échéance est atteinte ou dépassée ce jour-là. */
    List<Risque> findAllByStatutAndArchiveFalseAndDateEcheanceTraitementLessThanEqual(StatutRisque statut,
                                                                                     java.time.LocalDate jour);

    long countByCategorieId(UUID categorieId);

    /** Recopie le chemin d'une catégorie renommée sur les fiches qui la portent. */
    @Modifying
    @Query("update Risque r set r.categorie = :libelle where r.categorieId = :categorieId")
    int renommerCategorie(@Param("categorieId") UUID categorieId, @Param("libelle") String libelle);
}
