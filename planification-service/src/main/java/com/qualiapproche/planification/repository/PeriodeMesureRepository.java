package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.PeriodeMesure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PeriodeMesureRepository extends JpaRepository<PeriodeMesure, UUID> {

    List<PeriodeMesure> findAllByIndicateurIdOrderByDateDebutAsc(UUID indicateurId);

    List<PeriodeMesure> findAllByIndicateurIdInOrderByDateDebutAsc(Collection<UUID> indicateurIds);

    /**
     * Les périodes de l'indicateur qui commencent après une date, et sans résultat : celles qu'un
     * arrêt de suivi rend sans objet. Une période qui porte un résultat reste, avec lui.
     */
    @Modifying
    @Query("DELETE FROM PeriodeMesure p WHERE p.indicateurId = :indicateurId AND p.dateDebut > :apres "
            + "AND NOT EXISTS (SELECT r.id FROM ResultatMesure r WHERE r.periodeMesureId = p.id)")
    int supprimerApres(@Param("indicateurId") UUID indicateurId, @Param("apres") LocalDate apres);

    /** Les périodes de l'indicateur sans résultat : celles qu'une régénération remplace. */
    @Modifying
    @Query("DELETE FROM PeriodeMesure p WHERE p.indicateurId = :indicateurId "
            + "AND NOT EXISTS (SELECT r.id FROM ResultatMesure r WHERE r.periodeMesureId = p.id)")
    int supprimerSansResultat(@Param("indicateurId") UUID indicateurId);
}
