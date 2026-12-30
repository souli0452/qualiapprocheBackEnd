package com.qualiapproche.workflow.repository;

import com.qualiapproche.workflow.model.ValidationHistory;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.EntityGraph;

@Repository
public interface ValidationHistoryRepository extends JpaRepository<ValidationHistory, Long> {
    java.util.Optional<ValidationHistory> findTopByValidationInstanceOrderByDecisionDateDesc(
            WorkflowValidationInstance validationInstance);

    /** Traçabilité complète d'une instance, de la plus ancienne décision à la plus récente. */
    @EntityGraph(attributePaths = "fieldValues")
    java.util.List<ValidationHistory> findByValidationInstance_IdOrderByDecisionDateAsc(java.util.UUID instanceId);

    /** La traçabilité d'une instance, page par page ; les valeurs de champ se chargent à la demande. */
    org.springframework.data.domain.Page<ValidationHistory> findByValidationInstance_Id(
            java.util.UUID instanceId, org.springframework.data.domain.Pageable pageable);

    /**
     * Parmi les instances citées, celles sur lesquelles au moins une décision a été prise.
     *
     * <p>Distingue un circuit ouvert d'un circuit engagé : l'instance est créée avec le dossier,
     * et son existence ne dit donc pas que quelqu'un l'a soumis. Rendue en une requête — la poser
     * dossier par dossier aurait coûté une requête par ligne de tableau de bord.</p>
     */
    @org.springframework.data.jpa.repository.Query(
            "select distinct h.validationInstance.id from ValidationHistory h "
                    + "where h.validationInstance.id in :instanceIds")
    java.util.List<java.util.UUID> instancesAyantUneDecision(
            @org.springframework.data.repository.query.Param("instanceIds")
            java.util.Collection<java.util.UUID> instanceIds);

    /**
     * Efface les décisions d'une instance, avec les valeurs de champ qu'elles portent.
     *
     * <p>Sert la disparition d'un dossier supprimé chez son module. Les entités sont chargées
     * avant d'être effacées — c'est ce qui fait jouer la cascade vers {@code fieldValues} ; un
     * effacement en masse les laisserait derrière, et la contrainte de clé étrangère refuserait
     * la suppression.</p>
     */
    void deleteByValidationInstance_Id(java.util.UUID instanceId);
}
