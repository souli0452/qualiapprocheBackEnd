package com.qualiapproche.workflow.service;

import com.qualiapproche.common.enumeration.AvancementCircuit;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.workflow.core.port.input.IWorkflowEnginePort;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.workflow.dto.WorkflowDto;
import com.qualiapproche.workflow.dto.WorkflowStepDto;
import com.qualiapproche.workflow.dto.WorkflowTransitionDto;
import com.qualiapproche.workflow.event.CatalogueWorkflowModifieEvent;
import com.qualiapproche.workflow.event.TransitionFranchieEvent;
import com.qualiapproche.workflow.model.Cosignataires;
import com.qualiapproche.workflow.model.FieldType;
import com.qualiapproche.workflow.model.SourceDeChoix;
import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.TypeRessource;
import com.qualiapproche.workflow.model.ValidationHistory;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowFieldValue;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowStepField;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.repository.ValidationHistoryRepository;
import com.qualiapproche.workflow.repository.WorkflowFieldValueRepository;
import com.qualiapproche.workflow.repository.WorkflowRepository;
import com.qualiapproche.workflow.repository.WorkflowStepFieldRepository;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowTransitionRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import com.qualiapproche.workflow.repository.WorkflowSpecification;
import com.qualiapproche.workflow.persistence.model.IWorkflowData;
import com.qualiapproche.workflow.persistence.model.TransitionPersistante;
import com.qualiapproche.workflow.persistence.model.WorkflowPersistant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.workflow.core.exception.WorkflowException;
import com.qualiapproche.workflow.dto.ResultatDecisionDto;
import com.qualiapproche.workflow.dto.SaisieDto;
import com.qualiapproche.workflow.dto.ValidationHistoryDto;
import com.qualiapproche.workflow.dto.WorkflowStateDto;
import com.qualiapproche.workflow.dto.WorkflowStepFieldDto;
import com.qualiapproche.workflow.model.FaitsDuDossier;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Service principal gérant les instances de validation de workflow (Quali-SIRA).
 *
 * <p>Ce service hérite de {@link AbstractWorkflowService} pour centraliser le pilotage
 * des instances spécifiques au métier. Il se charge d'initialiser les workflows,
 * de vérifier les champs de saisie requis lors d'une transition et d'enregistrer
 * les valeurs des champs dynamiques.</p>
 */
@Service
@Slf4j
public class WorkflowService extends AbstractWorkflowService<WorkflowValidationInstance> {

    private final WorkflowRepository workflowRepository;
    private final WorkflowValidationInstanceRepository validationInstanceRepository;
    private final WorkflowStepFieldRepository stepFieldRepository;
    private final WorkflowFieldValueRepository fieldValueRepository;
    private final WorkflowTransitionRepository transitionRepository;
    private final WorkflowStepRepository stepRepository;
    private final StructureUtilisateurService structureUtilisateurService;

    /**
     * Ce service vu à travers son proxy.
     *
     * <p>{@code @Transactional} ne s'applique qu'aux appels qui passent par le proxy Spring : une
     * méthode qui en appelle une autre au sein de la même classe s'en affranchit. La décision
     * groupée en dépend — sans ce détour, les N décisions partageraient une seule transaction, et
     * un refus sur le dernier dossier annulerait tous les précédents.</p>
     */
    @Lazy
    private final WorkflowService self;

    /**
     * Ce service à travers son proxy, ou lui-même à défaut.
     *
     * <p>Un test qui construit le service directement n'a pas de proxy : les décisions du lot
     * partagent alors la transaction de l'appelant. Le comportement métier est le même, seul
     * l'isolement transactionnel diffère — et un test unitaire n'en a pas.</p>
     */
    private WorkflowService self() {
        return self != null ? self : this;
    }

    public WorkflowService(
            IWorkflowEnginePort<IWorkflowData, TransitionPersistante, WorkflowPersistant> moteur,
            ValidationHistoryRepository historyRepository,
            ApplicationEventPublisher eventPublisher,
            WorkflowRepository workflowRepository,
            WorkflowValidationInstanceRepository validationInstanceRepository,
            WorkflowStepFieldRepository stepFieldRepository,
            WorkflowFieldValueRepository fieldValueRepository,
            WorkflowTransitionRepository transitionRepository,
            WorkflowStepRepository stepRepository,
            StructureUtilisateurService structureUtilisateurService,
            @Lazy WorkflowService self) {
        super(moteur, historyRepository, eventPublisher);
        this.self = self;
        this.workflowRepository = workflowRepository;
        this.validationInstanceRepository = validationInstanceRepository;
        this.stepFieldRepository = stepFieldRepository;
        this.fieldValueRepository = fieldValueRepository;
        this.transitionRepository = transitionRepository;
        this.stepRepository = stepRepository;
        this.structureUtilisateurService = structureUtilisateurService;
    }

