package com.qualiapproche.amelioration.repository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import com.qualiapproche.common.utils.StatutEnum;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.qualiapproche.amelioration.entities.PlanAction;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PlanActionRepository extends JpaRepository<PlanAction, UUID>, JpaSpecificationExecutor<PlanAction> {
    List<PlanAction> findPlanActionsByResponsableEmailAndStatus(String responsableEmail, StatutEnum statut);
    Page<PlanAction> findPlanActionsByResponsableEmailAndStatus(String responsableEmail, StatutEnum statut, Pageable pageable);
    List<PlanAction> findPlanActionsByResponsableEmail(String responsableEmail);
    Page<PlanAction> findPlanActionsByResponsableEmail(String responsableEmail, Pageable pageable);
    List<PlanAction> findPlanActionsByStatus(StatutEnum statut);
    List<PlanAction> findPlanActionsByNonConformeId(UUID nonConformeId);

    /** Les plans d'une source — un risque, une opportunité —, dans l'ordre de leur création. */
    List<PlanAction> findByTypeSourceAndSourceIdOrderByCreatedAtAsc(
            com.qualiapproche.common.utils.OrigineDuPlan typeSource, UUID sourceId);

    /**
     * Actions de plusieurs dossiers en une requête.
     *
     * <p>Ce que réclame un tableau de bord : il pose sur les actions deux questions — l'échéance
     * est-elle tenue, l'action est-elle soldée — pour tout un périmètre. Les demander dossier par
     * dossier aurait coûté une requête par non-conformité comptée.</p>
     */
    List<PlanAction> findByNonConformeIdIn(java.util.Collection<UUID> nonConformeIds);

    /** Actions désignées par le moteur comme ouvertes à une décision de l'appelant. */
    Page<PlanAction> findByIdIn(java.util.Collection<UUID> ids, Pageable pageable);

    /**
     * Parmi les identifiants cités, ceux qui désignent encore un plan d'action.
     *
     * <p>Le moteur désigne des dossiers dont il ignore s'ils existent toujours ici : un plan
     * supprimé y laisse son instance en cours, et il restait compté sur les pastilles de
     * l'accueil.</p>
     */
    @Query("SELECT p.id FROM PlanAction p WHERE p.id IN :ids")
    java.util.List<UUID> idsExistantsParmi(@Param("ids") java.util.Collection<UUID> ids);
    @Query(value = "SELECT " +
            "EXTRACT(MONTH FROM created_at) AS mois, " +
            "status, " +
            "COUNT(*) AS total " +
            "FROM plan_action " +
            "WHERE created_at BETWEEN :debut AND :fin " +
            "GROUP BY EXTRACT(MONTH FROM created_at), status " +
            "ORDER BY EXTRACT(MONTH FROM created_at)",
            nativeQuery = true)
    List<Object[]> countStatusByMonth(
            @Param("debut") LocalDateTime debut,
            @Param("fin") LocalDateTime fin);
    PlanAction findPlanActionByNumeroNc(String numeroNc);

    /**
     * Actions qui ne portent ni le numéro de leur dossier, ni son processus émetteur.
     *
     * <p>Personne ne les écrivait : ni l'écran, ni le serveur. La recherche par numéro n'en trouvait
     * aucune et les relances d'échéance annonçaient une action rattachée à « null ».</p>
     */
    @Query("SELECT p FROM PlanAction p WHERE p.nonConformeId IS NOT NULL AND (p.numeroNc IS NULL "
            + "OR TRIM(p.numeroNc) = '' OR p.procEmetteur IS NULL OR TRIM(p.procEmetteur) = '')")
    List<PlanAction> findSansReperesDuDossier();

    @Query("SELECT p FROM PlanAction p, NonConformite n WHERE p.nonConformeId = n.id "
            + "AND (n.structureSoumissionId = :structureId OR n.origineId = :structureId)")
    List<PlanAction> findPlanActionsByStructureId(@Param("structureId") String structureId);

    @Query("SELECT p FROM PlanAction p, NonConformite n WHERE p.nonConformeId = n.id "
            + "AND (n.structureSoumissionId = :structureId OR n.origineId = :structureId)")
    Page<PlanAction> findPlanActionsByStructureId(@Param("structureId") String structureId, Pageable pageable);

    /**
     * Plans d'action qu'un utilisateur a le droit de voir.
     *
     * <p>Un plan se voit là où se voit sa non-conformité : les critères sont ceux de
     * {@link NonConformiteRepository#findVisiblesPar} — sa structure, émettrice ou destinataire,
     * les dossiers qu'il a déclarés ou qui lui sont imputés —, auxquels s'ajoutent les plans dont
     * il est le responsable, qu'une autre structure peut lui confier.</p>
     */
    @Query("SELECT p FROM PlanAction p WHERE p.responsableId = :responsableId "
            + "OR EXISTS (SELECT n.id FROM NonConformite n WHERE n.id = p.nonConformeId AND ("
            + "n.structureSoumissionId = :structureId OR n.origineId = :structureId "
            + "OR n.createdById = :userId OR n.userImputId = :userId))")
    Page<PlanAction> findVisiblesPar(@Param("structureId") String structureId,
            @Param("userId") String userId, @Param("responsableId") UUID responsableId,
            Pageable pageable);
}
