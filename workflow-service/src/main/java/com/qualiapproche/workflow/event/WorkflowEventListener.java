package com.qualiapproche.workflow.event;

import com.qualiapproche.workflow.model.WorkflowFieldValue;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.repository.ValidationHistoryRepository;
import com.qualiapproche.workflow.repository.WorkflowFieldValueRepository;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowTransitionRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.workflow.messagerie.MessageSortant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Point unique de propagation d'une transition franchie vers les services métier.
 *
 * <p>Auparavant la notification était éclatée en deux endroits aux règles disjointes :
 * {@code WorkflowStepAction} ne notifiait que sur état terminal, et cet écouteur que les
 * documents. Comme aucun circuit livré ne comporte de transition terminale, les non-conformités
 * et les plans d'action ne recevaient <b>jamais</b> de retour d'état, tandis que le même e-mail
 * partait deux fois sur les étapes intermédiaires. Tout est désormais publié ici, après commit,
 * pour <b>tous</b> les types de ressource et à <b>chaque</b> transition.</p>
 *
 * <p>Le contrat de charge utile est unique et explicite :</p>
 * <ul>
 *   <li>{@code status} — valeur machine : {@code EN_COURS}, {@code APPROVED}, {@code REJECTED}
 *       ou {@code CLOSED} ;</li>
 *   <li>{@code statusName} — étape atteinte, lisible par un humain (ou la décision si terminal) ;</li>
 *   <li>{@code etatCode} — état de traitement métier de l'étape ({@code VALIDATION_RS}, {@code CLOTURE}…) ;</li>
 *   <li>{@code comments} — commentaire saisi lors de la décision ;</li>
 *   <li>{@code decision} — code métier de la transition franchie ({@code REPORTER}, par exemple) ;</li>
 *   <li>{@code transitionId} — identifiant technique de cette transition dans le circuit ;</li>
 *   <li>{@code conditionFranchie} — fait que cette transition exigeait du dossier, ou {@code null} ;</li>
 *   <li>{@code fields} — valeurs saisies lors de la décision, indexées par nom de champ ;</li>
 *   <li>{@code timestamp} — horodatage de la transition.</li>
 * </ul>
 *
 * <p>{@code fields} est ce qui permet à un module métier de recopier une saisie d'étape dans sa
 * propre donnée — un document justificatif de rejet, par exemple. Sans lui, la saisie restait
 * enfermée dans l'historique du moteur et le module devait la redemander à l'utilisateur.</p>
 *
 * <p>{@code conditionFranchie} est ce qui permet à un module d'accrocher un effet métier au
 * <b>point de contrôle</b> plutôt qu'à une étape nommée. Les plans d'action d'une non-conformité
 * étaient confiés à leurs responsables à l'arrivée sur une étape désignée en dur —
 * {@code VALIDATION_RS} : retirer ou renommer cet état dans l'éditeur de circuits suffisait à ce
 * que plus aucun plan ne soit jamais confié, et donc à ce qu'aucun dossier ne puisse plus être
 * clôturé, sans que rien ne le signale. L'effet suit désormais la condition que la transition
 * porte, où que l'administrateur la place.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorkflowEventListener {

    private static final String INSTANCE_CLASS = WorkflowValidationInstance.class.getName();
    private static final String PREFIXE_ETAT_TERMINAL = "TERMINATED_";

    private final WorkflowStepRepository stepRepository;
    private final WorkflowTransitionRepository transitionRepository;
    private final WorkflowValidationInstanceRepository validationInstanceRepository;
    private final ValidationHistoryRepository historyRepository;
    private final WorkflowFieldValueRepository fieldValueRepository;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final NotificateurEtapeParEmail notificateurParEmail;
    private final NotificateurEnBase notificateurEnBase;

    /**
     * Dépose le rappel destiné au service propriétaire du dossier, dans la transaction de la
     * transition : les deux sont committés ensemble, ou pas du tout. Aucun appel réseau ici —
     * seulement une écriture dans la boîte d'envoi ; le rappel partira par le courtier.
     *
     * <p>L'identifiant obtenu est déposé sur l'événement lui-même, que la phase suivante recevra
     * à l'identique.</p>
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void enregistrerNotification(TransitionFranchieEvent event) {
        WorkflowValidationInstance instance = instanceConcernee(event);
        if (instance == null) {
            return;
        }

        Map<String, Object> payload = construireCharge(event, etapeAtteinte(event.getEtatApres()), instance);
        String destination = AdressesMessagerie.rappelsPour(instance.getResourceType());
        UUID ressourceId = uuidOuRien(instance.getResourceId());
        if (destination == null) {
            // Aucun service ne suit ce type de dossier (un audit, par exemple) : rien à lui dire.
            log.debug("Transition sur un dossier de type {} : aucun service destinataire, pas de rappel.",
                    instance.getResourceType());
        } else if (ressourceId == null) {
            // Phase BEFORE_COMMIT : une exception ici annulerait la décision de l'utilisateur. Un
            // identifiant inexploitable prive seulement le service métier de ce rappel.
            log.error("Dossier {} {} : identifiant inexploitable, rappel non déposé.",
                    instance.getResourceType(), instance.getResourceId());
        } else {
            event.setNotificationId(boiteDEnvoi.deposer(destination, AdressesMessagerie.TYPE_RAPPEL_CIRCUIT,
                    RappelDuCircuit.builder()
                            .typeRessource(instance.getResourceType())
                            .ressourceId(ressourceId)
                            .contenu(payload)
                            .auteurId(event.getAuteurId())
                            .auteurNom(nomDe(event.getAuteurId()))
                            .build()));
        }
        // La phase suivante compose le courriel : elle a besoin de la ressource, pas de l'instance.
        event.setResourceId(instance.getResourceId());
        event.setResourceType(instance.getResourceType());
    }

    /**
     * Publie le rappel dès le commit, pour que le service métier soit à jour sans attendre le
     * relais. Un échec n'est pas grave : le rappel reste dans la boîte d'envoi et sera repris.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void remettreNotification(TransitionFranchieEvent event) {
        UUID notificationId = event.getNotificationId();
        if (notificationId != null) {
            boiteDEnvoi.publier(notificationId);
        }

        Optional<WorkflowStep> atteinte = etapeAtteinte(event.getEtatApres());
        Optional<WorkflowTransition> franchie = transitionFranchie(event.getTransitionCode());
        Optional<WorkflowStep> aNotifier = atteinte.isPresent() ? atteinte
                : franchie.map(WorkflowTransition::getFromStep);
        aNotifier.ifPresent(step -> {
            notificateurParEmail.notifier(step, franchie.orElse(null), event);
            if (atteinte.isPresent()) {
                notificateurEnBase.notifier(step, event);
            }
        });
    }

    /**
     * Le nom de l'auteur de la transition, tel que son jeton le donne : la phase BEFORE_COMMIT
     * s'exécute encore dans sa requête. Rien si l'auteur n'est pas l'appelant (geste automatique).
     */
    private static String nomDe(String auteurId) {
        return auteurId != null && auteurId.equals(SecurityUtils.getCurrentUserId())
                ? SecurityUtils.getCurrentUserFullName() : null;
    }

    private WorkflowValidationInstance instanceConcernee(TransitionFranchieEvent event) {
        if (!INSTANCE_CLASS.equals(event.getEntityClass()) || event.getEtatApres() == null) {
            return null;
        }
        return chargerInstance(event.getEntityId());
    }

    private WorkflowValidationInstance chargerInstance(String entityId) {
        try {
            return validationInstanceRepository.findById(UUID.fromString(entityId)).orElse(null);
        } catch (IllegalArgumentException e) {
            log.warn("Identifiant d'instance de workflow inexploitable : {}", entityId);
            return null;
        }
    }

    /**
     * Fait que la transition franchie exigeait du dossier, ou {@code null}.
     *
     * <p>C'est le point de contrôle que le franchissement vient de passer. Un module y accroche ce
     * qu'il doit faire <b>à ce moment-là</b> — confier les plans d'action quand leur affectation
     * est vérifiée — sans avoir à connaître le nom de l'étape qui le porte.</p>
     */
    private String conditionDeLaTransition(String transitionCode) {
        if (transitionCode == null || transitionCode.isBlank()) {
            return null;
        }
        try {
            return transitionRepository.findById(Long.valueOf(transitionCode))
                    .map(t -> t.getConditionRequise())
                    .filter(c -> !c.isBlank())
                    .orElse(null);
        } catch (NumberFormatException e) {
            log.warn("Code de transition inexploitable : {}", transitionCode);
            return null;
        }
    }

    private Optional<WorkflowTransition> transitionFranchie(String transitionCode) {
        if (transitionCode == null || transitionCode.isBlank()) {
            return Optional.empty();
        }
        try {
            return transitionRepository.findById(Long.valueOf(transitionCode));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    /**
     * Étape correspondant à l'état atteint. Vide sur un état terminal synthétique
     * ({@code TERMINATED_*}), qui ne correspond à aucune étape configurée.
     */
    private Optional<WorkflowStep> etapeAtteinte(String etatApres) {
        // Le contrôle de nullité couvre la phase d'après commit, qui n'est pas précédée du
        // filtrage opéré par instanceConcernee().
        if (etatApres == null || estTerminal(etatApres)) {
            return Optional.empty();
        }
        try {
            return stepRepository.findById(Long.valueOf(etatApres));
        } catch (NumberFormatException e) {
            log.warn("L'état atteint '{}' n'est ni terminal ni un identifiant d'étape.", etatApres);
            return Optional.empty();
        }
    }

    /**
     * Compose la charge utile à partir de l'état atteint.
     *
     * <p>Le caractère terminal se lit sur le <b>code de l'état</b>, et non sur l'absence d'étape.
     * Les deux étaient confondus : {@link #etapeAtteinte} rend également un résultat vide quand
     * l'étape est simplement introuvable — supprimée du circuit, ou code non numérique. La charge
     * était alors construite comme celle d'une fin de circuit, et le retrait du préfixe
     * {@code TERMINATED_} s'appliquait à un code qui ne le portait pas : l'exception qui en
     * résultait remontait depuis un écouteur d'avant commit et <b>annulait la transition</b>,
     * transformant une étape mal configurée en échec de la décision de l'utilisateur.</p>
     */
    private Map<String, Object> construireCharge(TransitionFranchieEvent event, Optional<WorkflowStep> etapeAtteinte,
                                                 WorkflowValidationInstance instance) {
        Map<String, Object> payload = new HashMap<>();
        String etatApres = event.getEtatApres();

        if (estTerminal(etatApres)) {
            // Etat terminal : le suffixe porte la décision finale (APPROUVE / REJETE / CLOTURE).
            String decision = etatApres.substring(PREFIXE_ETAT_TERMINAL.length());
            payload.put("status", issueFinale(decision));
            payload.put("statusName", decision);
            payload.put("etatCode", null);
        } else if (etapeAtteinte.isPresent()) {
            WorkflowStep step = etapeAtteinte.get();
            // Une étape qui n'offre aucune action est une fin de circuit, au même titre qu'une
            // action déclarée terminale : le dossier s'y arrête, plus personne n'a de décision à y
            // prendre. Annoncer « en cours » y était doublement faux — le moteur vient de clore
            // l'instance, et le module métier attendait une suite qui ne viendrait jamais. Le
            // libellé de l'étape et son état de traitement restent publiés, eux : c'est ce qui
            // permet de dire « clôturé » plutôt que « terminé ».
            payload.put("status", estSansSuite(step) ? issueDeLEtapeFinale(event, step) : "EN_COURS");
            payload.put("statusName", step.getNomEtape());
            payload.put("etatCode", step.getEtatTraitement());
        } else {
            // Étape introuvable sur un état non terminal : le circuit reste en cours. Le service
            // métier est informé avec ce dont on dispose, plutôt que de le laisser sans nouvelle.
            log.warn("L'étape « {} » atteinte par la ressource est introuvable : la notification "
                    + "est émise sans libellé d'étape.", etatApres);
            payload.put("status", "EN_COURS");
            payload.put("statusName", etatApres);
            payload.put("etatCode", null);
        }

        payload.put("comments", event.getCommentaire());
        payload.put("decision", transitionFranchie(event.getTransitionCode())
                .map(WorkflowTransition::codeEffectif).orElse(event.getTransitionCode()));
        // La nature, elle, ne dépend pas du code que l'administrateur a donné à l'action.
        payload.put("natureDecision", decisionFranchie(event));
        payload.put("transitionId", event.getTransitionCode());
        payload.put("conditionFranchie", conditionDeLaTransition(event.getTransitionCode()));
        payload.put("fields", champsSaisis(instance));
        payload.put("timestamp", LocalDateTime.now().toString());
        return payload;
    }

    /**
     * Valeurs saisies lors de la décision qui vient d'être prise, indexées par nom de champ.
     *
     * <p>Elles sont relues depuis l'historique plutôt que portées par l'événement : celui-ci est
     * publié au franchissement, alors que les valeurs sont rattachées juste après. Cette phase
     * d'avant commit voit donc l'ensemble, là où l'événement ne verrait rien.</p>
     *
     * <p>Le nom du champ sert de clé — c'est le seul repère stable pour le module métier, les
     * identifiants d'étapes changeant d'une installation à l'autre.</p>
     */
    private Map<String, String> champsSaisis(WorkflowValidationInstance instance) {
        return historyRepository.findTopByValidationInstanceOrderByDecisionDateDesc(instance)
                .map(history -> fieldValueRepository.findByHistory_Id(history.getId()).stream()
                        .filter(valeur -> valeur.getFieldName() != null && valeur.getValue() != null)
                        .collect(Collectors.toMap(
                                WorkflowFieldValue::getFieldName,
                                WorkflowFieldValue::getValue,
                                (premiere, seconde) -> seconde)))
                .orElseGet(Map::of);
    }

    private boolean estTerminal(String etatApres) {
        return etatApres != null && etatApres.startsWith(PREFIXE_ETAT_TERMINAL);
    }

    /** L'étape n'offre aucune action : le dossier ne peut plus en sortir. */
    private boolean estSansSuite(WorkflowStep step) {
        return step.getId() != null && !transitionRepository.existsByFromStepId(step.getId());
    }

    /**
     * Issue publiée quand le dossier atteint une étape sans suite.
     *
     * <p>Elle se lit sur la décision qui y a mené, comme pour une action terminale : un circuit
     * peut fort bien se terminer sur une étape « Refusé » comme sur une étape « Clôturé », et
     * confondre les deux ferait entrer en vigueur un document que l'on vient d'écarter.</p>
     *
     * <p>Décision introuvable — transition supprimée depuis, code inattendu — : la fin est
     * annoncée en clôture. L'instance est close de toute façon ; laisser croire au module métier
     * que son dossier avance le laisserait attendre une décision que le moteur refuse désormais.</p>
     */
    private String issueDeLEtapeFinale(TransitionFranchieEvent event, WorkflowStep step) {
        String decision = decisionFranchie(event);
        if (decision == null) {
            log.warn("Étape « {} » sans suite atteinte par une décision introuvable ({}) : la fin "
                            + "de circuit est annoncée en clôture.",
                    step.getNomEtape(), event.getTransitionCode());
            return "CLOSED";
        }
        return issueFinale(decision);
    }

    /** Nature de la décision qui vient d'être prise, ou {@code null} si la transition est inconnue. */
    private String decisionFranchie(TransitionFranchieEvent event) {
        String code = event.getTransitionCode();
        if (code == null) {
            return null;
        }
        try {
            return transitionRepository.findById(Long.valueOf(code))
                    .filter(transition -> transition.getDecision() != null)
                    .map(transition -> transition.getDecision().name())
                    .orElse(null);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Issue publiée quand le circuit se termine, déduite de la nature de la décision finale.
     *
     * <p>Le rejet servait de valeur par défaut : tout suffixe qui n'était pas {@code APPROUVE}
     * devenait {@code REJECTED}. L'arrivée de la clôture rend cette économie fausse — un dossier
     * mis en clôture n'est pas un dossier rejeté — et chaque nature nomme donc son issue.</p>
     */
    private String issueFinale(String decision) {
        if ("APPROUVE".equalsIgnoreCase(decision)) {
            return "APPROVED";
        }
        if ("CLOTURE".equalsIgnoreCase(decision)) {
            return "CLOSED";
        }
        return "REJECTED";
    }


    private static UUID uuidOuRien(String valeur) {
        try {
            return valeur == null ? null : UUID.fromString(valeur);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
