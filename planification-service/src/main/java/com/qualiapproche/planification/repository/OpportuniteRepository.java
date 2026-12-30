package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OpportuniteRepository extends JpaRepository<Opportunite, UUID>, JpaSpecificationExecutor<Opportunite> {

    /** La fiche, tenue jusqu'à la fin de la transaction : ses actions s'examinent l'une après l'autre. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Opportunite o where o.id = :id")
    Optional<Opportunite> verrouiller(@Param("id") UUID id);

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
