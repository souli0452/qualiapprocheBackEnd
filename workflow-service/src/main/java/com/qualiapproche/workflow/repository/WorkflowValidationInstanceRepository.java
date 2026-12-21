package com.qualiapproche.workflow.repository;

import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.model.ValidationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;

@Repository
public interface WorkflowValidationInstanceRepository extends JpaRepository<WorkflowValidationInstance, UUID> {

    /** Faits déjà déclarés sur au moins un dossier, sous leur forme stockée. */
    @Query(
            "select distinct i.faits from WorkflowValidationInstance i where i.faits is not null")
    java.util.List<String> faitsDeclares();

    Optional<WorkflowValidationInstance> findTopByResourceIdAndStatusOrderByStartedAtDesc(String resourceId, ValidationStatus status);
    Optional<WorkflowValidationInstance> findTopByResourceIdOrderByStartedAtDesc(String resourceId);
    boolean existsByEtatCodeInAndStatus(List<String> etatCodes, ValidationStatus status);
    boolean existsByWorkflowCodeAndStatus(String workflowCode, ValidationStatus status);

    /**
     * Dossiers arrêtés sur l'une des étapes citées.
     *
     * <p>Sert le replacement des dossiers dont l'étape vient d'être retirée du circuit : il faut
     * les lire pour les déplacer, là où {@code existsByEtatCodeInAndStatus} se contentait de
     * savoir s'il en existait pour refuser la modification.</p>
     */
    List<WorkflowValidationInstance> findByEtatCodeInAndStatus(List<String> etatCodes, ValidationStatus status);

    /**
     * Instances de plusieurs ressources, la plus récente de chacune en tête.
     *
     * <p>Sert la consultation par lot : l'appelant retient la première ligne rencontrée pour
     * chaque ressource. Une requête unique remplace les N que provoquait
     * {@code findTopByResourceIdOrderByStartedAtDesc} appelée en boucle.</p>
     */
    List<WorkflowValidationInstance> findByResourceIdInOrderByStartedAtDesc(Collection<String> resourceIds);

    /**
     * Toutes les instances d'une ressource, terminées comprises.
     *
     * <p>Sert l'effacement d'un dossier supprimé chez son module : il faut les prendre toutes, et
     * non la dernière — un dossier rouvert en porte plusieurs, et n'en laisser qu'une derrière
     * remettrait un fantôme dans les comptes.</p>
     */
    List<WorkflowValidationInstance> findByResourceId(String resourceId);

    /**
     * Circuits en cours d'une famille de ressources.
     *
     * <p>Base du « ce que j'ai à décider » : seul un circuit en cours peut offrir une décision, et
     * le type de ressource borne la recherche au module qui la demande.</p>
     */
    List<WorkflowValidationInstance> findByResourceTypeAndStatus(String resourceType, ValidationStatus status);
    List<WorkflowValidationInstance> findByStatus(ValidationStatus status);

    /**
     * Circuits non terminés d'une famille, ouverts par une personne donnée.
     *
     * <p>Base du « ce que j'ai déposé et qui n'est pas arrivé ». Bornée aux circuits en cours :
     * ce qu'on veut savoir, ce sont les dossiers qui attendent encore quelque chose, et la liste
     * reste ainsi petite quel que soit l'ancienneté du compte.</p>
     */
    List<WorkflowValidationInstance> findByResourceTypeAndCreateurIdAndStatus(
            String resourceType, String createurId, ValidationStatus status);
}