    /** Les circuits, page par page, triés par défaut sur la date de création descendante. */
    public Page<WorkflowDto> getAllWorkflows(Pageable pageable) {
        WorkflowMapper mapper = new WorkflowMapper();
        return workflowRepository.findAll(Filtres.ordonnee(pageable,
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(mapper::toDto);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date descendante. */
    private static final Set<String> CHAMPS_TRIABLES =
            Set.of("nom", "resourceType", "actif", "cibleId", "createdAt", "updateAt");

    @Transactional
    public WorkflowDto createWorkflow(WorkflowDto dto) {
        WorkflowMapper mapper = new WorkflowMapper();
        Workflow workflow = mapper.toEntity(dto);
        workflow.setResourceType(TypeRessource.normaliser(dto.getResourceType()));
        verifierUniciteDeLaCible(workflow, null);

        attribuerCodesEtapes(workflow);
        resolveTransitions(workflow, dto, EtapesRetirees.aucune());
        horodaterModification(workflow);

        workflow = workflowRepository.save(workflow);
        reloadEngineCatalogue();
        return mapper.toDto(workflow);
    }

    @Transactional
    public WorkflowDto updateWorkflow(UUID id, WorkflowDto dto) {
        WorkflowMapper mapper = new WorkflowMapper();
        Workflow existing = workflowRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Circuit de validation introuvable.", HttpStatus.NOT_FOUND));
        if (validationInstanceRepository.existsByWorkflowCodeAndStatus(
                id.toString(), ValidationStatus.EN_COURS)) {
            throw new BusinessException(
                    "Impossible de modifier ce circuit : des dossiers y sont actuellement en cours. "
                            + "Dupliquez-le pour faire évoluer les nouveaux dossiers sans changer ceux déjà engagés.",
                    HttpStatus.CONFLICT);
        }

        existing.setNom(dto.getNom());
        existing.setDescription(dto.getDescription());
        existing.setResourceType(TypeRessource.normaliser(dto.getResourceType()));
        // L'activation n'était pas reprise : elle n'était retenue qu'à la création, et
        // l'interrupteur de l'éditeur n'avait ensuite plus aucun effet — un circuit ne pouvait
        // ni être retiré du service, ni y être remis.
        existing.setActif(dto.isActif());
        existing.setCibleId(WorkflowMapper.cibleNormalisee(dto.getCibleId()));
        verifierUniciteDeLaCible(existing, existing.getId());

        EtapesRetirees retirees = mergeSteps(existing, dto);
        resolveTransitions(existing, dto, retirees);
        horodaterModification(existing);

        workflowRepository.save(existing);
        reloadEngineCatalogue();
        return mapper.toDto(existing);
    }

    /**
     * Supprime un circuit, à condition qu'aucun dossier ne soit en cours dessus.
     *
     * <p>La suppression était inconditionnelle : elle laissait les instances en cours
     * définitivement inexploitables — le moteur ne peut plus résoudre leur circuit, et toute
     * lecture d'état comme toute décision échouait dès lors en erreur serveur, sans issue possible
     * pour l'utilisateur.</p>
     *
     * <p>Comme pour la modification C11, la présence d'instances en cours impose un refus :
     * leur circuit de rattachement doit rester disponible jusqu'à leur terme.</p>
     */
    @Transactional
    public void deleteWorkflow(UUID id) {
        Workflow workflow = workflowRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "Circuit de validation introuvable.", HttpStatus.NOT_FOUND));

        List<String> codesEtapes = workflow.getSteps().stream()
                .map(WorkflowStep::getId)
                .filter(Objects::nonNull)
                .map(String::valueOf)
                .toList();

        if (!codesEtapes.isEmpty()
                && validationInstanceRepository.existsByEtatCodeInAndStatus(codesEtapes, ValidationStatus.EN_COURS)) {
            throw new BusinessException(
                    "Impossible de supprimer ce circuit : des dossiers y sont actuellement en cours. "
                            + "Terminez-les ou migrez-les avant de le supprimer.",
                    HttpStatus.CONFLICT);
        }

        workflowRepository.delete(workflow);
        reloadEngineCatalogue();
    }

    /**
     * Demande le rechargement du catalogue du moteur, <b>une fois la transaction committée</b>.
     *
     * <p>Le moteur ({@link WorkflowEngine}) ne recharge
     * de lui-même que si la signature de la source change ; sans cette demande, créer ou modifier
     * un circuit resterait sans effet sur l'instance qui a reçu l'appel jusqu'à ce qu'elle
     * constate le changement.</p>
     *
     * <p>Le rechargement avait lieu au sein même de la transaction : le moteur lisait alors des
     * données non encore committées et mémorisait leur signature. Une transaction annulée ensuite
     * — contrainte violée, panne — lui laissait un catalogue décrivant des circuits qui
     * n'existaient pas, et la signature mémorisée correspondant à cet état fantôme, plus rien ne
     * venait le corriger avant la modification suivante. Passer par un événement d'après commit
     * garantit que le moteur ne recharge que ce qui est réellement enregistré.</p>
     */
    private void reloadEngineCatalogue() {
        eventPublisher.publishEvent(new CatalogueWorkflowModifieEvent(this));
    }

    /**
     * Recharge le catalogue du moteur après le commit de la modification.
     *
     * <p>Un échec est journalisé sans être propagé : la transaction est déjà acquise, et le
     * moteur rattrapera de toute façon le changement au prochain contrôle de signature. Lever ici
     * ne ferait que remonter une erreur à un appelant dont la demande a, elle, abouti.</p>
     */
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    public void rechargerCatalogueApresCommit(CatalogueWorkflowModifieEvent event) {
        try {
            this.moteur.init();
        } catch (WorkflowException e) {
            log.error("Rechargement du catalogue de workflows en échec après modification. "
                    + "Le moteur le reprendra au prochain contrôle de signature.", e);
        }
    }

    /**
     * Horodate la modification du circuit pour que la signature du catalogue s'en trouve changée.
     *
     * <p>La signature repose sur {@code max(updateAt)} des circuits, et {@code @PreUpdate} ne se
     * déclenche que si la ligne du circuit est elle-même modifiée. Or l'essentiel des changements
     * ne portent que sur les étapes, les transitions ou les champs : la ligne parente restait
     * intacte, la signature aussi, et les autres instances continuaient à servir un catalogue
     * périmé. Horodater explicitement fait de {@code updateAt} le repère de la dernière mutation
     * du circuit, quelle qu'en soit la profondeur.</p>
     */
    private void horodaterModification(Workflow workflow) {
        workflow.setUpdateAt(LocalDateTime.now());
    }

    /**
     * Attribue à chaque étape son code fonctionnel et en garantit l'unicité au sein du circuit.
     *
     * <p>Le code fourni par l'appelant fait foi ; à défaut il est dérivé du nom de l'étape. Un
     * doublon est refusé plutôt que corrigé en silence : deux étapes partageant un code rendraient
     * toute destination de transition ambiguë.</p>
     */
    private void attribuerCodesEtapes(Workflow workflow) {
        if (workflow.getSteps() == null) {
            return;
        }

        java.util.Set<String> codesUtilises = new java.util.HashSet<>();

        // Les étapes déjà enregistrées gardent leur code — il est immuable — et le réservent.
        for (WorkflowStep step : workflow.getSteps()) {
            if (step.getId() != null && step.getCode() != null && !step.getCode().isBlank()) {
                codesUtilises.add(step.getCode());
            }
        }

        for (WorkflowStep step : workflow.getSteps()) {
            if (codesUtilises.contains(step.getCode()) && step.getId() != null) {
                continue;
            }
            String souhaite = step.getCode() != null && !step.getCode().isBlank()
                    ? normaliserCode(step.getCode())
                    : normaliserCode(step.getNomEtape());

            // Suffixé plutôt que refusé : la même entrée de catalogue peut légitimement servir
            // deux fois dans un circuit — deux vérifications successives, par exemple — et le
            // code venu du catalogue n'est qu'une valeur par défaut, pas une identité imposée.
            String code = codeDisponible(souhaite, codesUtilises);
            codesUtilises.add(code);
            step.setCode(code);
        }
    }

    /** Normalise un code : majuscules, séparateurs réduits au souligné, longueur bornée. */
    private static String normaliserCode(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return "ETAPE";
        }
        String normalise = java.text.Normalizer.normalize(valeur, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase()
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_|_$", "");
        if (normalise.isBlank()) {
            return "ETAPE";
        }
        return normalise.length() > 60 ? normalise.substring(0, 60) : normalise;
    }

    private String codeDisponible(String base, java.util.Set<String> dejaPris) {
        if (!dejaPris.contains(base)) {
            return base;
        }
        for (int suffixe = 2; ; suffixe++) {
            String candidat = base + "_" + suffixe;
            if (!dejaPris.contains(candidat)) {
                return candidat;
            }
        }
    }

    /**
     * Met à jour les étapes en place (par ID) plutôt que de les recréer. C11 refuse en amont
     * toute modification d'un circuit ayant des instances en cours ; les identifiants restent
     * néanmoins stables pour l'historique et les circuits terminés.
     */
    private EtapesRetirees mergeSteps(Workflow existing, WorkflowDto dto) {
        List<WorkflowStepDto> incomingSteps = dto.getSteps() != null ? dto.getSteps() : List.of();

        Map<Long, WorkflowStep> existingById = existing.getSteps().stream()
                .filter(s -> s.getId() != null)
                .collect(Collectors.toMap(WorkflowStep::getId, s -> s));

        // Rapprochement par code fonctionnel et non plus par nom : le nom est un libellé, et le
        // renommer d'une étape suffisait à la faire passer pour une nouvelle.
        Map<String, WorkflowStep> existingByCode = existing.getSteps().stream()
                .filter(s -> s.getCode() != null)
                .collect(Collectors.toMap(WorkflowStep::getCode, s -> s, (s1, s2) -> s1));

        List<WorkflowStep> merged = new java.util.ArrayList<>();
        java.util.Set<Long> seenStepIds = new java.util.HashSet<>();
        // Étapes existantes déjà reprises, pour qu'aucune ne soit rattachée deux fois.
        java.util.Set<Long> dejaRattachees = new java.util.HashSet<>();

        for (WorkflowStepDto stepDto : incomingSteps) {
            if (stepDto.getId() != null && !seenStepIds.add(stepDto.getId())) {
                continue;
            }
            String codeDemande = stepDto.getCode() != null && !stepDto.getCode().isBlank()
                    ? normaliserCode(stepDto.getCode()) : null;

            WorkflowStep step = null;
            if (stepDto.getId() != null) {
                step = existingById.get(stepDto.getId());
            }
            if (step == null && codeDemande != null) {
                // Une étape déjà rattachée à une entrée précédente ne peut pas l'être une seconde
                // fois : sans ce garde, ajouter une étape reprenant le code d'une étape existante
                // les fusionnait en une seule, écrasant son libellé et la dupliquant dans la liste.
                WorkflowStep candidat = existingByCode.get(codeDemande);
                if (candidat != null && !dejaRattachees.contains(candidat.getId())) {
                    step = candidat;
                }
            }
            if (step == null) {
                // Étape nouvelle : son code sera suffixé s'il est déjà pris dans ce circuit.
                step = new WorkflowStep();
            } else {
                dejaRattachees.add(step.getId());
            }

            verifierCodeImmuable(step, codeDemande);
            step.setNomEtape(stepDto.getNomEtape());
            step.setStepOrder(stepDto.getStepOrder());
            step.setResponsableRole(stepDto.getResponsableRole());
            step.setDescription(stepDto.getDescription());
            step.setEtatTraitement(stepDto.getEtatTraitement());
            step.setEmailTemplateCode(stepDto.getEmailTemplateCode());
            step.setDelaiJours(stepDto.getDelaiJours());
            // Un éditeur qui ne connaît pas encore ce réglage ne l'envoie pas : il reste tel quel.
            if (stepDto.getDelaiOuvre() != null) {
                step.setDelaiOuvre(stepDto.getDelaiOuvre());
            }
            step.setRoleEscalade(stepDto.getRoleEscalade());
            step.setDestinataireCourriel(stepDto.getDestinataireCourriel());
            step.setStepTemplateId(stepDto.getStepTemplateId());
            // Absent du DTO, il était remis à zéro à chaque enregistrement : l'étape d'imputation
            // cessait de nommer le titulaire, et les étapes qui lui sont réservées devenaient
            // indécidables.
            step.setChampTitulaire(stepDto.getChampTitulaire());
            // Les co-signataires suivent le même chemin : l'éditeur envoie les personnes qu'il a
            // choisies, la colonne les porte en chaîne. Une liste vidée désactive la séparation des
            // signatures, ce qui est un choix d'administrateur comme un autre.
            step.setCosignataires(Cosignataires.ecrire(stepDto.getCosignataires()));
            step.setWorkflow(existing);
            mergeTransitions(step, stepDto);
            mergeFields(step, stepDto);
            merged.add(step);
        }

        EtapesRetirees retirees = EtapesRetirees.entre(existing.getSteps(), merged);
        replacerLesDossiersDesEtapesRetirees(merged, retirees);
        retirerLesActionsQuiNeMenentNullePart(merged, retirees);

        existing.getSteps().clear();
        existing.getSteps().addAll(merged);
        // Les étapes ajoutées lors de cette modification n'ont pas encore de code.
        attribuerCodesEtapes(existing);
        return retirees;
    }

    /**
     * Les étapes que cet enregistrement retire du circuit, retenues par identifiant et par code.
     *
     * <p>Elles concernent deux choses qui échouaient l'une et l'autre : les <b>dossiers</b> qui s'y
     * trouvaient, et les <b>actions des autres étapes</b> qui y menaient.</p>
     */
    private record EtapesRetirees(Map<Long, WorkflowStep> parId, java.util.Set<String> codes) {

        static EtapesRetirees aucune() {
            return new EtapesRetirees(Map.of(), java.util.Set.of());
        }

        static EtapesRetirees entre(List<WorkflowStep> avant, List<WorkflowStep> conservees) {
            java.util.Set<Long> gardees = conservees.stream()
                    .map(WorkflowStep::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, WorkflowStep> retirees = avant.stream()
                    .filter(step -> step.getId() != null && !gardees.contains(step.getId()))
                    .collect(Collectors.toMap(WorkflowStep::getId, step -> step, (a, b) -> a));
            java.util.Set<String> codes = retirees.values().stream()
                    .map(WorkflowStep::getCode)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            return new EtapesRetirees(retirees, codes);
        }

        boolean vide() {
            return parId.isEmpty();
        }

        boolean contient(WorkflowStep etape) {
            return etape != null && etape.getId() != null && parId.containsKey(etape.getId());
        }

        /** La destination que ce DTO désigne est-elle une étape que l'on vient de retirer ? */
        boolean estDesigneePar(WorkflowTransitionDto transitionDto) {
            if (transitionDto.getToStepId() != null && parId.containsKey(transitionDto.getToStepId())) {
                return true;
            }
            String code = transitionDto.getToStepCode();
            return code != null && !code.isBlank() && codes.contains(normaliserCode(code));
        }
    }

    /**
     * Replace les dossiers dont l'étape vient d'être retirée du circuit.
     *
     * <p>Filet défensif pour d'éventuels appels internes anciens. Le point d'entrée public de
     * modification applique C11 et refuse désormais tout circuit ayant des instances en cours,
     * avant d'appeler cette méthode. Le déplacement conserve les faits et le titulaire du dossier.</p>
     */
    private void replacerLesDossiersDesEtapesRetirees(List<WorkflowStep> conservees,
                                                     EtapesRetirees retirees) {
        if (retirees.vide()) {
            return;
        }
        Map<Long, WorkflowStep> supprimees = retirees.parId();

        List<String> codes = supprimees.keySet().stream().map(String::valueOf).toList();
        List<WorkflowValidationInstance> dossiers = validationInstanceRepository
                .findByEtatCodeInAndStatus(codes, ValidationStatus.EN_COURS);
        if (dossiers.isEmpty()) {
            return;
        }

        // Les étapes nouvelles n'ont pas encore d'identifiant : aucun dossier n'a pu s'y trouver,
        // et rien ne pourrait y être replacé avant l'enregistrement.
        List<WorkflowStep> survivantes = conservees.stream()
                .filter(step -> step.getId() != null)
                .sorted(java.util.Comparator.comparingInt(WorkflowStep::getStepOrder))
                .toList();

        for (WorkflowValidationInstance dossier : dossiers) {
            WorkflowStep retiree = supprimees.get(identifiantNumerique(dossier.getEtatCode()));
            WorkflowStep repli = etapeDeRepli(survivantes, retiree);
            if (repli == null) {
                // Aucune étape ne subsiste : le circuit est vidé de sa substance. Le dossier reste
                // où il est, faute de meilleure place, et le journal le nomme pour qu'on puisse le
                // reprendre à la main.
                log.error("Dossier {} laissé sur l'étape retirée « {} » : ce circuit ne conserve "
                                + "aucune étape où le replacer.",
                        dossier.getResourceId(), retiree != null ? retiree.getNomEtape() : dossier.getEtatCode());
                continue;
            }
            String etatAvant = dossier.getEtatCode();
            String motif = motifDuReplacement(retiree, dossier, repli);
            inscrireLeReplacement(dossier, etatAvant, retiree, repli, motif);
            dossier.setEtatCode(String.valueOf(repli.getId()));
            validationInstanceRepository.save(dossier);
            annoncerLeReplacement(dossier, etatAvant, repli, motif);
            log.warn("Dossier {} replacé de l'étape retirée « {} » vers « {} ».",
                    dossier.getResourceId(),
                    retiree != null ? retiree.getNomEtape() : etatAvant,
                    repli.getNomEtape());
        }
    }

    /**
     * Retire des étapes conservées les actions qui menaient à une étape que l'on vient d'enlever.
     *
     * <p><b>C'est ce qui rendait la suppression d'une étape impossible, dossiers ou pas.</b>
     * {@code workflow_transition.to_step_id} référence {@code workflow_step} sans effacement en
     * cascade : une action d'une <i>autre</i> étape pointant vers celle qu'on retire empêchait sa
     * suppression au moment du vidage. Selon ce que l'éditeur renvoyait, l'administrateur recevait
     * une erreur de contrainte — donc un 500 illisible — ou le refus « aucune étape de ce circuit
     * ne porte le code X ». Or presque toute étape d'un circuit est la destination d'une autre :
     * le traitement est visé par l'imputation, par la validation qui le renvoie, par la
     * contre-validation qui le renvoie aussi. Retirer une étape du milieu était donc à peu près
     * toujours impossible.</p>
     *
     * <p>Ces actions sont <b>supprimées</b>, et non redirigées ni rendues terminales. Une action
     * n'existait que pour mener là où elle menait : la rediriger inventerait un acheminement que
     * personne n'a demandé, et la rendre terminale changerait « renvoyer au traitement » en
     * « clore le dossier » — le contraire de ce qu'elle disait. Mieux vaut une étape à laquelle on
     * n'accède plus, que l'éditeur montre, qu'une action qui ment sur ce qu'elle fait.</p>
     */
    private void retirerLesActionsQuiNeMenentNullePart(List<WorkflowStep> conservees,
                                                       EtapesRetirees retirees) {
        if (retirees.vide()) {
            return;
        }
        for (WorkflowStep etape : conservees) {
            if (etape.getTransitions() == null || etape.getTransitions().isEmpty()) {
                continue;
            }
            List<WorkflowTransition> vers = etape.getTransitions().stream()
                    .filter(transition -> retirees.contient(transition.getToStep()))
                    .toList();
            if (vers.isEmpty()) {
                continue;
            }
            // orphanRemoval sur la collection : les retirer de la liste les efface en base, ce qui
            // libère la référence et permet enfin à l'étape visée de disparaître.
            etape.getTransitions().removeAll(vers);
            vers.forEach(transition -> log.warn(
                    "Action « {} » de l'étape « {} » supprimée : elle menait à l'étape « {} », "
                            + "que cette modification retire du circuit.",
                    transition.getLabel() != null ? transition.getLabel() : transition.getCode(),
                    etape.getNomEtape(),
                    transition.getToStep() != null ? transition.getToStep().getNomEtape() : "?"));
        }
    }

    /**
     * Où ramener un dossier dont l'étape est retirée : la dernière étape conservée qui la précède,
     * à défaut la première du circuit.
     *
     * <p>En arrière plutôt qu'en avant : avancer un dossier reviendrait à tenir pour acquise une
     * décision que personne n'a prise. Le ramener au point de décision précédent ne lui fait rien
     * gagner qu'il n'ait déjà obtenu, et laisse à celui qui y décide le soin de le réorienter.</p>
     */
    private WorkflowStep etapeDeRepli(List<WorkflowStep> survivantes, WorkflowStep retiree) {
        if (survivantes.isEmpty()) {
            return null;
        }
        if (retiree == null) {
            return survivantes.get(0);
        }
        return survivantes.stream()
                .filter(step -> step.getStepOrder() < retiree.getStepOrder())
                .reduce((premiere, suivante) -> suivante)
                .orElse(survivantes.get(0));
    }

    /** Ce qui sera lu du replacement : dans l'historique, dans le courriel, dans la boîte. */
    private String motifDuReplacement(WorkflowStep retiree, WorkflowValidationInstance dossier,
                                      WorkflowStep repli) {
        String nomRetiree = retiree != null && retiree.getNomEtape() != null
                ? retiree.getNomEtape() : dossier.getEtatCode();
        return "L'étape « " + nomRetiree + " » a été retirée du circuit de validation. "
                + "Le dossier est ramené à l'étape « " + repli.getNomEtape() + " ».";
    }

    /** Inscrit le replacement à l'historique du dossier, au nom de qui a modifié le circuit. */
    private void inscrireLeReplacement(WorkflowValidationInstance dossier, String etatAvant,
                                       WorkflowStep retiree, WorkflowStep repli, String motif) {
        ValidationHistory ligne = ValidationHistory.builder()
                .validationInstance(dossier)
                .stepCode(etatAvant)
                .stepName(retiree != null && retiree.getNomEtape() != null
                        ? retiree.getNomEtape() : etatAvant)
                .decision("Étape retirée du circuit")
                .comments(motif)
                .validatorUserId(getCurrentUserId())
                .validatorFullName(getCurrentUserFullName())
                .decisionDate(LocalDateTime.now())
                .build();
        historyRepository.save(ligne);
        // « repli » n'est pas relu ici : il est déjà dans le motif, que la ligne porte.
    }

    /**
     * Annonce le replacement comme n'importe quel changement d'étape.
     *
     * <p>Le dossier a changé d'étape sans que personne ne l'ait décidé : sans cette annonce, le
     * module qui le détient continuerait d'afficher l'étape d'avant — celle qui n'existe plus — et
     * la personne désormais attendue ne saurait pas qu'on l'attend. C'est précisément ce que le
     * franchissement d'une transition publie déjà ; il n'y avait pas de raison qu'un déplacement
     * décidé par l'administrateur soit plus discret qu'une décision d'utilisateur.</p>
     *
     * <p>Aucun code de transition : ce n'est pas une décision, et l'historique le dit ainsi. Les
     * écouteurs y sont préparés — la charge utile porte alors {@code decision} et
     * {@code conditionFranchie} à vide, et l'étape atteinte fournit le reste.</p>
     *
     * <p>Publié après l'enregistrement du dossier, et consommé après le commit de la modification
     * du circuit : un circuit dont l'enregistrement échouerait ensuite n'aura prévenu personne.</p>
     */
    private void annoncerLeReplacement(WorkflowValidationInstance dossier, String etatAvant,
                                       WorkflowStep repli, String motif) {
        eventPublisher.publishEvent(new TransitionFranchieEvent(
                WorkflowValidationInstance.class.getName(),
                dossier.getId().toString(),
                dossier.getWorkflowCode(),
                null,
                etatAvant,
                String.valueOf(repli.getId()),
                getCurrentUserId(),
                motif,
                null));
    }

    /**
     * Interdit la réécriture du code d'une étape déjà enregistrée.
     *
     * <p>Le code est l'identité fonctionnelle de l'étape : les transitions des autres étapes le
     * désignent, et les instances en cours s'y rapportent. Le laisser changer reviendrait à
     * rompre silencieusement ces rattachements. Une étape nouvelle, elle, reçoit le code demandé.</p>
     */
    private void verifierCodeImmuable(WorkflowStep step, String codeDemande) {
        if (step.getId() == null) {
            step.setCode(codeDemande);
            return;
        }
        if (codeDemande != null && step.getCode() != null && !codeDemande.equals(step.getCode())) {
            throw new BusinessException(
                    "Le code de l'étape « " + step.getNomEtape() + " » ne peut pas être modifié ("
                            + step.getCode() + " → " + codeDemande + "). Créez une nouvelle étape "
                            + "si le circuit doit changer.",
                    HttpStatus.CONFLICT);
        }
        if (step.getCode() == null) {
            step.setCode(codeDemande);
        }
    }

    /**
     * Met à jour les champs de saisie d'une étape.
     *
     * <p>Ils étaient purement et simplement ignorés à la modification : seule la création les
     * enregistrait, si bien qu'un circuit existant ne pouvait plus voir ses champs corrigés,
     * ajoutés ou supprimés. Les champs sont appariés par identifiant, à défaut par nom, pour
     * préserver les identifiants déjà référencés par les valeurs saisies en historique.</p>
     */
    private void mergeFields(WorkflowStep step, WorkflowStepDto stepDto) {
        List<WorkflowStepFieldDto> incoming =
                stepDto.getFields() != null ? stepDto.getFields() : List.of();

        Map<Long, WorkflowStepField> existingById = step.getFields().stream()
                .filter(f -> f.getId() != null)
                .collect(Collectors.toMap(WorkflowStepField::getId, f -> f));

        Map<String, WorkflowStepField> existingByName = step.getFields().stream()
                .filter(f -> f.getFieldName() != null)
                .collect(Collectors.toMap(WorkflowStepField::getFieldName, f -> f, (f1, f2) -> f1));

        List<WorkflowStepField> merged = new java.util.ArrayList<>();
        java.util.Set<String> seenNames = new java.util.HashSet<>();

        for (WorkflowStepFieldDto fieldDto : incoming) {
            if (fieldDto.getFieldName() != null && !seenNames.add(fieldDto.getFieldName())) {
                continue;
            }

            WorkflowStepField field = null;
            if (fieldDto.getId() != null) {
                field = existingById.get(fieldDto.getId());
            }
            if (field == null && fieldDto.getFieldName() != null) {
                field = existingByName.get(fieldDto.getFieldName());
            }
            if (field == null) {
                field = new WorkflowStepField();
            }

            field.setFieldName(fieldDto.getFieldName());
            field.setFieldLabel(fieldDto.getFieldLabel());
            field.setType(typeDeChamp(fieldDto.getType()));
            field.setRequired(fieldDto.isRequired());
            field.setOptions(fieldDto.getOptions());
            // La portée était perdue à chaque enregistrement du circuit : le justificatif de rejet
            // redevenait un champ de toutes les décisions, réclamé à l'approbation comme au rejet.
            field.setDecision(decisionDeChamp(fieldDto.getDecision()));
            // Portée la plus étroite : le champ ne se présente qu'à l'action nommée. Non écrite,
            // elle se perdrait au premier enregistrement, comme la portée par décision avant elle.
            field.setActionCode(WorkflowMapper.normaliserCodeAction(fieldDto.getActionCode()));
            field.setStep(step);
            merged.add(field);
        }

        step.getFields().clear();
        step.getFields().addAll(merged);
    }

    /** Portée d'un champ, signalée en 400 explicite plutôt qu'en erreur serveur si le libellé est inconnu. */
    private StepDecision decisionDeChamp(String decision) {
        if (decision == null || decision.isBlank()) {
            return null;
        }
        try {
            return StepDecision.valueOf(decision.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(
                    "Portée de champ inconnue : '" + decision + "'. Valeurs admises : "
                            + java.util.Arrays.toString(StepDecision.values()) + ", ou vide pour toutes.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    /** Type de champ, signalé en 400 explicite plutôt qu'en erreur serveur si le libellé est inconnu. */
    private FieldType typeDeChamp(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return FieldType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(
                    "Type de champ inconnu : '" + type + "'. Valeurs acceptées : "
                            + java.util.Arrays.toString(FieldType.values()) + ".",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void mergeTransitions(WorkflowStep step, WorkflowStepDto stepDto) {
        List<WorkflowTransitionDto> incoming = stepDto.getTransitions() != null ? stepDto.getTransitions() : List.of();
        Map<Long, WorkflowTransition> existingById = step.getTransitions().stream()
                .filter(t -> t.getId() != null)
                .collect(Collectors.toMap(WorkflowTransition::getId, t -> t));

        Map<String, WorkflowTransition> existingByCode = step.getTransitions().stream()
                .filter(t -> t.getCode() != null)
                .collect(Collectors.toMap(WorkflowTransition::getCode, t -> t, (t1, t2) -> t1));

        List<WorkflowTransition> merged = new java.util.ArrayList<>();
        // Les codes déjà attribués dans cette étape : c'est le code, et non plus la décision, qui
        // identifie une action. Une étape peut donc en offrir plusieurs de même nature — valider,
        // ou valider en demandant un complément — là où la seconde était auparavant écartée.
        java.util.Set<String> codesRetenus = new java.util.HashSet<>();

        for (WorkflowTransitionDto transitionDto : incoming) {
            StepDecision decision = transitionDto.getDecision() != null ? StepDecision.valueOf(transitionDto.getDecision()) : null;
            String code = codeUnique(WorkflowMapper.normaliserCodeAction(transitionDto.getCode()),
                    decision, codesRetenus);
            if (code == null) {
                // Ni code ni décision : rien ne permet de désigner cette action, ni de la
                // distinguer d'une autre. La retenir créerait une transition anonyme, que
                // l'unicité en base ne protégerait pas et que l'éditeur ne saurait plus apparier.
                continue;
            }

            WorkflowTransition transition = null;
            if (transitionDto.getId() != null) {
                transition = existingById.get(transitionDto.getId());
            }
            if (transition == null) {
                transition = existingByCode.get(code);
            }

            if (transition == null) {
                transition = new WorkflowTransition();
            }
            transition.setCode(code);
            transition.setDecision(decision);
            transition.setRequiredRole(transitionDto.getRequiredRole());
            transition.setRequiredPermission(WorkflowMapper.normaliserPermission(
                    transitionDto.getRequiredPermission()));
            transition.setEmailTemplateCode(transitionDto.getEmailTemplateCode());
            // Absents d'un éditeur qui ne les connaît pas encore : les effacer rendrait les décisions
            // à leur ancien destinataire, celui qui vient de les prendre.
            if (transitionDto.getDestinataireCourriel() != null) {
                transition.setDestinataireCourriel(transitionDto.getDestinataireCourriel());
            }
            if (transitionDto.getCopieCourriel() != null) {
                transition.setCopieCourriel(transitionDto.getCopieCourriel());
            }
            transition.setLabel(transitionDto.getLabel());
            transition.setIcon(transitionDto.getIcon());
            transition.setSeverity(WorkflowMapper.severiteValide(transitionDto.getSeverity()));
            transition.setConditionRequise(WorkflowMapper.normaliserFait(transitionDto.getConditionRequise()));
            transition.setConditionLibelle(transitionDto.getConditionLibelle());
            if (transitionDto.getAutomatique() != null) {
                transition.setAutomatique(transitionDto.getAutomatique());
            }
            transition.setFromStep(step);
            merged.add(transition);
        }

        step.getTransitions().clear();
        step.getTransitions().addAll(merged);
    }

    /**
     * Code sous lequel une action sera retenue dans son étape, garanti unique.
     *
     * <p>À défaut de code saisi, celui de la décision — c'est ce que portaient de fait les
     * transitions tant qu'une étape n'en offrait que deux. Si ce code est déjà pris, un rang est
     * ajouté : deux actions homonymes se recouvriraient l'une l'autre à l'enregistrement suivant,
     * et l'auteur du circuit verrait disparaître celle qu'il vient d'ajouter.</p>
     *
     * <p>{@code null} quand ni code ni décision ne sont donnés : il n'y a alors rien à retenir.</p>
     */
    private String codeUnique(String codeSaisi, StepDecision decision, java.util.Set<String> dejaPris) {
        String base = codeSaisi != null ? codeSaisi : (decision != null ? decision.name() : null);
        if (base == null) {
            return null;
        }
        if (dejaPris.add(base)) {
            return base;
        }
        for (int rang = 2; rang < 100; rang++) {
            String candidat = base + "_" + rang;
            if (dejaPris.add(candidat)) {
                return candidat;
            }
        }
        throw new BusinessException(
                "L'étape porte trop d'actions nommées « " + base + " ».",
                HttpStatus.BAD_REQUEST);
    }

    /**
     * Rattache chaque transition à son étape de destination.
     *
     * <p>Deux défauts corrigés ici. D'une part la destination n'était cherchée que si
     * {@code toStepId} était fourni : à la création d'un circuit, les étapes n'ont pas encore
     * d'identifiant, si bien qu'<b>aucune</b> transition ne pouvait recevoir de destination et que
     * tout le circuit se terminait dès la première décision. La résolution accepte donc aussi le
     * nom et le rang de l'étape, les deux clés dont dispose l'appelant avant enregistrement.</p>
     *
     * <p>D'autre part l'appariement entre entités et DTO se faisait par position, alors que
     * {@code mergeSteps} écarte au passage les doublons : les deux listes pouvaient diverger et
     * décaler les destinations. L'appariement se fait maintenant par identité d'étape.</p>
     */
    private void resolveTransitions(Workflow workflow, WorkflowDto dto, EtapesRetirees retirees) {
        if (workflow.getSteps() == null || dto.getSteps() == null) {
            return;
        }

        for (WorkflowStep step : workflow.getSteps()) {
            WorkflowStepDto stepDto = dtoDeLEtape(dto, step);
            if (stepDto == null || step.getTransitions() == null || stepDto.getTransitions() == null) {
                continue;
            }

            List<WorkflowTransition> conservees = new java.util.ArrayList<>();
            for (WorkflowTransition transition : step.getTransitions()) {
                WorkflowTransitionDto transitionDto = dtoDeLaTransition(stepDto, transition);
                if (transitionDto != null) {
                    // L'éditeur peut renvoyer une action vers l'étape qu'il vient lui-même de
                    // retirer : la liste des étapes et celle des actions sont deux volets du même
                    // formulaire, et rien n'oblige l'écran à défaire le second en touchant au
                    // premier. Lui opposer « aucune étape ne porte ce code » reviendrait à refuser
                    // une suppression que l'appelant a bel et bien demandée.
                    if (retirees.estDesigneePar(transitionDto)) {
                        log.warn("Action « {} » de l'étape « {} » supprimée : sa destination est "
                                        + "retirée du circuit par cette même modification.",
                                transitionDto.getLabel() != null
                                        ? transitionDto.getLabel() : transitionDto.getCode(),
                                step.getNomEtape());
                        continue;
                    }
                    transition.setToStep(etapeDestination(workflow, transitionDto));
                } else if (retirees.contient(transition.getToStep())) {
                    // Action que l'éditeur n'a pas renvoyée et qui pointe encore vers l'étape
                    // retirée : sans cela, sa référence survivrait et empêcherait l'effacement.
                    continue;
                }
                conservees.add(transition);
            }

            if (conservees.size() != step.getTransitions().size()) {
                step.getTransitions().clear();
                step.getTransitions().addAll(conservees);
            }
        }
    }

    private WorkflowStepDto dtoDeLEtape(WorkflowDto dto, WorkflowStep step) {
        return dto.getSteps().stream()
                .filter(s -> (step.getId() != null && step.getId().equals(s.getId()))
                        || (step.getNomEtape() != null && step.getNomEtape().equals(s.getNomEtape())))
                .findFirst()
                .orElse(null);
    }

    private WorkflowTransitionDto dtoDeLaTransition(WorkflowStepDto stepDto, WorkflowTransition transition) {
        return stepDto.getTransitions().stream()
                .filter(t -> (transition.getId() != null && transition.getId().equals(t.getId()))
                        || (transition.getDecision() != null && t.getDecision() != null
                                && transition.getDecision().name().equals(t.getDecision())))
                .findFirst()
                .orElse(null);
    }

    /**
     * Destination désignée par code d'étape, à défaut par identifiant, à défaut par rang.
     *
     * <p>Le code prime : c'est la seule clé à la fois stable dans le temps et connue de l'appelant
     * avant enregistrement. Le nom n'est plus une clé de résolution — le corriger cassait
     * silencieusement toutes les transitions qui pointaient vers l'étape. Le rang ne subsiste que
     * pour les appelants qui n'ont pas encore basculé sur le code, et il se décale dès qu'on
     * réordonne le circuit.</p>
     */
    private WorkflowStep etapeDestination(Workflow workflow, WorkflowTransitionDto transitionDto) {
        if (transitionDto.getToStepCode() != null && !transitionDto.getToStepCode().isBlank()) {
            String code = normaliserCode(transitionDto.getToStepCode());
            WorkflowStep parCode = workflow.getSteps().stream()
                    .filter(s -> code.equals(s.getCode()))
                    .findFirst().orElse(null);
            if (parCode != null) {
                return parCode;
            }
            throw new BusinessException(
                    "Aucune étape de ce circuit ne porte le code « " + code + " », "
                            + "désigné comme destination d'une transition.",
                    HttpStatus.BAD_REQUEST);
        }
        if (transitionDto.getToStepId() != null) {
            WorkflowStep parId = workflow.getSteps().stream()
                    .filter(s -> transitionDto.getToStepId().equals(s.getId()))
                    .findFirst().orElse(null);
            if (parId != null) {
                return parId;
            }
        }
        if (transitionDto.getToStepOrder() != null) {
            return workflow.getSteps().stream()
                    .filter(s -> transitionDto.getToStepOrder() == s.getStepOrder())
                    .findFirst().orElse(null);
        }
        // Aucune destination désignée : transition terminale, l'état de fin est synthétisé.
        return null;
    }

    @Override
    protected JpaRepository<WorkflowValidationInstance, UUID> getRepository() {
        return this.validationInstanceRepository;
    }

    @Override
    protected String getWorkflowCode() {
        // Can handle multiple, but for generic use, it's determined per-instance in `initialiser(D, code)`
        return null;
    }

    @Override
    protected String getCurrentUserId() {
        return SecurityUtils.getCurrentUserId();
    }

    /**
     * Retourne des DTO et non les entités JPA : l'entité sérialise la destination d'une transition
     * sous forme d'objet {@code toStep} imbriqué, sans {@code toStepId} ni {@code toStepOrder},
     * donnant une forme différente de celle de {@code GET /workflows} pour la même ressource.
     */
    @Transactional(readOnly = true)
    public Page<WorkflowDto> getWorkflowsByType(String documentType, Pageable pageable) {
        WorkflowMapper mapper = new WorkflowMapper();
        return workflowRepository.findAll(WorkflowSpecification.deType(documentType),
                        Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(mapper::toDto);
    }

    /**
     * Circuit à ouvrir pour un dossier, à partir de sa famille et de sa catégorie.
     *
     * <p>Deux branches, dans cet ordre : le circuit <b>réservé à cette cible</b> — l'identifiant du
     * type de document, par exemple — puis, à défaut, le circuit <b>sans cible</b> de la famille,
     * celui livré au premier démarrage. Aucune troisième : si ni l'un ni l'autre n'existe, la
     * demande est refusée en 404 plutôt que servie par un circuit choisi au hasard.</p>
     *
     * <p>La règle vit ici et non chez les modules métier : c'est le moteur qui détient les circuits,
     * et deux implémentations de la même règle auraient fini par divergerpour de bon.</p>
     *
     * @param cible catégorie du dossier, ou {@code null} pour demander le circuit par défaut
     */
    @Transactional(readOnly = true)
    public WorkflowDto circuitPourFamilleEtCible(String famille, String cible) {
        String familleNormalisee = TypeRessource.normaliser(famille);
        String cibleNormalisee = WorkflowMapper.cibleNormalisee(cible);

        List<Workflow> ouvrables = workflowRepository.findByResourceType(familleNormalisee).stream()
                .filter(Workflow::isActif)
                // Le tri rend le choix reproductible tant que l'unicité du couple (famille, cible)
                // n'est pas tenue par la base : sans lui, deux circuits par défaut concurrents
                // feraient varier le résultat d'un appel à l'autre.
                .sorted(java.util.Comparator.comparing(Workflow::getCreatedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();

        if (cibleNormalisee != null) {
            java.util.Optional<Workflow> reserve = ouvrables.stream()
                    .filter(w -> cibleNormalisee.equals(w.getCibleId()))
                    .findFirst();
            if (reserve.isPresent()) {
                return new WorkflowMapper().toDto(reserve.get());
            }
        }

        return ouvrables.stream()
                .filter(Workflow::estLeCircuitParDefaut)
                .findFirst()
                .map(new WorkflowMapper()::toDto)
                .orElseThrow(() -> new BusinessException(
                        cibleNormalisee != null
                                ? "Aucun circuit n'est réservé à cette catégorie, et la famille « "
                                        + familleNormalisee + " » n'a pas de circuit par défaut actif."
                                : "Aucun workflow actif n'est configuré pour le type '"
                                        + familleNormalisee + "'.",
                        HttpStatus.NOT_FOUND));
    }

    /**
     * Refuse un second circuit portant le même couple (famille, cible).
     *
     * <p>C'est ce couple qui rend la résolution non ambiguë : deux circuits réservés au même type de
     * document, ou deux circuits par défaut d'une même famille, laisseraient le choix à l'ordre de
     * la base. Le contrôle est ici et non en base, le temps que les configurations existantes soient
     * démêlées : une contrainte ajoutée d'emblée aurait échoué en silence — Hibernate journalise
     * l'échec d'un {@code ALTER TABLE} sans interrompre le démarrage — sur les installations
     * portant déjà deux circuits sans cible, et l'on aurait cru protégé ce qui ne l'était pas.</p>
     *
     * <p>Les circuits <b>désactivés</b> sont ignorés : ils ne sont plus ouvrables, donc ils
     * n'entrent dans aucune résolution. Interdire de garder l'ancien circuit d'un type à côté du
     * nouveau aurait obligé à le supprimer, avec les dossiers qu'il porte encore.</p>
     */
    private void verifierUniciteDeLaCible(Workflow candidat, UUID idExclu) {
        if (!candidat.isActif()) {
            return;
        }
        String cible = WorkflowMapper.cibleNormalisee(candidat.getCibleId());

        java.util.Optional<Workflow> concurrent = workflowRepository
                .findByResourceType(candidat.getResourceType()).stream()
                .filter(Workflow::isActif)
                .filter(w -> idExclu == null || !idExclu.equals(w.getId()))
                .filter(w -> java.util.Objects.equals(cible, WorkflowMapper.cibleNormalisee(w.getCibleId())))
                .findFirst();

        if (concurrent.isPresent()) {
            throw new BusinessException(
                    cible == null
                            ? "Le circuit « " + concurrent.get().getNom() + " » est déjà le circuit par "
                                    + "défaut des ressources de type " + candidat.getResourceType()
                                    + ". Réservez celui-ci à une catégorie précise, ou désactivez l'autre."
                            : "Le circuit « " + concurrent.get().getNom() + " » est déjà réservé à cette "
                                    + "catégorie. Une catégorie ne peut suivre qu'un circuit à la fois.",
                    HttpStatus.CONFLICT);
        }
    }

    /**
     * Circuit de <b>repli</b> d'une famille de ressource : celui qu'ouvre un module métier quand le
     * dossier n'en désigne aucun.
     *
     * <p>Plusieurs circuits ouvrables par famille sont désormais la règle et non l'exception : un
     * type de document peut désigner le sien ({@code QmsDocumentType.workflowId}), et il doit être
     * ouvrable — donc actif — pour que le dépôt aboutisse. Dès lors, « le circuit actif » ne
     * suffisait plus à désigner quoi que ce soit : la liste était rendue dans l'ordre de la base,
     * sans tri, et le repli des types qui ne désignent rien pouvait changer d'un appel à l'autre.
     * Une même installation aurait ouvert deux circuits différents sur deux documents du même
     * type.</p>
     *
     * <p>Le repli est donc le <b>plus ancien</b> circuit ouvrable de la famille — celui livré au
     * premier démarrage. Un circuit ajouté pour un type précis sert ce type, il ne déplace pas le
     * repli de tous les autres.</p>
     */
    public WorkflowDto getActiveWorkflowByType(String documentType) {
        return circuitPourFamilleEtCible(documentType, null);
    }

    /**
     * Même forme que {@code GET /workflows} (DTO, avec {@code toStepId} / {@code toStepOrder}),
     * et 404 explicite : renvoyer {@code null} produisait un 200 au corps vide, que l'appelant ne
     * pouvait pas distinguer d'un circuit réellement vide.
     */
    @Transactional(readOnly = true)
    public WorkflowDto getWorkflowById(UUID workflowId) {
        return workflowRepository.findById(workflowId)
                .map(new WorkflowMapper()::toDto)
                .orElseThrow(() -> new BusinessException(
                        "Circuit de validation introuvable.", HttpStatus.NOT_FOUND));
    }

    private WorkflowValidationInstance findLastValidationInstanceEntity(UUID resourceId) {
        return validationInstanceRepository.findTopByResourceIdOrderByStartedAtDesc(resourceId.toString()).orElse(null);
    }

    /**
     * Vue typée et cohérente de la dernière instance de validation, exposée aux autres
     * microservices. Remplace l'exposition directe de l'entité JPA (qui portait "workflowCode"
     * plutôt que "workflowId" : support-service lisait silencieusement une clé inexistante et
     * relançait systématiquement en brouillon au lieu de reprendre le circuit précédent).
     */
    @Transactional(readOnly = true)
    public WorkflowInstanceDto getLastValidationInstance(UUID resourceId) {
        WorkflowValidationInstance instance = findLastValidationInstanceEntity(resourceId);
        return instance != null ? toInstanceDto(instance) : null;
    }

    /**
     * Identifiant du circuit porté par une instance, ou {@code null}.
     *
     * <p>Le code de circuit inscrit sur l'instance <b>est</b> l'identifiant du circuit. Une valeur
     * qui n'en est pas un — instance ancienne, reprise manuelle — rend {@code null} plutôt que de
     * faire échouer la lecture de l'état : mieux vaut un dossier sans schéma qu'un dossier
     * illisible.</p>
     */
    private UUID identifiantDuCircuit(WorkflowValidationInstance instance) {
        try {
            return UUID.fromString(instance.getWorkflowCode());
        } catch (Exception ignored) {
            return null;
        }
    }

    private WorkflowInstanceDto toInstanceDto(WorkflowValidationInstance instance) {
        // Résolution best-effort du libellé humain : à défaut d'étape trouvée, le code sert de libellé
        // (comportement déjà utilisé par initiateWorkflow avant ce correctif).
        String currentStateName = instance.getEtat() != null ? instance.getEtat().getLibelle() : instance.getEtatCode();

        return new WorkflowInstanceDto(
                instance.getId(),
                identifiantDuCircuit(instance),
                instance.getStatus().name(),
                instance.getEtatCode(),
                currentStateName
        );
    }

    /**
     * État de validation d'une ressource : étape courante, actions offertes et champs à saisir.
     *
     * <p>Le dossier n'est plus lu qu'une fois. Il l'était deux fois — une première pour
     * l'instance, une seconde par {@code getTransitionsPossibles(UUID)} — et chaque transition
     * offerte donnait ensuite lieu à sa propre requête pour retrouver sa décision.</p>
     */
    @Transactional(readOnly = true)
    public WorkflowStateDto getWorkflowStateForResource(UUID resourceId) {
        WorkflowValidationInstance instance = findLastValidationInstanceEntity(resourceId);
        if (instance == null) {
            return null;
        }

        rattacherEtat(instance);
        java.util.Set<TransitionPersistante> transitions = transitionsPossiblesDe(instance);

        return construireEtat(instance, transitions,
                transitionsCitees(List.of(transitions)),
                etapesCourantes(List.of(instance)),
                saisiesDesDossiers(List.of(instance)));
    }

    /**
     * Ce qui a été saisi sur chacun des dossiers cités, en une requête, la valeur la plus récente
     * d'un champ faisant foi.
     *
     * <p>Les valeurs sont recueillies décision par décision et n'étaient relues que par l'onglet
     * d'historique : une donnée demandée à la troisième étape n'apparaissait plus nulle part à la
     * sixième, sauf si un module métier avait pris soin de la recopier dans une colonne à lui. Le
     * moteur les publie donc avec l'état du circuit, qui accompagne déjà la ressource partout.</p>
     *
     * <p>Une correction ultérieure du même champ remplace la valeur sans la déplacer : l'ordre
     * reste celui dans lequel le dossier a recueilli ses informations, ce qui en fait un compte
     * rendu lisible plutôt qu'un journal à rebours. L'historique, lui, garde les deux valeurs.</p>
     */
    private Map<UUID, List<SaisieDto>> saisiesDesDossiers(
            java.util.Collection<WorkflowValidationInstance> instances) {

        java.util.Set<UUID> identifiants = instances.stream()
                .filter(Objects::nonNull)
                .map(WorkflowValidationInstance::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (identifiants.isEmpty()) {
            return Map.of();
        }

        Map<UUID, Map<String, SaisieDto>> parDossier =
                new java.util.LinkedHashMap<>();

        for (WorkflowFieldValue valeur : fieldValueRepository.saisiesDesInstances(identifiants)) {
            ValidationHistory decision = valeur.getHistory();
            if (decision == null || decision.getValidationInstance() == null
                    || valeur.getFieldName() == null || valeur.getValue() == null) {
                continue;
            }
            parDossier
                    .computeIfAbsent(decision.getValidationInstance().getId(),
                            id -> new java.util.LinkedHashMap<>())
                    .put(valeur.getFieldName(), SaisieDto.builder()
                            .fieldName(valeur.getFieldName())
                            // Le libellé n'est conservé que depuis peu : à défaut, le nom technique
                            // reste le seul repère, et vaut mieux qu'une colonne vide.
                            .fieldLabel(valeur.getFieldLabel() != null && !valeur.getFieldLabel().isBlank()
                                    ? valeur.getFieldLabel() : valeur.getFieldName())
                            .value(valeur.getValue())
                            .stepCode(decision.getStepCode())
                            .stepName(decision.getStepName())
                            .decisionDate(decision.getDecisionDate())
                            .auteur(decision.getValidatorFullName() != null
                                    ? decision.getValidatorFullName() : decision.getValidatorUserId())
                            .build());
        }

        return parDossier.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey, entree -> List.copyOf(entree.getValue().values())));
    }

    /**
     * Assemble la vue d'état à partir d'éléments déjà résolus, sans aucun accès à la base.
     */
    private WorkflowStateDto construireEtat(
            WorkflowValidationInstance instance,
            java.util.Set<TransitionPersistante> transitions,
            Map<Long, WorkflowTransition> transitionsParId,
            Map<Long, WorkflowStep> etapes,
            Map<UUID, List<SaisieDto>> saisies) {

        List<WorkflowStateDto.WorkflowActionDto> actions = transitions.stream()
                .map(t -> WorkflowStateDto.WorkflowActionDto.builder()
                        .code(t.getCode())
                        .libelle(t.getLibelle())
                        .icon(t.getIcon())
                        .severity(t.getSeverite() != null ? t.getSeverite().getCode() : null)
                        .permission(t.getPermission())
                        .decision(natureDe(transitionsParId.get(identifiantNumerique(t.getCode()))))
                        // Le code métier de l'action, sur lequel l'écran apparie les champs qui ne
                        // valent que pour elle. L'identifiant de transition ne le dirait pas : il
                        // change d'une installation à l'autre.
                        .actionCode(codeDe(transitionsParId.get(identifiantNumerique(t.getCode()))))
                        // L'action est offerte même si le dossier ne l'admet pas encore : l'écran
                        // la montre et dit ce qui manque, au lieu de ne rien montrer du tout.
                        .condition(t.getConditionRequise())
                        .conditionLibelle(t.getConditionLibelle())
                        .conditionRemplie(conditionRemplie(instance, t.getConditionRequise()))
                        .build())
                .toList();

        Long etapeCourante = identifiantNumerique(instance.getEtatCode());
        WorkflowStep etape = etapeCourante == null ? null : etapes.get(etapeCourante);
        WorkflowMapper mapper = new WorkflowMapper();

        return WorkflowStateDto.builder()
                .instanceId(instance.getId())
                // Le circuit suivi, pour que l'écran puisse montrer le chemin restant et non
                // seulement l'étape courante.
                .workflowId(identifiantDuCircuit(instance))
                .status(instance.getStatus().name())
                .currentStateCode(instance.getEtatCode())
                .currentStateName(instance.getEtat() != null ? instance.getEtat().getLibelle() : null)
                // Qui est attendu à cette étape. Sans cette information, un écran qui n'offre aucune
                // action ne peut que se taire : l'utilisateur voit un dossier immobile sans savoir
                // s'il doit agir, attendre, ou relancer quelqu'un.
                .currentStepRole(etape == null ? null : etape.getResponsableRole())
                // Pourquoi cet écran n'offre rien à celui qui, pourtant, porte le rôle attendu :
                // il a soumis ce dossier, et l'étape le compte parmi ses signataires.
                .ecarteCommeAuteur(etape != null && Cosignataires.ecarteLAuteur(
                        Cosignataires.lire(etape.getCosignataires()),
                        instance.getCreateurId(), SecurityUtils.getCurrentUserId()))
                .allowedActions(actions)
                .currentStepFields(etape == null ? List.of()
                        : etape.getFields().stream().map(mapper::toDto).toList())
                .pendingDecisions(decisionsEnAttente(instance, etapeCourante))
                // Ce que le dossier a recueilli depuis l'ouverture de son circuit. Il suit ainsi la
                // ressource partout où son état l'accompagne, sans qu'aucun module ne le recopie.
                .saisies(saisies.getOrDefault(instance.getId(), List.of()))
                .build();
    }

    /**
     * Les transitions citées par les actions offertes, en une seule requête.
     *
     * <p>Elles étaient résolues une par une : afficher une liste de dossiers offrant chacun
     * plusieurs actions multipliait d'autant les allers-retours. La transition entière est
     * rapportée — le moteur ne connaît d'elle que son identifiant, mais l'écran a besoin de sa
     * nature et de son code métier.</p>
     */
    private String natureDe(WorkflowTransition transition) {
        return transition == null || transition.getDecision() == null ? null : transition.getDecision().name();
    }

    private String codeDe(WorkflowTransition transition) {
        return transition == null ? null : transition.getCode();
    }

    private Map<Long, WorkflowTransition> transitionsCitees(
            java.util.Collection<java.util.Set<TransitionPersistante>> lots) {
        java.util.Set<Long> identifiants = lots.stream()
                .flatMap(java.util.Set::stream)
                .map(t -> identifiantNumerique(t.getCode()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (identifiants.isEmpty()) {
            return Map.of();
        }
        return transitionRepository.findAllById(identifiants).stream()
                .collect(Collectors.toMap(WorkflowTransition::getId, t -> t));
    }

    /** Le dossier porte-t-il le fait qu'une transition exige ? Sans condition, rien ne retient. */
    private boolean conditionRemplie(WorkflowValidationInstance instance, String conditionRequise) {
        return conditionRequise == null || conditionRequise.isBlank()
                || FaitsDuDossier.contient(instance.getFaits(), conditionRequise);
    }

    /**
     * Décisions que l'étape prévoit mais qu'une condition non remplie retient.
     *
     * <p>Ces décisions figurent désormais aussi dans {@code allowedActions}, marquées
     * {@code conditionRemplie = false} : une condition ne masque plus le bouton, elle motive son
     * refus. Cette liste-ci reste néanmoins rendue, et rendue <b>sans filtrage par rôle</b> — là
     * est sa raison d'être. Ce n'est pas une question d'habilitation : c'est le dossier qui n'est
     * pas prêt, et la raison de l'attente intéresse celui qui doit agir ailleurs pour la lever
     * autant que celui qui décidera.</p>
     */
    private List<WorkflowStateDto.DecisionEnAttenteDto> decisionsEnAttente(
            WorkflowValidationInstance instance, Long etapeCourante) {
        if (etapeCourante == null) {
            return List.of();
        }
        return stepRepository.findAvecTransitionsByIdIn(java.util.Set.of(etapeCourante)).stream()
                .flatMap(step -> step.getTransitions().stream())
                .filter(t -> t.getConditionRequise() != null && !t.getConditionRequise().isBlank())
                .filter(t -> !FaitsDuDossier.contient(
                        instance.getFaits(), t.getConditionRequise()))
                .map(t -> WorkflowStateDto.DecisionEnAttenteDto.builder()
                        .libelle(t.getLabel() != null ? t.getLabel()
                                : (t.getDecision() != null ? t.getDecision().name() : null))
                        .condition(t.getConditionRequise())
                        .conditionLibelle(t.getConditionLibelle())
                        .build())
                .toList();
    }

    /**
     * Étapes courantes des dossiers cités, en une seule requête, leurs champs compris.
     *
     * <p>Une étape terminale ne correspond à aucune ligne : elle est simplement absente du
     * résultat, et l'appelant obtient une vue sans champs ni responsable.</p>
     */
    private Map<Long, WorkflowStep> etapesCourantes(
            java.util.Collection<WorkflowValidationInstance> instances) {
        java.util.Set<Long> etapes = instances.stream()
                .map(i -> identifiantNumerique(i.getEtatCode()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (etapes.isEmpty()) {
            return Map.of();
        }
        return stepRepository.findAvecChampsByIdIn(etapes).stream()
                .collect(Collectors.toMap(WorkflowStep::getId, step -> step));
    }

    /**
     * Identifiant numérique porté par un code d'état ou de transition, ou {@code null}.
     *
     * <p>Les états terminaux synthétiques ({@code TERMINATED_*}) n'en portent pas. Cette
     * distinction était faite en attrapant {@link NumberFormatException} à quatre endroits :
     * une exception servait de test, et le contrat implicite « code d'état = identifiant
     * d'étape » n'était énoncé nulle part.</p>
     */
    private static Long identifiantNumerique(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(code);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Au-delà, la demande est refusée plutôt que servie au prix d'un balayage sans borne. */
    static final int TAILLE_LOT_MAX = 200;

    /**
     * Ressources d'une famille sur lesquelles l'appelant a au moins une décision ouverte.
     *
     * <p>C'est ici, et nulle part ailleurs, que se décide « qui peut agir sur quoi » : l'appartenance
     * à l'étape courante et l'habilitation qu'elle exige sont des propriétés du circuit. Les modules
     * métier composaient jusqu'ici leurs propres listes à partir de l'état de traitement du dossier,
     * si bien qu'un utilisateur voyait — et ouvrait — des dossiers sur lesquels le moteur refusait
     * ensuite toute décision.</p>
     *
     * <p>Le parcours porte sur les circuits <b>en cours</b> de la famille demandée, et les
     * transitions possibles se calculent en mémoire sur le catalogue : aucune requête par
     * ressource.</p>
     */
    @Transactional(readOnly = true)
    public List<UUID> ressourcesADeciderParLAppelant(String resourceType) {
        List<UUID> ressources = new java.util.ArrayList<>();
        for (WorkflowValidationInstance instance : instancesADeciderParLAppelant(resourceType)) {
            UUID ressource = identifiantDe(instance);
            if (ressource != null) {
                ressources.add(ressource);
            }
        }
        return ressources;
    }

    /**
     * La même liste « à traiter », découpée en pages.
     *
     * <p>Le moteur juge chaque dossier en mémoire (habilitation de l'étape, transitions possibles) :
     * la sélection complète se calcule d'abord, et seule la fenêtre demandée en est rendue. La
     * pagination porte donc sur le résultat filtré, non sur une requête bornée en base.</p>
     */
    @Transactional(readOnly = true)
    public Page<UUID> ressourcesADeciderParLAppelant(String resourceType, Pageable pageable) {
        List<UUID> ressources = ressourcesADeciderParLAppelant(resourceType);
        if (pageable.isUnpaged()) {
            return new PageImpl<>(ressources);
        }
        int debut = (int) Math.min(pageable.getOffset(), ressources.size());
        int fin = Math.min(debut + pageable.getPageSize(), ressources.size());
        return new PageImpl<>(ressources.subList(debut, fin), pageable, ressources.size());
    }

    /**
     * L'identifiant de ressource porté par une instance, ou {@code null} s'il est inexploitable.
     *
     * <p>Extrait pour que la liste et le regroupement par étape écartent <b>les mêmes</b> dossiers.
     * Chacun le faisait à sa façon : la liste taisait l'identifiant illisible, le compte le
     * comptait quand même, et l'écart ne se voyait que sur un tableau de bord annonçant un dossier
     * que la liste n'affichait pas.</p>
     */
    private UUID identifiantDe(WorkflowValidationInstance instance) {
        try {
            return UUID.fromString(instance.getResourceId());
        } catch (IllegalArgumentException | NullPointerException e) {
            log.warn("Identifiant de ressource inexploitable sur l'instance {}", instance.getId());
            return null;
        }
    }

    /**
     * Les dossiers d'une famille qui attendent l'appelant, groupés par étape.
     *
     * <p>Ce que le compteur d'un tableau de bord demande, et que la liste des identifiants ne
     * savait pas dire sans que l'appelant redemande l'état de chaque dossier — une requête par
     * ligne affichée.</p>
     *
     * <p><b>Les identifiants, et non leur nombre.</b> Le moteur comptait lui-même, et son compte
     * était faux dès qu'un dossier avait disparu du module qui le porte : une suppression ne le
     * lui disant pas, l'instance restait en cours et gonflait le compteur d'un dossier que la
     * liste, elle, ne pouvait pas afficher. Le moteur sait quels dossiers <b>il</b> tient ; seul
     * le module sait lesquels existent encore. Le compte revient donc à celui qui peut le
     * garantir, et l'écran ne peut plus annoncer une ligne qu'il n'affiche pas.</p>
     *
     * <p><b>Les clés viennent du circuit, jamais du code.</b> Aucune étape n'est nommée ici : le
     * libellé est celui que porte l'étape où le dossier se trouve, tel que l'éditeur l'a écrit.
     * Une étape ajoutée, renommée ou retirée se voit donc dans le compte sans qu'une ligne change,
     * et un second circuit servant la même famille n'a pas à être prévu.</p>
     *
     * <p><b>La portée est celle de l'appelant, et elle n'est pas calculée ici.</b> Un dossier n'est
     * retenu que si le moteur lui reconnaît une décision possible : l'habilitation de l'étape, la
     * structure du dossier et les permissions de portée y sont déjà toutes appliquées, par le même
     * {@link #instancesADeciderParLAppelant} que sert la liste « à traiter ». Un agent compte donc
     * les siens, un pilote ceux de sa structure, une fonction transverse ceux de l'organisme —
     * sans qu'aucun rôle ne soit nommé.</p>
     *
     * <p>Ordonné par libellé : le résultat doit être le même d'un appel à l'autre, et le circuit ne
     * porte pas d'ordre qui vaille au-delà d'une seule branche.</p>
     */
    @Transactional(readOnly = true)
    public Map<String, List<UUID>> dossiersADeciderParEtape(String resourceType) {
        Map<String, List<UUID>> parEtape = new java.util.TreeMap<>();
        for (WorkflowValidationInstance instance : instancesADeciderParLAppelant(resourceType)) {
            UUID ressource = identifiantDe(instance);
            if (ressource == null) {
                continue;
            }
            parEtape.computeIfAbsent(libelleDeLEtape(instance), cle -> new java.util.ArrayList<>())
                    .add(ressource);
        }
        return parEtape;
    }

    /**
     * Oublie tout ce que le moteur tient sur une ressource que son module vient de supprimer.
     *
     * <p>Rien ne le lui disait : le dossier disparaissait du module et son instance restait « en
     * cours » ici, indéfiniment. Elle continuait d'alimenter tout ce qui se compte sans relire la
     * table du module — le tableau de bord par étape en premier, qui annonçait des dossiers que la
     * liste « à traiter » n'affichait pas, puisqu'elle, va les relire.</p>
     *
     * <p>Supprime plutôt que de clore : {@code TERMINE} veut dire « le circuit est allé à son
     * terme », et les tableaux de bord comptent ces dossiers-là parmi les clôturés. Un dossier
     * effacé n'a pas été clôturé, il n'a plus eu lieu — le compter parmi les clôtures remplacerait
     * une surévaluation par une autre. L'historique des décisions part avec l'instance : il ne
     * renvoie plus à rien.</p>
     *
     * @return le nombre d'instances effacées, pour que l'appelant puisse le journaliser
     */
    @Transactional
    public int oublierRessource(UUID resourceId) {
        if (resourceId == null) {
            return 0;
        }
        List<WorkflowValidationInstance> instances =
                validationInstanceRepository.findByResourceId(resourceId.toString());
        for (WorkflowValidationInstance instance : instances) {
            historyRepository.deleteByValidationInstance_Id(instance.getId());
        }
        validationInstanceRepository.deleteAll(instances);
        return instances.size();
    }

    /**
     * Les instances en cours d'une famille sur lesquelles l'appelant a une décision à prendre.
     *
     * <p>C'est le moteur qui répond, non un rapprochement d'états : une transition franchissable
     * suppose l'habilitation de l'étape satisfaite, la structure du dossier vérifiée, et le
     * dossier ni terminé ni bloqué.</p>
     */
    private List<WorkflowValidationInstance> instancesADeciderParLAppelant(String resourceType) {
        String famille = TypeRessource.normaliser(resourceType);
        List<WorkflowValidationInstance> enCours =
                validationInstanceRepository.findByResourceTypeAndStatus(famille, ValidationStatus.EN_COURS);

        List<WorkflowValidationInstance> aDecider = new java.util.ArrayList<>();
        for (WorkflowValidationInstance instance : enCours) {
            try {
                rattacherEtat(instance);
                if (transitionsPossiblesDe(instance).isEmpty()) {
                    continue;
                }
            } catch (BusinessException e) {
                // Étape disparue du circuit : le dossier est écarté plutôt que de faire échouer
                // la liste entière. Il reste visible en consultation.
                log.warn("Circuit de la ressource {} non exploitable, elle est écartée du « à traiter » : {}",
                        instance.getResourceId(), e.getMessage());
                continue;
            }
            aDecider.add(instance);
        }
        return aDecider;
    }

    /**
     * Le nom de l'étape où le dossier se trouve, tel qu'il s'affiche.
     *
     * <p>Repli sur le code quand l'étape n'a pas de libellé : mieux vaut une clé technique qu'un
     * compte reversé sous {@code null}, où il se confondrait avec celui d'une autre étape muette.</p>
     */
    private String libelleDeLEtape(WorkflowValidationInstance instance) {
        if (instance.getEtat() != null && instance.getEtat().getLibelle() != null
                && !instance.getEtat().getLibelle().isBlank()) {
            return instance.getEtat().getLibelle();
        }
        return instance.getEtatCode() != null ? instance.getEtatCode() : "Étape inconnue";
    }

    /**
     * États de plusieurs ressources en un appel, à coût constant en nombre de requêtes.
     *
     * <p>L'appel unique masquait jusqu'ici un coût par ressource resté intact : la méthode
     * répétait simplement la lecture unitaire, soit six requêtes par dossier plus une par action
     * offerte — près de quatre cents pour une page de cinquante documents, dont une centaine de
     * contrôles de version du catalogue rigoureusement identiques. Les dossiers, les décisions et
     * les champs de saisie sont désormais chargés en trois requêtes, quel que soit le nombre de
     * ressources demandées.</p>
     *
     * <p>Un dossier dont l'étape courante a disparu du circuit est écarté du résultat plutôt que
     * de faire échouer toute la page : c'est une consultation, et l'incohérence ne concerne qu'un
     * dossier.</p>
     */
    @Transactional(readOnly = true)
    public Map<UUID, WorkflowStateDto> getWorkflowStatesForResources(List<UUID> resourceIds) {
        Map<UUID, WorkflowStateDto> etats = new java.util.LinkedHashMap<>();
        if (resourceIds == null || resourceIds.isEmpty()) {
            return etats;
        }
        List<UUID> demandees = resourceIds.stream().filter(Objects::nonNull).distinct().toList();
        if (demandees.size() > TAILLE_LOT_MAX) {
            throw new BusinessException(
                    "Trop de ressources demandées en une fois (" + demandees.size() + "). "
                            + "Le maximum est de " + TAILLE_LOT_MAX + ".",
                    HttpStatus.BAD_REQUEST);
        }

        Map<UUID, WorkflowValidationInstance> instances = dernieresInstances(demandees);
        if (instances.isEmpty()) {
            return etats;
        }

        // Les transitions se calculent sur le catalogue en mémoire : aucune requête ici.
        Map<UUID, java.util.Set<TransitionPersistante>> actionsParRessource = new java.util.LinkedHashMap<>();
        for (Map.Entry<UUID, WorkflowValidationInstance> entree : instances.entrySet()) {
            try {
                rattacherEtat(entree.getValue());
                actionsParRessource.put(entree.getKey(), transitionsPossiblesDe(entree.getValue()));
            } catch (BusinessException e) {
                log.warn("État de la ressource {} non exploitable, elle est écartée de la liste : {}",
                        entree.getKey(), e.getMessage());
            }
        }

        Map<Long, WorkflowTransition> actions = transitionsCitees(actionsParRessource.values());
        Map<Long, WorkflowStep> etapes = etapesCourantes(instances.values());
        Map<UUID, List<SaisieDto>> saisies =
                saisiesDesDossiers(instances.values());

        for (Map.Entry<UUID, java.util.Set<TransitionPersistante>> entree : actionsParRessource.entrySet()) {
            etats.put(entree.getKey(), construireEtat(
                    instances.get(entree.getKey()), entree.getValue(), actions, etapes, saisies));
        }
        return etats;
    }

    /**
     * Où en est chacune des ressources citées, en deux requêtes quel qu'en soit le nombre.
     *
     * <p>Pendant allégé de {@link #getWorkflowStatesForResources} pour les tableaux de bord : ils
     * comptent des dossiers, ils n'en affichent aucun. Leur rendre l'état complet — actions
     * offertes, champs de saisie, valeurs recueillies — aurait fait payer, pour un simple total,
     * le prix d'une page de fiches.</p>
     *
     * <p>C'est ce qui dispense les modules métier de nommer une étape. Compter les dossiers clos
     * en cherchant l'état {@code CLOTURE}, ou les brouillons en cherchant le statut {@code DRAFT},
     * revenait à recopier dans chaque module une partie du circuit : le chiffre devenait faux dès
     * qu'une étape était ajoutée, renommée, ou qu'un second circuit servait la même famille de
     * dossiers.</p>
     *
     * <p>Une ressource sans instance est rendue {@link AvancementCircuit#NON_ENGAGE} plutôt
     * qu'omise : le tableau de bord compte alors ce qu'il a demandé, et non ce que le moteur
     * connaît.</p>
     */
    @Transactional(readOnly = true)
    public Map<UUID, AvancementCircuit> avancementDesRessources(List<UUID> resourceIds) {
        Map<UUID, AvancementCircuit> avancements = new java.util.LinkedHashMap<>();
        if (resourceIds == null || resourceIds.isEmpty()) {
            return avancements;
        }
        List<UUID> demandees = resourceIds.stream().filter(Objects::nonNull).distinct().toList();
        if (demandees.size() > TAILLE_LOT_MAX) {
            throw new BusinessException(
                    "Trop de ressources demandées en une fois (" + demandees.size() + "). "
                            + "Le maximum est de " + TAILLE_LOT_MAX + ".",
                    HttpStatus.BAD_REQUEST);
        }

        Map<UUID, WorkflowValidationInstance> instances = dernieresInstances(demandees);

        // L'instance naît avec le dossier : son existence ne dit pas qu'il a été soumis. Seule une
        // décision enregistrée le dit — et c'est exactement ce qu'est un brouillon, un dossier que
        // son auteur n'a pas encore remis au circuit.
        java.util.Set<UUID> engagees = new java.util.HashSet<>(
                instances.values().isEmpty()
                        ? List.of()
                        : historyRepository.instancesAyantUneDecision(
                                instances.values().stream()
                                        .map(WorkflowValidationInstance::getId)
                                        .filter(Objects::nonNull)
                                        .toList()));

        for (UUID ressource : demandees) {
            WorkflowValidationInstance instance = instances.get(ressource);
            if (instance == null) {
                avancements.put(ressource, AvancementCircuit.NON_ENGAGE);
            } else if (instance.getStatus() == ValidationStatus.TERMINE) {
                avancements.put(ressource, AvancementCircuit.TERMINE);
            } else {
                avancements.put(ressource, engagees.contains(instance.getId())
                        ? AvancementCircuit.EN_COURS
                        : AvancementCircuit.NON_ENGAGE);
            }
        }
        return avancements;
    }

    /**
     * Les dossiers d'une famille que l'appelant a ouverts et dont le circuit n'est pas terminé,
     * avec, pour chacun, s'il l'a soumis ou s'il le garde encore.
     *
     * <p>C'est ce que réclame l'accueil : distinguer ce qu'on n'a jamais remis au circuit de ce
     * qu'on lui a remis et qui attend quelqu'un d'autre. Le module métier ne peut pas y répondre
     * sans relire tous les dossiers de la personne ; le moteur, lui, tient le créateur sur
     * l'instance et n'a qu'à interroger les circuits ouverts.</p>
     *
     * <p>Les circuits terminés sont exclus : ils n'attendent plus rien, et les inclure aurait fait
     * grandir la réponse à mesure que le compte vieillit, pour un écran qui ne s'intéresse qu'à ce
     * qui est en cours.</p>
     *
     * <p>Un circuit ouvert avant que le créateur ne soit inscrit sur l'instance n'y figure pas :
     * rien ne le rattache à personne. Ce sont des dossiers anciens, et pour l'essentiel déjà
     * clos.</p>
     */
    @Transactional(readOnly = true)
    public Map<UUID, AvancementCircuit> mesDossiersOuverts(String resourceType) {
        String appelant = SecurityUtils.getCurrentUserId();
        if (appelant == null || appelant.isBlank()) {
            return Map.of();
        }
        List<WorkflowValidationInstance> ouverts = validationInstanceRepository
                .findByResourceTypeAndCreateurIdAndStatus(
                        TypeRessource.normaliser(resourceType), appelant, ValidationStatus.EN_COURS);
        if (ouverts.isEmpty()) {
            return Map.of();
        }

        java.util.Set<UUID> engages = new java.util.HashSet<>(
                historyRepository.instancesAyantUneDecision(ouverts.stream()
                        .map(WorkflowValidationInstance::getId)
                        .filter(Objects::nonNull)
                        .toList()));

        Map<UUID, AvancementCircuit> dossiers = new java.util.LinkedHashMap<>();
        for (WorkflowValidationInstance instance : ouverts) {
            UUID ressource;
            try {
                ressource = UUID.fromString(instance.getResourceId());
            } catch (IllegalArgumentException e) {
                log.warn("Identifiant de ressource inexploitable sur l'instance {}", instance.getId());
                continue;
            }
            dossiers.put(ressource, engages.contains(instance.getId())
                    ? AvancementCircuit.EN_COURS
                    : AvancementCircuit.NON_ENGAGE);
        }
        return dossiers;
    }

    /**
     * Dernière instance de chacune des ressources, en une seule requête.
     *
     * <p>Le tri décroissant est porté par la requête : la première ligne rencontrée pour une
     * ressource est donc la plus récente, et les suivantes — l'historique de ses circuits
     * antérieurs — sont ignorées.</p>
     */
    private Map<UUID, WorkflowValidationInstance> dernieresInstances(List<UUID> resourceIds) {
        Map<String, UUID> parCle = resourceIds.stream()
                .collect(Collectors.toMap(UUID::toString, id -> id, (a, b) -> a));

        Map<UUID, WorkflowValidationInstance> dernieres = new java.util.LinkedHashMap<>();
        for (WorkflowValidationInstance instance :
                validationInstanceRepository.findByResourceIdInOrderByStartedAtDesc(parCle.keySet())) {
            UUID resourceId = parCle.get(instance.getResourceId());
            if (resourceId != null) {
                dernieres.putIfAbsent(resourceId, instance);
            }
        }
        return dernieres;
    }

    /**
     * Traçabilité du circuit d'une ressource : décisions successives, auteurs, commentaires et
     * valeurs saisies. Ces enregistrements existaient sans aucun point d'entrée pour les relire.
     */
    @Transactional(readOnly = true)
    public List<ValidationHistoryDto> getValidationHistory(UUID resourceId) {
        WorkflowValidationInstance instance = findLastValidationInstanceEntity(resourceId);
        if (instance == null) {
            return List.of();
        }
        List<ValidationHistory> decisions =
                historyRepository.findByValidationInstance_IdOrderByDecisionDateAsc(instance.getId());
        Map<String, String> fonctions = fonctionsDesEtapes(decisions);
        return decisions.stream()
                .map(decision -> toHistoryDto(decision, fonctions))
                .toList();
    }

    /**
     * La même traçabilité, page par page : les écrans qui la parcourent feuille par feuille
     * n'ont pas à tout charger pour lire la suite.
     */
    @Transactional(readOnly = true)
    public Page<ValidationHistoryDto> historiqueDesDecisions(UUID resourceId, Pageable pageable) {
        WorkflowValidationInstance instance = findLastValidationInstanceEntity(resourceId);
        if (instance == null) {
            return Page.empty(pageable);
        }
        Page<ValidationHistory> decisions = historyRepository.findByValidationInstance_Id(instance.getId(),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.ASC, "decisionDate"), CHAMPS_TRIABLES_HISTORIQUE));
        Map<String, String> fonctions = fonctionsDesEtapes(decisions.getContent());
        return decisions.map(decision -> toHistoryDto(decision, fonctions));
    }

    /** Les champs sur lesquels le tri de l'historique se laisse demander. */
    private static final Set<String> CHAMPS_TRIABLES_HISTORIQUE =
            Set.of("decisionDate", "stepCode", "stepName", "validatorFullName");

    /**
     * Habilitation exigée par chaque étape traversée, indexée par le code que l'historique a gardé.
     *
     * <p>C'est ce qui permet à un visa de se lire « untel, au titre de responsable qualité ». Le
     * titre est celui que l'étape exige, non celui que la personne détient aujourd'hui : demander
     * à l'annuaire ferait dire à la trace ce qui est vrai maintenant, alors qu'un visa énonce ce
     * qui l'était à sa date.</p>
     *
     * <p>Les étapes sont relues en une fois plutôt qu'une par ligne : l'historique d'un dossier
     * repasse plusieurs fois par les mêmes. Un code qui n'est pas un identifiant d'étape — ou une
     * étape retirée du circuit depuis — n'a simplement pas d'entrée, et le visa s'imprime sans
     * fonction plutôt que de faire échouer la lecture.</p>
     */
    private Map<String, String> fonctionsDesEtapes(List<ValidationHistory> decisions) {
        java.util.Set<Long> identifiants = decisions.stream()
                .map(ValidationHistory::getStepCode)
                .filter(Objects::nonNull)
                .map(code -> {
                    try {
                        return Long.valueOf(code.trim());
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (identifiants.isEmpty()) {
            return Map.of();
        }

        Map<String, String> fonctions = new java.util.HashMap<>();
        for (WorkflowStep etape : stepRepository.findAllById(identifiants)) {
            if (etape.getId() != null && etape.getResponsableRole() != null
                    && !etape.getResponsableRole().isBlank()) {
                fonctions.put(etape.getId().toString(), etape.getResponsableRole().trim());
            }
        }
        return fonctions;
    }

    private ValidationHistoryDto toHistoryDto(ValidationHistory history, Map<String, String> fonctions) {
        List<ValidationHistoryDto.FieldValueDto> valeurs =
                history.getFieldValues() == null ? List.of()
                        : history.getFieldValues().stream()
                                .map(v -> ValidationHistoryDto.FieldValueDto.builder()
                                        .fieldCode(v.getFieldCode())
                                        .fieldName(v.getFieldName())
                                        .fieldLabel(v.getFieldLabel() != null && !v.getFieldLabel().isBlank()
                                                ? v.getFieldLabel() : v.getFieldName())
                                        .value(v.getValue())
                                        .build())
                                .toList();

        return ValidationHistoryDto.builder()
                .id(history.getId())
                .stepCode(history.getStepCode())
                .stepName(history.getStepName())
                .decision(history.getDecision())
                .comments(history.getComments())
                .validatorUserId(history.getValidatorUserId())
                .validatorFullName(history.getValidatorFullName())
                .responsableRole(history.getStepCode() != null
                        ? fonctions.get(history.getStepCode().trim()) : null)
                .decisionDate(history.getDecisionDate())
                .fieldValues(valeurs)
                .build();
    }

    /**
     * Ouvre un circuit de validation sur une ressource.
     *
     * <p>Aucune vérification n'était faite : deux appels successifs créaient deux instances
     * {@code EN_COURS} sur la même ressource, et {@code findTopBy…OrderByStartedAtDesc} en
     * désignait ensuite une arbitrairement — les décisions prises se répartissaient entre deux
     * circuits parallèles, dont un seul remontait au service métier. Le circuit choisi n'était pas
     * davantage contrôlé : un circuit désactivé, dépourvu d'étapes, ou prévu pour un autre type de
     * ressource était accepté sans broncher, la dernière erreur ne se manifestant qu'en violation
     * de contrainte au moment de l'enregistrement.</p>
     *
     * <p>Un appel répété sur le <b>même</b> circuit rend l'instance déjà ouverte plutôt que
     * d'échouer : c'est un rejeu (double clic, reprise Feign), et l'appelant attend légitimement
     * l'état courant. Un appel désignant un <b>autre</b> circuit est en revanche refusé — basculer
     * un dossier d'un circuit à l'autre en cours de route n'est jamais un effet voulu de cette
     * opération.</p>
     */
    @Transactional
    public WorkflowInstanceDto initiateWorkflow(UUID resourceId, String resourceType, UUID workflowId) {
        return initiateWorkflow(resourceId, resourceType, workflowId, null);
    }

    /**
     * Ouvre un circuit en désignant d'emblée la personne à qui le dossier est confié.
     *
     * <p>Certains dossiers naissent avec leur titulaire : un plan d'action a un responsable dès sa
     * rédaction, et c'est lui — non « un agent » — qui doit le traiter. La non-conformité, elle,
     * n'en a pas à la soumission : le sien est nommé plus tard, à l'imputation, par un champ
     * d'étape. Les deux chemins mènent au même {@code titulaireId}.</p>
     *
     * <p>Le <b>créateur</b>, lui, n'est pas un paramètre : c'est l'appelant. Un circuit s'ouvre dans
     * la requête de celui qui enregistre le dossier, et le laisser transmettre par le module aurait
     * permis de désigner quelqu'un d'autre — ce que rien ne justifie et que rien n'aurait vérifié.
     * Il est inscrit une fois, jamais réécrit, et les transitions habilitées {@code @CREATEUR} s'y
     * réfèrent.</p>
     */
    @Transactional
    public WorkflowInstanceDto initiateWorkflow(UUID resourceId, String resourceType, UUID workflowId,
                                                String titulaireId) {
        return initiateWorkflow(resourceId, resourceType, workflowId, titulaireId, null);
    }

    /**
     * Ouvre un circuit en inscrivant la référence lisible du dossier.
     *
     * <p>« NC-2026-014 », « PRO-01 » : c'est le module qui la connaît, et c'est elle que les
     * courriels d'étape citent — le moteur, lui, ne détient que l'UUID, et les gabarits annonçaient
     * un numéro vide. Absente, rien ne casse : les courriels repartent comme avant, sans
     * référence.</p>
     */
    @Transactional
    public WorkflowInstanceDto initiateWorkflow(UUID resourceId, String resourceType, UUID workflowId,
                                                String titulaireId, String reference) {
        return initiateWorkflow(resourceId, resourceType, workflowId, titulaireId, reference, null);
    }

    /**
     * Ouvre un circuit sur un dossier qui concerne une autre structure que celle du déclarant.
     *
     * <p>C'est le cas d'une non-conformité relevée par un audit : l'auditeur la déclare, mais elle
     * vise le processus audité, et c'est son pilote qui doit l'analyser. Ouverte dans la structure
     * de l'auditeur, elle partait chez le pilote de celle-ci — qui n'avait rien à en faire — et le
     * pilote concerné n'en apprenait rien.</p>
     *
     * <p>Seule la structure <b>où se trouve</b> le dossier est désignée. La structure émettrice
     * reste celle du déclarant : c'est à elle qu'on rend compte de la clôture. Désigner ici n'ouvre
     * rien de plus qu'une étape d'orientation, qui déplace déjà un dossier vers la structure
     * choisie.</p>
     *
     * @param structureId la structure concernée ; absente, celle du déclarant, comme avant
     */
    @Transactional
    public WorkflowInstanceDto initiateWorkflow(UUID resourceId, String resourceType, UUID workflowId,
                                                String titulaireId, String reference, String structureId) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException(
                        "Circuit de validation introuvable.", HttpStatus.NOT_FOUND));

        verifierCircuitOuvrable(workflow, resourceType);

        WorkflowValidationInstance enCours = validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(resourceId.toString(), ValidationStatus.EN_COURS)
                .orElse(null);
        if (enCours != null) {
            if (workflow.getId().toString().equals(enCours.getWorkflowCode())) {
                return toInstanceDto(enCours);
            }
            throw new BusinessException(
                    "Un circuit de validation est déjà en cours sur cette ressource. "
                            + "Terminez-le avant d'en ouvrir un autre.",
                    HttpStatus.CONFLICT);
        }

        // La structure du déclarant, capturée pendant que la requête est encore la sienne : les
        // notifications partent plus tard, d'un fil asynchrone où plus aucun jeton ne dit d'où
        // venait le dossier. Le jeton d'abord, user-service à défaut — le royaume Keycloak ne
        // mappe pas l'attribut structure en claim.
        String structureDuDeclarant = structureUtilisateurService.structureDeLUtilisateurCourant();

        WorkflowValidationInstance instance = WorkflowValidationInstance.builder()
                .resourceId(resourceId.toString())
                .resourceType(resourceType)
                .status(ValidationStatus.EN_COURS)
                .startedAt(LocalDateTime.now())
                .titulaireId(titulaireId == null || titulaireId.isBlank() ? null : titulaireId.trim())
                // Le créateur est celui qui ouvre le dossier, donc l'appelant : c'est dans sa requête
                // que le module ouvre le circuit, au moment où il enregistre sa déclaration, son
                // dépôt ou sa demande. Inscrit ici une fois pour toutes — aucune étape ne le
                // réécrira, à la différence du titulaire.
                .createurId(SecurityUtils.getCurrentUserId())
                // Où le dossier se trouve : une étape d'orientation le déplacera.
                .structureId(structureId == null || structureId.isBlank() ? structureDuDeclarant : structureId.trim())
                // D'où il part : rien ne déplace celle-ci, et c'est à elle qu'on rendra compte de
                // la clôture, longtemps après que le dossier aura changé de mains.
                .structureEmettriceId(structureDuDeclarant)
                .referenceLisible(referenceNettoyee(reference))
                .build();

        WorkflowValidationInstance saved = this.initialiser(instance, workflow.getId().toString());
        return toInstanceDto(saved);
    }

    /** Référence bornée à sa colonne : une valeur trop longue tronquée vaut mieux qu'une ouverture refusée. */
    private String referenceNettoyee(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        String nettoyee = reference.trim();
        return nettoyee.length() > 100 ? nettoyee.substring(0, 100) : nettoyee;
    }

    /** Refuse d'ouvrir un circuit désactivé, vide, ou prévu pour un autre type de ressource. */
    private void verifierCircuitOuvrable(Workflow workflow, String resourceType) {
        if (!workflow.isActif()) {
            throw new BusinessException(
                    "Le circuit « " + workflow.getNom() + " » est désactivé et ne peut plus être ouvert "
                            + "sur de nouveaux dossiers.",
                    HttpStatus.CONFLICT);
        }
        if (workflow.getSteps() == null || workflow.getSteps().isEmpty()) {
            throw new BusinessException(
                    "Le circuit « " + workflow.getNom() + " » ne comporte aucune étape : "
                            + "il n'y a pas d'état initial où placer le dossier.",
                    HttpStatus.CONFLICT);
        }
        if (resourceType != null && workflow.getResourceType() != null
                && !workflow.getResourceType().equalsIgnoreCase(resourceType)) {
            throw new BusinessException(
                    "Le circuit « " + workflow.getNom() + " » s'applique aux ressources de type "
                            + workflow.getResourceType() + ", pas " + resourceType + ".",
                    HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Un service soumet un dossier <b>au nom de son créateur</b>, quand celui-ci n'est plus là pour
     * le faire dans sa propre requête — la reprise de fond des écarts d'audit.
     *
     * <p>L'identité du décideur reste celle du jeton (voir le contrôleur) : ce point d'entrée ne
     * l'emprunte que dans un cas étroit, vérifié ici et non chez l'appelant.</p>
     * <ul>
     *   <li>la personne désignée est bien le créateur inscrit à l'ouverture du circuit ;</li>
     *   <li>l'étape courante est réservée à ce créateur ({@code @CREATEUR}) : aucune autre décision,
     *       ni d'un pilote ni d'un valideur, ne se prend ainsi ;</li>
     *   <li>seule l'approbation — la soumission — est jouée.</li>
     * </ul>
     * <p>Le créateur n'y reçoit aucun droit de plus que les siens : l'identité déléguée ne porte
     * aucune permission, et l'historique dit que la soumission vient de la reprise.</p>
     */
    @Transactional(readOnly = true)
    public void soumettrePourLeCreateur(UUID resourceId, String createurId, WorkflowValidationRequestDto request) {
        WorkflowValidationInstance instance = validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(resourceId.toString(), ValidationStatus.EN_COURS)
                .orElseThrow(() -> new BusinessException(
                        "Aucun circuit de validation en cours pour cette ressource.", HttpStatus.NOT_FOUND));
        if (createurId == null || !createurId.strip().equals(instance.getCreateurId())) {
            throw new BusinessException("Seul le créateur du dossier peut le soumettre, et la personne désignée"
                    + " ne l'est pas.", HttpStatus.FORBIDDEN);
        }
        WorkflowTransition action = resoudreLAction(instance, StepDecision.APPROUVE);
        String habilitation = action.getRequiredRole() != null && !action.getRequiredRole().isBlank()
                ? action.getRequiredRole()
                : action.getFromStep() == null ? null : action.getFromStep().getResponsableRole();
        if (habilitation == null || !com.qualiapproche.common.utils.RolesPlateforme.HABILITATION_CREATEUR
                .equalsIgnoreCase(habilitation.strip())) {
            throw new BusinessException("Le dossier n'est plus à l'étape de son créateur : il ne se soumet pas"
                    + " en son nom.", HttpStatus.CONFLICT);
        }
        WorkflowValidationRequestDto soumission = request != null ? request : new WorkflowValidationRequestDto();
        if (soumission.getComments() == null || soumission.getComments().isBlank()) {
            soumission.setComments("Soumise au nom de son auteur par la reprise automatique des écarts d'audit.");
        }
        com.qualiapproche.common.utils.IdentiteDeleguee.pour(instance.getCreateurId(), null, null, () -> {
            self().processStepDecision(resourceId, soumission, StepDecision.APPROUVE, null);
            return null;
        });
    }

    @Transactional
    public void validateStep(UUID resourceId, WorkflowValidationRequestDto request) {
        processStepDecision(resourceId, request, StepDecision.APPROUVE);
    }

    @Transactional
    public void rejectStep(UUID resourceId, WorkflowValidationRequestDto request) {
        processStepDecision(resourceId, request, StepDecision.REJETE);
    }

    @Transactional
    public void clotureStep(UUID resourceId, WorkflowValidationRequestDto request) {
        processStepDecision(resourceId, request, StepDecision.CLOTURE);
    }

    /**
     * Prend la même décision sur plusieurs dossiers, chacun jugé pour lui-même.
     *
     * <p>Le traitement groupé qui existait côté écran poussait la même charge utile sur toute une
     * sélection, en supposant qu'elle passerait partout. Or le moteur juge dossier par dossier :
     * l'appelant peut être habilité sur les uns et pas sur les autres, et un dossier peut avoir
     * changé d'étape depuis l'affichage de la liste. Chaque décision est donc tentée séparément, et
     * le compte rendu dit ce qui est passé et ce qui ne l'est pas.</p>
     *
     * <p><b>Une transaction par dossier</b>, et non une pour l'ensemble : un refus sur le dernier
     * annulerait sinon toutes les décisions valides qui le précèdent. C'est la raison du passage
     * par {@code self}, le proxy Spring — un appel direct d'une méthode à l'autre ne franchit
     * aucune frontière transactionnelle.</p>
     *
     * <p>Toutes les décisions du lot portent le même identifiant : l'historique dit alors qu'une
     * décision a été prise dans le cadre d'un traitement en masse, ce qui n'est pas indifférent à
     * qui relit le dossier.</p>
     */
    public List<ResultatDecisionDto> deciderEnLot(
            List<UUID> resourceIds, StepDecision decision, WorkflowValidationRequestDto request) {

        if (resourceIds == null || resourceIds.isEmpty()) {
            return List.of();
        }
        if (resourceIds.size() > TAILLE_LOT_MAX) {
            throw new BusinessException(
                    "Trop de dossiers en une fois (" + resourceIds.size() + "). "
                            + "Le maximum est de " + TAILLE_LOT_MAX + ".",
                    HttpStatus.BAD_REQUEST);
        }

        String lotId = UUID.randomUUID().toString();
        List<ResultatDecisionDto> resultats = new java.util.ArrayList<>();

        for (UUID resourceId : resourceIds.stream().filter(Objects::nonNull).distinct().toList()) {
            try {
                self().processStepDecision(resourceId, request, decision, lotId);
                resultats.add(ResultatDecisionDto.builder()
                        .resourceId(resourceId).aboutie(true).build());
            } catch (BusinessException e) {
                // Refus métier : c'est une issue normale d'un traitement groupé, pas une panne.
                resultats.add(ResultatDecisionDto.builder()
                        .resourceId(resourceId).aboutie(false).motif(e.getMessage()).build());
            } catch (Exception e) {
                log.error("Décision groupée : échec inattendu sur le dossier {}", resourceId, e);
                resultats.add(ResultatDecisionDto.builder()
                        .resourceId(resourceId).aboutie(false)
                        .motif("Une erreur inattendue a empêché cette décision.").build());
            }
        }

        long abouties = resultats.stream().filter(
                ResultatDecisionDto::isAboutie).count();
        log.info("Décision groupée {} : {} aboutie(s) sur {}", lotId, abouties, resultats.size());
        return resultats;
    }

    /**
     * Faits connus de la plateforme, à proposer dans l'éditeur de circuits.
     *
     * <p>Le moteur ne peut pas tenir la liste des faits métier : il ignore ce qu'est un plan
     * d'action ou une mesure d'efficacité, et c'est précisément ce qui permet à un circuit
     * d'exprimer une condition sans rien connaître du module qui la remplit. La liste est donc
     * <b>observée</b>, non décrétée : ce que des transitions exigent déjà, plus ce que des dossiers
     * portent déjà. L'éditeur reste ouvert à un fait inédit — sans quoi le premier usage d'un
     * nouveau fait serait impossible à déclarer.</p>
     */
    @Transactional(readOnly = true)
    public java.util.List<String> faitsConnus() {
        java.util.Set<String> faits = new java.util.TreeSet<>();

        transitionRepository.faitsExiges().stream()
                .map(WorkflowMapper::normaliserFait)
                .filter(java.util.Objects::nonNull)
                .forEach(faits::add);

        validationInstanceRepository.faitsDeclares().stream()
                .map(FaitsDuDossier::lire)
                .forEach(faits::addAll);

        return java.util.List.copyOf(faits);
    }

    /**
     * Redésigne le titulaire d'un dossier en cours.
     *
     * <p>Le titulaire est ordinairement nommé par une étape qui déclare un {@code champTitulaire}.
     * Certains circuits permettent de le changer en cours de route — un pilote qui confie l'action à
     * quelqu'un d'autre après en avoir constaté la réalisation — sans que cela passe par une
     * décision. Sans ce point d'entrée, le module métier changeait le responsable de son côté et le
     * moteur continuait de réserver l'étape à l'ancien : l'un croyait avoir transféré la
     * responsabilité, l'autre l'ouvrait toujours à celui qui ne l'avait plus.</p>
     */
    @Transactional
    public void designerTitulaire(UUID resourceId, String titulaireId) {
        WorkflowValidationInstance instance = validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(resourceId.toString(), ValidationStatus.EN_COURS)
                .orElseThrow(() -> new BusinessException(
                        "Aucun circuit en cours pour ce dossier : personne n'y est titulaire.",
                        HttpStatus.NOT_FOUND));

        String ancien = instance.getTitulaireId();
        instance.setTitulaireId(titulaireId == null || titulaireId.isBlank() ? null : titulaireId.trim());
        validationInstanceRepository.save(instance);
        log.info("Dossier {} : titulaire changé de {} à {}.", resourceId, ancien, instance.getTitulaireId());
    }

    /**
     * Déclare, remplace ou retire un fait établi sur un dossier.
     *
     * <p>C'est le module métier qui sait quand la condition devient vraie — tous les plans d'action
     * soldés, l'efficacité mesurée — et lui seul. Il le déclare ici ; le circuit peut alors
     * l'exiger sans rien connaître de la règle. Le fait est retiré quand la condition cesse d'être
     * vraie : un plan rouvert doit refermer la porte que sa clôture avait ouverte.</p>
     *
     * <p>Les faits arrivent par le courtier ({@code OrdresDesModules}), qui peut livrer dans le
     * désordre : une déclaration est ignorée si une déclaration plus récente du même fait a déjà
     * été appliquée. Sans date, elle s'applique telle quelle.</p>
     *
     * @param etabli    vrai pour inscrire le fait, faux pour le retirer
     * @param declareLe l'instant de la déclaration chez le module, qui fait foi pour l'ordre
     */
    @Transactional
    public void declarerFait(UUID resourceId, String fait, boolean etabli, java.time.Instant declareLe) {
        if (fait == null || fait.isBlank()) {
            return;
        }
        WorkflowValidationInstance instance = validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(resourceId.toString(), ValidationStatus.EN_COURS)
                .orElse(null);
        if (instance == null) {
            // Aucun circuit en cours : il n'y a pas de dossier à qualifier. Ce n'est pas une erreur
            // — le module peut suivre des dossiers que le moteur ne pilote pas.
            log.debug("Fait « {} » ignoré : aucun circuit en cours pour la ressource {}.", fait, resourceId);
            return;
        }

        String cle = fait.trim().toUpperCase();
        java.util.Map<String, Long> horodatages = FaitsDuDossier.lireHorodatages(instance.getFaitsDeclaresLe());
        if (declareLe != null) {
            Long dejaApplique = horodatages.get(cle);
            if (dejaApplique != null && dejaApplique > declareLe.toEpochMilli()) {
                log.info("Dossier {} : déclaration du fait « {} » ignorée, une plus récente est déjà appliquée.",
                        resourceId, fait);
                return;
            }
            // Daté même s'il ne change rien : c'est ce qui écarte une déclaration plus ancienne
            // qui arriverait après.
            horodatages.put(cle, declareLe.toEpochMilli());
            instance.setFaitsDeclaresLe(FaitsDuDossier.ecrireHorodatages(horodatages));
        }

        java.util.Set<String> faits = new java.util.LinkedHashSet<>(
                FaitsDuDossier.lire(instance.getFaits()));
        boolean modifie = etabli ? faits.add(cle) : faits.remove(cle);
        if (!modifie) {
            if (declareLe != null) {
                validationInstanceRepository.save(instance);
            }
            return;
        }

        instance.setFaits(FaitsDuDossier.ecrire(faits));
        validationInstanceRepository.save(instance);
        log.info("Dossier {} : fait « {} » {}", resourceId, fait, etabli ? "établi" : "retiré");
        if (etabli) {
            franchirCeQueLeFaitOuvre(instance, cle);
        }
    }

    /**
     * Franchit la transition automatique que ce fait attendait à l'étape courante, s'il y en a une.
     *
     * <p>Appelé quand le fait <b>devient</b> vrai, et seulement là. Deux transitions automatiques sur
     * le même fait, ou une saisie obligatoire que personne n'a faite, laissent la main : le moteur ne
     * choisit pas et n'invente pas, l'étape se décide alors comme les autres.</p>
     */
    private void franchirCeQueLeFaitOuvre(WorkflowValidationInstance instance, String fait) {
        Long etape = identifiantNumerique(instance.getEtatCode());
        if (etape == null) {
            return;
        }
        List<WorkflowTransition> ouvertes =
                transitionRepository.findByFromStepIdAndAutomatiqueTrueAndConditionRequise(etape, fait);
        if (ouvertes.size() != 1) {
            if (ouvertes.size() > 1) {
                log.warn("Dossier {} : {} transitions automatiques attendent « {} », aucune n'est franchie.",
                        instance.getResourceId(), ouvertes.size(), fait);
            }
            return;
        }
        WorkflowTransition ouverte = ouvertes.get(0);
        try {
            verifierChampsRequis(instance, null, ouverte.getDecision(), ouverte.getCode());
        } catch (BusinessException e) {
            log.warn("Dossier {} : « {} » n'est pas franchie d'elle-même : {}", instance.getResourceId(),
                    ouverte.getLabel(), e.getMessage());
            return;
        }
        String motif = ouverte.getConditionLibelle() == null || ouverte.getConditionLibelle().isBlank()
                ? fait : ouverte.getConditionLibelle();
        franchirAutomatiquement(instance.getId(), ouverte.getId().toString(), "Passage automatique : " + motif + ".");
    }

    @Transactional
    public void executeDynamicTransition(UUID resourceId, String transitionCode, WorkflowValidationRequestDto request) {
        WorkflowValidationInstance instance = validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(resourceId.toString(), ValidationStatus.EN_COURS)
                .orElseThrow(() -> new BusinessException(
                        "Aucun circuit de validation en cours pour cette ressource.",
                        HttpStatus.NOT_FOUND));

        verifierEtapeAttendue(instance, request);
        WorkflowTransition action = transitionDeCode(transitionCode);
        verifierChampsRequis(instance, request,
                action != null ? action.getDecision() : null,
                action != null ? action.getCode() : null);

        String comments = request != null ? request.getComments() : null;

        // Perform transition using abstract service directly with the transition code
        WorkflowValidationInstance updatedInstance = this.executerTransition(instance.getId(), transitionCode, comments);

        attachHistoryFields(updatedInstance, request);
    }

    private void processStepDecision(UUID resourceId, WorkflowValidationRequestDto request,
                                     StepDecision decision) {
        processStepDecision(resourceId, request, decision, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void processStepDecision(UUID resourceId, WorkflowValidationRequestDto request,
                                    StepDecision decision, String lotId) {
        WorkflowValidationInstance instance = validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(resourceId.toString(), ValidationStatus.EN_COURS)
                .orElseThrow(() -> new BusinessException(
                        "Aucun circuit de validation en cours pour cette ressource.",
                        HttpStatus.NOT_FOUND));

        verifierEtapeAttendue(instance, request);

        // L'action est résolue avant toute vérification : c'est elle, et non la seule nature de la
        // décision, qui dit quels champs sont attendus dès lors qu'une étape en offre plusieurs.
        WorkflowTransition action = resoudreLAction(instance, decision);
        verifierChampsRequis(instance, request, decision, action.getCode());

        String comments = request != null ? request.getComments() : null;

        WorkflowValidationInstance updatedInstance =
                this.executerTransition(instance.getId(), action.getId().toString(), comments, lotId);

        attachHistoryFields(updatedInstance, request);
    }

    /**
     * Rejette une décision prise depuis un écran périmé — et, du même coup, le second envoi d'un
     * double clic : la première demande a déjà changé l'étape courante, la seconde ne correspond
     * donc plus à l'étape attendue.
     *
     * <p>Le contrôle ne s'applique que si l'appelant transmet {@code expectedStateCode}. Les
     * franchissements concurrents qui passeraient malgré tout restent arbitrés par le verrouillage
     * optimiste de l'instance ({@code @Version}), qui répond également en 409.</p>
     */
    private void verifierEtapeAttendue(WorkflowValidationInstance instance, WorkflowValidationRequestDto request) {
        String attendu = request != null ? request.getExpectedStateCode() : null;
        if (attendu == null || attendu.isBlank()) {
            return;
        }
        if (!attendu.equals(instance.getEtatCode())) {
            throw new BusinessException(
                    "Ce dossier a changé d'étape entre-temps. Rechargez-le avant de décider à nouveau.",
                    HttpStatus.CONFLICT);
        }
    }

    /**
     * Contrôle que tous les champs obligatoires de l'étape courante sont renseignés.
     *
     * <p>La vérification n'existait que sur les champs effectivement transmis, et intervenait après
     * le franchissement : un champ requis simplement omis passait sans erreur, et la transition
     * était déjà jouée quand la validation échouait. Elle a donc lieu ici, avant toute exécution.</p>
     *
     * <p>Seuls sont exigés les champs que la décision prise réclame : un champ propre au rejet ne
     * saurait bloquer une approbation.</p>
     */
    private void verifierChampsRequis(WorkflowValidationInstance instance, WorkflowValidationRequestDto request,
                                      StepDecision decisionPrise, String actionPrise) {
        Long stepId = identifiantNumerique(instance.getEtatCode());
        if (stepId == null) {
            return; // état terminal : aucune saisie attendue
        }

        List<WorkflowStepField> requis = stepFieldRepository.findByStepIdAndIsRequiredTrue(stepId).stream()
                .filter(field -> concerneLaDecision(field, decisionPrise, actionPrise))
                .toList();
        if (requis.isEmpty()) {
            return;
        }

        Map<Long, String> saisis = request != null && request.getFields() != null
                ? request.getFields() : Map.of();

        List<String> manquants = requis.stream()
                .filter(field -> {
                    String valeur = saisis.get(field.getId());
                    return valeur == null || valeur.isBlank();
                })
                .map(WorkflowStepField::getFieldLabel)
                .toList();

        if (!manquants.isEmpty()) {
            throw new BusinessException(
                    "Champ(s) obligatoire(s) non renseigné(s) : " + String.join(", ", manquants) + ".",
                    HttpStatus.BAD_REQUEST);
        }
    }

    /** Transition désignée par son code d'exécution, ou {@code null} si elle est inconnue. */
    private WorkflowTransition transitionDeCode(String transitionCode) {
        Long id = identifiantNumerique(transitionCode);
        if (id == null) {
            return null;
        }
        return transitionRepository.findById(id).orElse(null);
    }

    /**
     * Le champ se rapporte-t-il à la décision prise ?
     *
     * <p>Un champ sans portée vaut pour toutes les décisions. Une décision inconnue de l'appelant
     * — franchissement par code de transition, où la décision n'est pas donnée — ne restreint
     * rien : mieux vaut demander un champ de trop que d'en laisser passer un requis.</p>
     */
    private boolean concerneLaDecision(WorkflowStepField field, StepDecision decisionPrise, String actionPrise) {
        // Portée la plus étroite d'abord : un champ qui nomme une action ne regarde qu'elle, quelle
        // que soit la nature de la décision — deux actions d'une même étape peuvent l'une et l'autre
        // approuver sans rien attendre de la même saisie.
        if (field.getActionCode() != null && !field.getActionCode().isBlank()) {
            return actionPrise == null || field.getActionCode().equalsIgnoreCase(actionPrise);
        }
        return field.getDecision() == null || decisionPrise == null || field.getDecision() == decisionPrise;
    }

    /**
     * Traduit une décision métier (APPROUVE / REJETE) en code de transition compris par le moteur.
     *
     * <p>Le moteur identifie une transition par son identifiant en base
     * (cf. {@code WorkflowEngineDAOAdapter}), alors que ce service raisonnait en
     * {@code decision.name()} : {@code getTransitionByCode} ne trouvait jamais de correspondance
     * et {@code /validate} comme {@code /reject} échouaient systématiquement sur
     * « La transition APPROUVE est inconnue ». La décision est donc résolue ici en transition
     * réelle, à partir de l'étape courante de l'instance.</p>
     */
    private WorkflowTransition resoudreLAction(WorkflowValidationInstance instance, StepDecision decision) {
        // Les états terminaux synthétiques (TERMINATED_*) ne portent pas d'étape : plus rien à décider.
        Long stepId = identifiantNumerique(instance.getEtatCode());
        if (stepId == null) {
            throw new BusinessException(
                    "Le circuit de validation de cette ressource est terminé : aucune décision n'est possible.",
                    HttpStatus.CONFLICT);
        }

        List<WorkflowTransition> candidates = transitionRepository.findByFromStepIdAndDecision(stepId, decision);
        if (candidates.isEmpty()) {
            throw new BusinessException(
                    "L'action « " + decision.name() + " » n'est pas prévue à l'étape courante de ce circuit.",
                    HttpStatus.CONFLICT);
        }
        if (candidates.size() > 1) {
            // Une étape peut offrir plusieurs actions de même nature — valider, ou valider en
            // demandant un complément. Elles ne mènent pas au même endroit : en choisir une au nom
            // de l'utilisateur ferait prendre au dossier une route que personne n'a décidée.
            String noms = candidates.stream()
                    .map(t -> t.getLabel() != null ? t.getLabel() : t.getCode())
                    .collect(Collectors.joining(", "));
            throw new BusinessException(
                    "Cette étape offre plusieurs actions de cette nature (" + noms + ") : nommez "
                            + "celle que vous prenez plutôt que sa seule nature.",
                    HttpStatus.CONFLICT);
        }
        return candidates.get(0);
    }

    private void attachHistoryFields(WorkflowValidationInstance updatedInstance, WorkflowValidationRequestDto request) {
        // Fields can be attached to history inside an event listener, or here.
        // For now, attach here if provided.
        // Needs a slight refactor to attach values to the latest history entry properly
        if (request != null && request.getFields() != null) {
            // Find latest history for this instance
            ValidationHistory lastHistory = historyRepository.findTopByValidationInstanceOrderByDecisionDateDesc(updatedInstance)
                .orElse(null);

            if (lastHistory != null) {
                for (Map.Entry<Long, String> entry : request.getFields().entrySet()) {
                    WorkflowStepField field = stepFieldRepository.findById(entry.getKey())
                            .orElseThrow(() -> new BusinessException(
                                    "Le champ de saisie " + entry.getKey() + " n'existe pas.",
                                    HttpStatus.BAD_REQUEST));

                    if (field.isRequired() && (entry.getValue() == null || entry.getValue().trim().isEmpty())) {
                        throw new BusinessException(
                                "Le champ « " + field.getFieldLabel() + " » est requis.",
                                HttpStatus.BAD_REQUEST);
                    }

                    WorkflowFieldValue fieldValue = WorkflowFieldValue.builder()
                            .history(lastHistory)
                            .fieldCode(field.getId().toString())
                            .fieldName(field.getFieldName())
                            // Recopié, non relu : un champ retiré du circuit laisserait sinon ses
                            // valeurs sans intitulé lisible.
                            .fieldLabel(field.getFieldLabel())
                            .value(entry.getValue())
                            .build();
                    fieldValueRepository.save(fieldValue);

                    designerTitulaire(updatedInstance, field, entry.getValue());
                    designerStructure(updatedInstance, field, entry.getValue());
                }
            }
        }
    }

    /**
     * Inscrit sur le dossier la personne que cette saisie désigne, si l'étape le prévoit.
     *
     * <p>Une étape d'imputation ne fait pas qu'avancer le dossier : elle en nomme le titulaire. Le
     * champ qui porte cette désignation est déclaré par l'étape ({@code champTitulaire}) — le moteur
     * n'a pas à connaître le nom métier employé par le module, {@code userImputId} pour les
     * non-conformités.</p>
     *
     * <p>C'est ce qui permet aux étapes suivantes d'être réservées à cette personne plutôt qu'à un
     * rôle : un rôle « agent imputé » aurait ouvert le traitement de <b>tout</b> dossier à
     * <b>tout</b> agent imputable.</p>
     */
    private void designerTitulaire(WorkflowValidationInstance instance, WorkflowStepField field, String valeur) {
        WorkflowStep etape = field.getStep();
        if (etape == null || etape.getChampTitulaire() == null
                || !etape.getChampTitulaire().equals(field.getFieldName())) {
            return;
        }
        if (valeur == null || valeur.isBlank()) {
            return;
        }

        instance.setTitulaireId(valeur.trim());
        validationInstanceRepository.save(instance);
        log.info("Dossier {} confié à {}", instance.getResourceId(), valeur.trim());
    }

    /**
     * Déplace le dossier vers la structure que cette saisie désigne, si l'étape en désigne une.
     *
     * <p>Le champ est reconnu à sa source de choix — la liste des structures du référentiel —
     * comme le titulaire l'est au {@code champTitulaire} : le moteur n'a pas à connaître le nom
     * métier du champ. C'est cette structure qui borne ensuite les notifications d'étape : sans
     * elle, les courriels du transfert partaient vers les porteurs du rôle de <b>toutes</b> les
     * structures, et non de celle que la décision vient de désigner.</p>
     *
     * <p>Un champ vide n'est pas un transfert vers nulle part : le dossier reste où il est —
     * dans la structure de son déclarant, ou celle du dernier transfert.</p>
     */
    private void designerStructure(WorkflowValidationInstance instance, WorkflowStepField field, String valeur) {
        if (!SourceDeChoix.STRUCTURES.getCle().equals(field.getOptions())) {
            return;
        }
        if (valeur == null || valeur.isBlank() || valeur.trim().equals(instance.getStructureId())) {
            return;
        }

        instance.setStructureId(valeur.trim());
        validationInstanceRepository.save(instance);
        log.info("Dossier {} confié à la structure {}", instance.getResourceId(), valeur.trim());
    }
}
