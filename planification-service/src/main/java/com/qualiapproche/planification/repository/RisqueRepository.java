package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.StatutRisque;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RisqueRepository extends JpaRepository<Risque, UUID>, JpaSpecificationExecutor<Risque> {

    /** La fiche, tenue jusqu'à la fin de la transaction : ses actions s'examinent l'une après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Risque r where r.id = :id")
    Optional<Risque> verrouiller(@Param("id") UUID id);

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
