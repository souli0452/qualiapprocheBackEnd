package com.qualiapproche.workflow.config;

import com.qualiapproche.common.utils.RolesPlateforme;
import com.qualiapproche.common.plan.AbstractActionDeTraitement;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.workflow.model.DestinataireCourriel;
import com.qualiapproche.workflow.model.SeveriteAction;
import com.qualiapproche.workflow.model.SourceDeChoix;
import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowStepField;
import com.qualiapproche.workflow.model.FieldType;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.repository.WorkflowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.core.annotation.Order;

/**
 * Circuits livrés d'origine, semés sur une base qui n'en a encore aucun pour le type concerné.
 *
 * <p>Chaque transition porte son icône et sa couleur de bouton. La couleur y traduit l'effet sur
 * le dossier, non la seule décision : {@code INFO} pour un pas en avant (soumettre, transmettre),
 * {@code SUCCESS} pour un aboutissement (approuver, clôturer), {@code WARN} pour un renvoi en
 * correction dont le dossier se relève, {@code DANGER} pour un refus ferme. Sans quoi « Retourner
 * au rédacteur » et « Refuser la demande » — deux {@code REJETE} — s'afficheraient à l'identique,
 * alors que l'une invite à corriger et l'autre arrête le dossier.</p>
 *
 * <p>Les circuits déjà en base ne sont pas repris : ils n'ont ni icône ni couleur et s'affichent
 * avec les valeurs déduites de la décision ({@link StepDecision#getIconeParDefaut()}).</p>
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
@Order(10) // avant WorkflowStepCodeInitializer, qui complète les codes
public class WorkflowDataInitializer implements CommandLineRunner {

    /**
     * Nom du champ portant le document justificatif d'un rejet. Repris tel quel par
     * amelioration-service pour alimenter le {@code docRejet} de la non-conformité : c'est le nom,
     * et non l'identifiant d'étape, qui fait le lien entre le circuit et le module métier.
     */
    static final String CHAMP_DOCUMENT_REJET = "docRejet";

    /**
     * Champ par lequel l'imputation nomme la personne qui traitera le dossier.
     *
     * <p>« Agent imputé » n'est pas un rôle : c'est quelqu'un, sur ce dossier-là. Sa valeur devient
     * le titulaire de l'instance, et c'est à lui — non à un rôle — que l'étape de traitement est
     * réservée.</p>
     */
    static final String CHAMP_AGENT_IMPUTE = "userImputId";

    /** Nom métier, côté plan d'action, de la personne qui répond du plan. */
    static final String CHAMP_RESPONSABLE_PLAN = "responsableId";

    /** Ce que le responsable qualité a observé, confronté au critère d'efficacité fixé au départ. */
    static final String CHAMP_CONSTAT_EFFICACITE = "constatEfficacite";

    /**
     * Cause que le responsable a identifiée en menant son action.
     *
     * <p>Avec {@link #CHAMP_SOLUTIONS_RETENUES}, c'est le <b>compte rendu</b> de l'action : ce que
     * le pilote constate ensuite, et ce sur quoi le responsable qualité juge de l'efficacité.
     * Recueilli par un écran puis enregistré par un appel séparé, il se perdait chaque fois que la
     * décision partait la première — l'action changeait d'étape, et le compte rendu arrivait sur un
     * plan qui n'était plus en cours de réalisation. Porté par l'étape, il voyage avec la décision
     * qu'il justifie, et l'historique du moteur en garde la trace.</p>
     */
    static final String CHAMP_CAUSES_IDENTIFIEES = "causeIdentifiees";

    /** Ce que le responsable a mis en œuvre pour remédier à la cause qu'il a identifiée. */
    static final String CHAMP_SOLUTIONS_RETENUES = "solutionRetenues";

    /**
     * Fait exigé pour valider le traitement : chaque action corrective a un responsable.
     *
     * <p>Le nom doit valoir exactement celui que déclare amelioration-service. L'agent imputé peut
     * désigner le responsable en écrivant l'action, le pilote peut le désigner ou le corriger à la
     * validation — mais une action sans responsable ne serait confiée à personne, et le dossier
     * attendrait le solde d'une action que nul n'a commencée.</p>
     */
    static final String FAIT_PLANS_ACTION_AFFECTES = "PLANS_ACTION_AFFECTES";

    /**
     * Fait exigé pour clore une non-conformité : toutes ses actions correctives sont soldées.
     *
     * <p>Le moteur ne sait pas ce qu'est une action corrective. Il sait que le dossier porte ou non
     * ce fait, qu'amelioration-service inscrit quand la dernière est reconnue efficace et retire dès
     * qu'une rouvre. Clore un dossier dont les actions ne sont pas menées, c'est clore une
     * non-conformité qui n'est pas corrigée — la seule chose qu'un système qualité ne doit pas
     * permettre.</p>
     */
    static final String FAIT_PLANS_ACTION_SOLDES = "PLANS_ACTION_SOLDES";

    /**
     * Fait exigé pour soumettre le traitement : le dossier porte au moins une action, et chacune est
     * complète.
     *
     * <p>La personne imputée propose le plan ; son supérieur ne peut se prononcer que sur un plan
     * entier — numéro, cause (sauf en correction), solution retenue, action proposée, échéance et
     * critère d'efficacité. Sans cette condition, le pilote validait une intention, et découvrait à
     * la mise en œuvre que l'action n'avait ni échéance ni critère auquel la confronter.</p>
     */
    static final String FAIT_PLANS_ACTION_COMPLETS = "PLANS_ACTION_COMPLETS";

    /**
     * Habilitation réservant une transition au titulaire du dossier.
     *
     * <p>Reconnue par {@code WorkflowConditionAdapter}. Le préfixe la distingue d'un nom de rôle,
     * qu'aucun ne peut porter.</p>
     */
    static final String HABILITATION_TITULAIRE = RolesPlateforme.HABILITATION_TITULAIRE;

    /** Habilitation réservant une étape à celui qui a ouvert le dossier. */
    static final String HABILITATION_CREATEUR = RolesPlateforme.HABILITATION_CREATEUR;

    /**
     * Champs désignant la structure à qui la non-conformité est confiée.
     *
     * <p>Le passage d'une structure à une autre s'écrivait par une mise à jour ordinaire du
     * dossier : n'importe quel enregistrement pouvait le changer, sans auteur, sans date, sans
     * trace. En faire des champs d'étape le range là où sont déjà les autres décisions — l'historique
     * du moteur dit alors qui a transféré, quand, et vers qui.</p>
     */
    static final String CHAMP_STRUCTURE_DESTINATAIRE_ID = "structureDestinataireId";

    /**
     * Circuit de traitement retenu par le responsable qualité : action corrective, ou correction.
     *
     * <p>Il commande ce que le plan d'action devra porter — une correction remet en conformité sans
     * qu'on ait à rechercher la cause, une action corrective s'attaque précisément à celle-ci. Le
     * choix se prend au même moment que l'orientation vers le processus destinataire, et pour la
     * même raison : c'est là que le responsable qualité qualifie l'écart.</p>
     */
    static final String CHAMP_CIRCUIT_TRAITEMENT = "circuitTraitement";

    /**
     * Motif d'une clôture prononcée dès la validation qualité, sans traitement.
     *
     * <p>Classer un signalement sans suite est la décision la plus lourde du circuit : elle arrête
     * le dossier là où toutes les autres l'avancent, et personne ne rendra plus compte de rien.
     * Le motif est donc exigé, et rattaché à cette action seule — la validation ordinaire, qui
     * envoie le dossier au traitement, n'a rien à justifier de tel.</p>
     */
    static final String CHAMP_MOTIF_CLOTURE_DIRECTE = "motifClotureDirecte";

    /**
     * Action par laquelle le responsable qualité valide le signalement et l'oriente.
     *
     * <p>Son étape en offre désormais deux qui approuvent — orienter, ou clore sans suite — et la
     * nature de la décision ne suffit donc plus à les distinguer : c'est ce code qui dit laquelle
     * a été jouée, et quels champs elle réclame.</p>
     */
    static final String ACTION_VALIDER_ET_ORIENTER = "VALIDER_ET_ORIENTER";

    /** Action par laquelle le responsable qualité clôt le dossier dès la validation. */
    static final String ACTION_CLOTURER_SANS_SUITE = "CLOTURER_SANS_SUITE";

    private final WorkflowRepository workflowRepository;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        log.info("Checking for default NON_CONFORMITE workflow...");
        List<Workflow> existingWorkflows = workflowRepository.findByResourceType("NON_CONFORMITE");

        if (existingWorkflows.isEmpty()) {
            log.info("No default NON_CONFORMITE workflow found. Creating one...");
            workflowRepository.save(circuitNonConformiteParDefaut());
            log.info("Default NON_CONFORMITE workflow created successfully.");
        } else {
            log.info("Default NON_CONFORMITE workflow already exists.");
        }

        log.info("Checking for default PLAN_ACTION workflow...");
        List<Workflow> existingPlanActionWorkflows = workflowRepository.findByResourceType("PLAN_ACTION");

        if (existingPlanActionWorkflows.isEmpty()) {
            log.info("No default PLAN_ACTION workflow found. Creating one...");
            workflowRepository.save(circuitPlanActionParDefaut());
            log.info("Default PLAN_ACTION workflow created successfully.");
        } else {
            log.info("Default PLAN_ACTION workflow already exists.");
        }

        log.info("Checking for default DEMANDE_DOCUMENT workflow...");
        if (workflowRepository.findByResourceType("DEMANDE_DOCUMENT").isEmpty()) {
            log.info("No default DEMANDE_DOCUMENT workflow found. Creating one...");
            workflowRepository.save(circuitDemandeDocumentParDefaut());
            log.info("Default DEMANDE_DOCUMENT workflow created successfully.");
        } else {
            log.info("Default DEMANDE_DOCUMENT workflow already exists.");
        }

        log.info("Checking for default DOCUMENT workflow...");
        List<Workflow> existingDocumentWorkflows = workflowRepository.findByResourceType("DOCUMENT");

        if (existingDocumentWorkflows.isEmpty()) {
            log.info("No default DOCUMENT workflow found. Creating one...");
            workflowRepository.save(circuitDocumentParDefaut());
            log.info("Default DOCUMENT workflow created successfully.");
        } else {
            log.info("Default DOCUMENT workflow already exists.");
        }

        List<Workflow> circuitsDesRisques = workflowRepository.findByResourceType("RISQUE");
        if (circuitsDesRisques.stream().noneMatch(Workflow::estLeCircuitParDefaut)) {
            log.info("No default RISQUE workflow found. Creating one...");
            workflowRepository.save(circuitRisqueParDefaut());
            log.info("Default RISQUE workflow created successfully.");
        }
        if (circuitsDesRisques.stream().noneMatch(w -> CIBLE_REVUE_RISQUE.equals(w.getCibleId()))) {
            log.info("No RISQUE review workflow found. Creating one...");
            workflowRepository.save(circuitRevueRisque());
            log.info("RISQUE review workflow created successfully.");
        }

        List<Workflow> circuitsDesOpportunites = workflowRepository.findByResourceType("OPPORTUNITE");
        if (circuitsDesOpportunites.stream().noneMatch(w -> CIBLE_REEXAMEN_OPPORTUNITE.equals(w.getCibleId()))) {
            log.info("No OPPORTUNITE re-examination workflow found. Creating one...");
            workflowRepository.save(circuitReexamenOpportunite());
            log.info("OPPORTUNITE re-examination workflow created successfully.");
        }
        if (circuitsDesOpportunites.stream().noneMatch(Workflow::estLeCircuitParDefaut)) {
            log.info("No default OPPORTUNITE workflow found. Creating one...");
            workflowRepository.save(circuitOpportuniteParDefaut());
            log.info("Default OPPORTUNITE workflow created successfully.");
        }

        List<Workflow> circuitsDesEnjeux = workflowRepository.findByResourceType("ENJEU");
        if (circuitsDesEnjeux.stream().noneMatch(w -> CIBLE_REVUE_ENJEU.equals(w.getCibleId()))) {
            log.info("No ENJEU review workflow found. Creating one...");
            workflowRepository.save(circuitRevueEnjeu());
            log.info("ENJEU review workflow created successfully.");
        }
        if (circuitsDesEnjeux.stream().noneMatch(Workflow::estLeCircuitParDefaut)) {
            log.info("No default ENJEU workflow found. Creating one...");
            workflowRepository.save(circuitEnjeuParDefaut());
            log.info("Default ENJEU workflow created successfully.");
        }

        for (Workflow circuit : List.of(circuitActionEnjeuParDefaut(), circuitActionRisqueParDefaut(),
                circuitActionOpportuniteParDefaut(), circuitProgrammeAuditParDefaut(),
                circuitModificationProgrammeParDefaut(), circuitRapportAuditParDefaut())) {
            if (workflowRepository.findByResourceType(circuit.getResourceType()).stream().noneMatch(Workflow::estLeCircuitParDefaut)) {
                workflowRepository.save(circuit);
                log.info("Default {} workflow created successfully.", circuit.getResourceType());
            }
        }

        if (workflowRepository.findByResourceType("RESULTAT_MESURE").isEmpty()) {
            log.info("No default RESULTAT_MESURE workflow found. Creating one...");
            workflowRepository.save(circuitResultatMesureParDefaut());
            log.info("Default RESULTAT_MESURE workflow created successfully.");
        } else {
            log.info("Default RESULTAT_MESURE workflow already exists.");
        }

        if (workflowRepository.findByResourceType("PI_QUALIFICATION").isEmpty()) {
            log.info("No default PI_QUALIFICATION workflow found. Creating one...");
            workflowRepository.save(circuitQualificationPI());
            log.info("Default PI_QUALIFICATION workflow created successfully.");
        }

        if (workflowRepository.findByResourceType("PI_REVUE").isEmpty()) {
            log.info("No default PI_REVUE workflow found. Creating one...");
            workflowRepository.save(circuitRevuePeriodique());
            log.info("Default PI_REVUE workflow created successfully.");
        }

        if (workflowRepository.findByResourceType("PI_CONFLIT").isEmpty()) {
            log.info("No default PI_CONFLIT workflow found. Creating one...");
            workflowRepository.save(circuitArbitrageConflit());
            log.info("Default PI_CONFLIT workflow created successfully.");
        }
    }

    /**
     * Circuit documentaire par défaut : rédaction, vérification, approbation.
     *
     * <p>Il manquait, alors que la création d'un document est refusée tant qu'aucun circuit n'est
     * associé à son type : sur une base neuve, aucun document ne pouvait être créé avant qu'un
     * circuit n'ait été monté à la main.</p>
     *
     * <p>L'approbation finale est volontairement <b>terminale</b> — sans étape de destination :
     * c'est ce qui fait remonter un statut {@code APPROVED} à support-service, qui fait alors
     * entrer le document en vigueur. Un rejet renvoie en rédaction plutôt que de clore le
     * circuit, le document restant en cours de traitement.</p>
     *
     * <p>Ces trois fabriques rendent le circuit sans l'enregistrer, et ne dépendent d'aucun état :
     * un test peut ainsi les inspecter sans base, et vérifier que les étapes livrées ici figurent
     * bien au catalogue partagé ({@code CatalogueEtapesStandard}), que sème support-service.</p>
     */
    static Workflow circuitDocumentParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Document")
                .description("Circuit de validation par défaut des documents qualité")
                .resourceType("DOCUMENT")
                .build();

        WorkflowStep redaction = WorkflowStep.builder()
                .code("REDACTION")
                .nomEtape("Rédaction")
                .stepOrder(1)
                .etatTraitement("REDACTION")
                .description("Rédaction et dépôt du document")
                .responsableRole("AGENT")
                // L'étape n'est franchie *vers* l'arrière que lorsqu'un document est retourné :
                // c'est le seul moment où elle s'annonce, d'où un gabarit qui parle de correction
                // et non de dépôt. À l'ouverture du circuit, aucune transition n'est franchie et
                // aucun courriel ne part.
                .emailTemplateCode("documentRenvoyeAuRedacteur")
                // À son auteur, et non à tous les agents du processus : le rôle dit qui peut
                // reprendre le brouillon, il ne dit pas de qui l'on attend la correction. Sans
                // cette désignation, tout agent de la structure recevait « votre document vous est
                // retourné » pour un document qu'il n'avait pas écrit.
                .destinataireCourriel(HABILITATION_CREATEUR)
                .build();

        WorkflowStep verification = WorkflowStep.builder()
                .code("VERIFICATION")
                .nomEtape("Vérification")
                .stepOrder(2)
                .etatTraitement("VERIFICATION")
                .description("Vérification de la forme et du fond")
                .responsableRole("PILOTE")
                .emailTemplateCode("documentAVerifier")
                .build();
        verification.getFields().add(WorkflowStepField.builder().step(verification)
                .fieldName("observationsVerification").fieldLabel("Observations du vérificateur")
                .type(FieldType.TEXT).isRequired(false).build());

        WorkflowStep approbation = WorkflowStep.builder()
                .code("APPROBATION")
                .nomEtape("Approbation")
                .stepOrder(3)
                .etatTraitement("APPROBATION")
                .description("Approbation et mise en vigueur")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("documentAApprouver")
                .build();

        redaction.getTransitions().add(WorkflowTransition.builder()
                .fromStep(redaction).toStep(verification)
                .decision(StepDecision.APPROUVE).label("Soumettre pour vérification")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());

        verification.getTransitions().add(WorkflowTransition.builder()
                .fromStep(verification).toStep(approbation)
                .decision(StepDecision.APPROUVE).label("Transmettre pour approbation")
                .icon("pi pi-arrow-right").severity(SeveriteAction.INFO).build());
        verification.getTransitions().add(WorkflowTransition.builder()
                .fromStep(verification).toStep(redaction)
                .decision(StepDecision.REJETE).label("Retourner au rédacteur")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        // Pas d'étape de destination : l'approbation clôt le circuit et fait entrer le document
        // en vigueur côté support-service.
        approbation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(approbation).terminal(true)
                .decision(StepDecision.APPROUVE).label("Approuver et mettre en vigueur")
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());
        approbation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(approbation).toStep(redaction)
                .decision(StepDecision.REJETE).label("Refuser et retourner au rédacteur")
                .icon("pi pi-times-circle").severity(SeveriteAction.DANGER).build());

        workflow.addStep(redaction);
        workflow.addStep(verification);
        workflow.addStep(approbation);

        return workflow;
    }

    /**
     * Champ de dépôt du document justifiant un rejet, posé sur les étapes d'où part une décision
     * {@code REJETE}.
     *
     * <p>Le justificatif se demandait jusqu'ici par un écran propre à la non-conformité, en marge
     * du moteur : la pièce accompagnant la décision ne relevait donc pas de la décision. C'est un
     * champ d'étape comme les autres, à ceci près qu'il ne porte que la <b>référence</b> du fichier
     * déposé — le moteur ne transporte que des chaînes.</p>
     *
     * <p>Rattaché à la décision de rejet, et non à l'étape : la même étape sert aussi à approuver,
     * et le justificatif s'y présentait alors sans objet. Il reste facultatif — un rejet peut être
     * motivé par le seul commentaire.</p>
     */
    static WorkflowStepField champDocumentRejet(WorkflowStep step) {
        return WorkflowStepField.builder()
                .step(step)
                .fieldName(CHAMP_DOCUMENT_REJET)
                .fieldLabel("Document justificatif du rejet")
                .type(FieldType.FILE)
                .isRequired(false)
                // Il n'a de sens qu'au rejet : sans cette portée, on demandait de justifier un
                // refus à qui était en train d'approuver.
                .decision(StepDecision.REJETE)
                .build();
    }

    /**
     * Champ désignant la structure à qui le dossier est confié.
     *
     * <p>Un seul champ, et non trois. Le libellé et le sigle accompagnaient l'identifiant pour que
     * les listes les affichent sans interroger le référentiel : c'était demander à l'utilisateur de
     * ressaisir ce que le référentiel sait déjà, et lui laisser la possibilité de les contredire.
     * Le module métier les résout maintenant lui-même à partir de l'identifiant reçu.</p>
     *
     * <p>Liste de choix alimentée par le référentiel des structures : les valeurs ne sont pas
     * écrites dans le circuit, elles en sont issues. Une structure créée après le circuit y figure
     * donc sans qu'on ait à le remanier.</p>
     *
     * <p>Rattaché à l'action qui oriente le dossier, et non à l'étape : celle-ci offre aussi de
     * clore sans suite, et l'on demandait alors à quel processus transmettre un dossier qu'on
     * venait justement de décider de ne transmettre à personne.</p>
     *
     * @param designationExigee vrai là où l'affectation <b>est</b> la décision — la validation du
     *                          responsable qualité. Approuver sans désigner laisserait le dossier à
     *                          une étape d'imputation que le pilote d'aucune structure ne se
     *                          reconnaîtrait tenu de traiter.
     */
    static WorkflowStepField champStructureDestinataire(WorkflowStep step, boolean designationExigee) {
        return WorkflowStepField.builder()
                .step(step)
                .fieldName(CHAMP_STRUCTURE_DESTINATAIRE_ID)
                .fieldLabel("Processus destinataire")
                .type(FieldType.SELECT)
                .options(SourceDeChoix.STRUCTURES.getCle())
                .isRequired(designationExigee)
                .actionCode(designationExigee ? ACTION_VALIDER_ET_ORIENTER : null)
                .build();
    }

    /**
     * Champ par lequel le responsable qualité qualifie l'écart : correction, ou action corrective.
     *
     * <p>Ce n'est pas une préférence d'affichage : le circuit retenu commande les colonnes que le
     * plan d'action devra porter — une correction n'oblige pas à rechercher la cause, une action
     * corrective ne vaut que par elle. Le choix se prend au moment où le dossier est orienté, donc
     * rattaché à cette action seule.</p>
     *
     * <p>Source de choix plutôt que liste littérale : la valeur retenue est le nom de la constante,
     * que le module métier reconnaît, et non le libellé, qu'un administrateur pourrait reformuler
     * sans savoir qu'il romprait le lien.</p>
     */
    static WorkflowStepField champCircuitTraitement(WorkflowStep step) {
        return WorkflowStepField.builder()
                .step(step)
                .fieldName(CHAMP_CIRCUIT_TRAITEMENT)
                .fieldLabel("Circuit de traitement")
                .type(FieldType.SELECT)
                .options(SourceDeChoix.CIRCUITS_TRAITEMENT.getCle())
                .isRequired(true)
                .actionCode(ACTION_VALIDER_ET_ORIENTER)
                .build();
    }

    /**
     * Circuit livré des non-conformités : neuf étapes, de la déclaration à la clôture.
     *
     * <p>Écrit en deux temps — les étapes, puis les routes qui les relient — parce que les secondes
     * désignent les premières et qu'il faut donc que toutes existent avant qu'aucune ne soit
     * enchaînée.</p>
     */
    static Workflow circuitNonConformiteParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Non-Conformité")
                .description("Workflow par défaut pour le traitement des non-conformités")
                .resourceType("NON_CONFORMITE")
                .build();

        List<WorkflowStep> etapes = etapesDeLaNonConformite();
        enchainerLaNonConformite(etapes);
        etapes.forEach(workflow::addStep);

        return workflow;
    }

    /**
     * Les neuf étapes du circuit, sans leurs routes.
     *
     * <p>Chacune porte ce qu'elle attend en saisie et le gabarit du courriel qui annonce son
     * franchissement — un par étape, chacun disant à son destinataire ce qu'on attend de lui.</p>
     */
    private static List<WorkflowStep> etapesDeLaNonConformite() {
        // 1. SOUMISSION — l'émetteur déclare.
        WorkflowStep soumission = WorkflowStep.builder()
                .code("SOUMISSION")
                .nomEtape("Soumission")
                .stepOrder(1)
                .etatTraitement("SOUMISSION")
                .description("Création et soumission de la NC")
                // Qui est concerné : les agents. Qui peut agir : l'auteur seul — l'habilitation de
                // la transition « Soumettre la NC » le dit. Un rôle est collectif, soumettre sa
                // déclaration ne l'est pas, et le dossier revient ici quand on le renvoie.
                .responsableRole(HABILITATION_CREATEUR)
                .emailTemplateCode("ncRenvoyeeAuDeclarant")
                .build();

        // 2. RECEPTION — prise en charge du signalement.
        WorkflowStep reception = WorkflowStep.builder()
                .code("RECEPTION")
                .nomEtape("Réception")
                .stepOrder(2)
                .etatTraitement("RECEPTION")
                .description("Réception et prise en charge")
                .responsableRole("PILOTE")
                .emailTemplateCode("ncRecue")
                .build();
        reception.getFields().add(champDocumentRejet(reception));

        // 3. VALIDATION_RQ — le responsable qualité apprécie le signalement.
        //
        // Deux issues s'ouvrent à lui, et non une seule : clore le dossier dès ici — tout
        // signalement n'appelle pas un traitement —, ou le valider en disant du même geste
        // *comment* il sera traité (action corrective ou correction) et *par qui* (le processus
        // destinataire). Ces deux choix sont indissociables de la validation : approuver sans
        // désigner laisserait le dossier à une étape d'imputation que le pilote d'aucune structure
        // ne se reconnaîtrait tenu de traiter, et sans qualifier l'écart, le plan d'action ne
        // saurait pas quelles colonnes il doit porter.
        WorkflowStep validationRq = WorkflowStep.builder()
                .code("VALIDATION_RQ")
                .nomEtape("Validation RQ")
                .stepOrder(3)
                .etatTraitement("VALIDATION_RQ")
                .description("Appréciation du responsable qualité : clôture, ou orientation vers "
                        + "un processus destinataire au titre d'un circuit de traitement")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("ncAApprecier")
                .build();
        validationRq.getFields().add(champStructureDestinataire(validationRq, true));
        validationRq.getFields().add(champCircuitTraitement(validationRq));
        // Classer un signalement sans suite arrête le dossier là où toute autre décision l'avance :
        // plus personne n'en rendra compte, et le motif est la seule chose qui restera lisible.
        validationRq.getFields().add(WorkflowStepField.builder().step(validationRq)
                .fieldName(CHAMP_MOTIF_CLOTURE_DIRECTE)
                .fieldLabel("Motif de la clôture")
                .type(FieldType.TEXT)
                .isRequired(true)
                .actionCode(ACTION_CLOTURER_SANS_SUITE)
                .build());
        validationRq.getFields().add(champDocumentRejet(validationRq));

        // 4. IMPUTATION — le pilote de la structure désignée nomme le traitant.
        WorkflowStep imputation = WorkflowStep.builder()
                .code("IMPUTATION")
                .nomEtape("Imputation")
                .stepOrder(4)
                .etatTraitement("IMPUTATION")
                .description("Imputation à un agent traitant")
                .responsableRole("PILOTE")
                .emailTemplateCode("ncTransmise")
                // Imputer, c'est nommer : la valeur saisie ici devient le titulaire du dossier, et
                // c'est elle — non un rôle — qui ouvrira l'étape de traitement.
                .champTitulaire(CHAMP_AGENT_IMPUTE)
                .build();
        // Liste des agents de la structure du pilote qui impute, et non saisie libre d'un
        // identifiant : personne ne connaît par cœur l'identifiant technique d'un collègue, et
        // l'annuaire entier laisserait désigner quelqu'un qui ne relève pas de lui.
        imputation.getFields().add(WorkflowStepField.builder().step(imputation).fieldName(CHAMP_AGENT_IMPUTE)
                .fieldLabel("Agent responsable du traitement")
                .type(FieldType.SELECT)
                .options(SourceDeChoix.UTILISATEURS_DE_MA_STRUCTURE.getCle())
                .isRequired(true).build());
        imputation.getFields().add(champDocumentRejet(imputation));

        // 5. TRAITEMENT — réservé à la personne imputée, et à elle seule.
        WorkflowStep traitement = WorkflowStep.builder()
                .code("TRAITEMENT")
                .nomEtape("Traitement")
                .stepOrder(5)
                .etatTraitement("TRAITEMENT")
                .description("Analyse et mise en œuvre du plan d'action")
                // Pas un rôle : la personne nommée à l'imputation, et elle seule. Portée aussi
                // par l'étape et non par ses seules transitions, pour que le modèle d'étape
                // publié au catalogue dise la même chose.
                .responsableRole(HABILITATION_TITULAIRE)
                .emailTemplateCode("ncImputee")
                .build();
        // Le traitement ne demande rien en saisie libre : ce qui est décidé à cette étape s'écrit
        // dans les plans d'action (action corrective, échéance, critère d'efficacité), où le circuit
        // du plan le suit ensuite. Le redemander en texte sur l'étape faisait saisir deux fois la
        // même chose, sans que personne ne relise la seconde.
        traitement.getFields().add(champDocumentRejet(traitement));

        // 6. VALIDATION — le pilote juge la pertinence des actions proposées.
        WorkflowStep validation = WorkflowStep.builder()
                .code("VALIDATION")
                .nomEtape("Validation")
                .stepOrder(6)
                .etatTraitement("VALIDATION")
                .description("Validation de la pertinence des actions")
                .responsableRole("PILOTE")
                .emailTemplateCode("ncPlanAValider")
                .build();
        // La pertinence et sa justification étaient demandées en texte alors que le pilote se
        // prononce déjà par sa décision : approuver, c'est juger l'action pertinente, et tout
        // franchissement exige un commentaire que l'historique conserve.
        validation.getFields().add(champDocumentRejet(validation));

        // 7. VALIDATION_RS — contre-validation de la qualité.
        WorkflowStep validationRs = WorkflowStep.builder()
                .code("VALIDATION_RS")
                .nomEtape("Validation RS")
                .stepOrder(7)
                .etatTraitement("VALIDATION_RS")
                .description("Validation RQ des actions")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("ncPlanAContresigner")
                .build();
        validationRs.getFields().add(WorkflowStepField.builder().step(validationRs).fieldName("pertinanceRs")
                .fieldLabel("Pertinence de l'action (RS)").type(FieldType.TEXT).isRequired(true).build());
        validationRs.getFields().add(WorkflowStepField.builder().step(validationRs).fieldName("justificationRs")
                .fieldLabel("Justification du RS").type(FieldType.TEXT).isRequired(true).build());
        validationRs.getFields().add(champDocumentRejet(validationRs));

        // 8. SUIVI_RQ — vérification de l'efficacité, une fois les actions mises en œuvre.
        WorkflowStep suiviRq = WorkflowStep.builder()
                .code("SUIVI_RQ")
                .nomEtape("Suivi RQ")
                .stepOrder(8)
                .etatTraitement("SUIVI_RQ")
                .description("Suivi de l'efficacité et clôture")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("ncAClore")
                .build();
        suiviRq.getFields().add(WorkflowStepField.builder().step(suiviRq).fieldName("efficaciteId")
                .fieldLabel("Efficacité (ID)").type(FieldType.TEXT).isRequired(true).build());
        suiviRq.getFields().add(WorkflowStepField.builder().step(suiviRq).fieldName("observationsRq")
                .fieldLabel("Observations finales (RQ)").type(FieldType.TEXT).isRequired(true).build());
        suiviRq.getFields().add(champDocumentRejet(suiviRq));

        // 9. CLOTURE — fin de parcours, et compte rendu à celui qui a signalé l'écart.
        //
        // Seule étape dont le courriel ne s'adresse pas à qui doit y agir : la clôture est
        // prononcée par le responsable qualité, mais c'est le pilote du processus **soumissionnaire**
        // qui attend d'apprendre ce qu'est devenu son signalement. Ni son rôle ni sa structure ne
        // sont ceux de l'étape — le dossier a été confié au processus destinataire six étapes plus
        // tôt — d'où la désignation explicite.
        WorkflowStep cloture = WorkflowStep.builder()
                .code("CLOTURE")
                .nomEtape("Clôture")
                .stepOrder(9)
                .etatTraitement("CLOTURE")
                .description("Clôture finale de la NC")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("ncCloturee")
                .destinataireCourriel(new DestinataireCourriel(
                        "PILOTE", DestinataireCourriel.Portee.STRUCTURE_EMETTRICE).ecrire())
                .build();

        return List.of(soumission, reception, validationRq, imputation, traitement,
                validation, validationRs, suiviRq, cloture);
    }

    /**
     * Les routes du circuit des non-conformités, et les issues de rejet qui les accompagnent.
     *
     * <p>Les étapes sont retrouvées par leur code : les enchaîner de position en position aurait
     * fait dépendre le circuit de l'ordre où elles sont écrites, qu'un ajout suffit à changer.</p>
     */
    private static void enchainerLaNonConformite(List<WorkflowStep> etapes) {
        Map<String, WorkflowStep> parCode = etapes.stream()
                .collect(Collectors.toMap(WorkflowStep::getCode, etape -> etape));
        WorkflowStep soumission = parCode.get("SOUMISSION");
        WorkflowStep reception = parCode.get("RECEPTION");
        WorkflowStep validationRq = parCode.get("VALIDATION_RQ");
        WorkflowStep imputation = parCode.get("IMPUTATION");
        WorkflowStep traitement = parCode.get("TRAITEMENT");
        WorkflowStep validation = parCode.get("VALIDATION");
        WorkflowStep validationRs = parCode.get("VALIDATION_RS");
        WorkflowStep suiviRq = parCode.get("SUIVI_RQ");
        WorkflowStep cloture = parCode.get("CLOTURE");


        // Déclaration : pas de rejet, rien n'a encore été examiné.
        soumission.getTransitions().add(WorkflowTransition.builder()
                .fromStep(soumission).toStep(reception).decision(StepDecision.APPROUVE).label("Soumettre la NC")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());

        // Réception : transmettre à la qualité, ou renvoyer au déclarant pour correction.
        reception.getTransitions().add(WorkflowTransition.builder()
                .fromStep(reception).toStep(validationRq).decision(StepDecision.APPROUVE)
                .label("Transmettre au responsable qualité")
                .icon("pi pi-inbox").severity(SeveriteAction.INFO).build());
        reception.getTransitions().add(WorkflowTransition.builder()
                .fromStep(reception).toStep(soumission).decision(StepDecision.REJETE).label("Renvoyer au déclarant")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        // Validation RQ : trois suites, dont deux approuvent — d'où des codes d'action, la seule
        // nature de la décision ne les distinguant plus.
        //
        // Clore ici n'est pas un raccourci : tout signalement n'appelle pas un traitement, et
        // faire parcourir à un dossier sans suite les six étapes restantes pour l'y conduire de
        // toute façon aurait mobilisé un pilote, un agent imputé et un plan d'action pour rien.
        // La décision reste tracée comme les autres, et son motif est exigé.
        validationRq.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validationRq).toStep(imputation).decision(StepDecision.APPROUVE)
                .code(ACTION_VALIDER_ET_ORIENTER)
                .label("Valider et transmettre au processus destinataire")
                .icon("pi pi-check").severity(SeveriteAction.SUCCESS).build());
        validationRq.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validationRq).toStep(cloture).decision(StepDecision.APPROUVE)
                .code(ACTION_CLOTURER_SANS_SUITE)
                .label("Clôturer sans suite")
                .icon("pi pi-lock").severity(SeveriteAction.INFO).build());
        validationRq.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validationRq).toStep(reception).decision(StepDecision.REJETE)
                .label("Renvoyer à la réception")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        // Imputation : nommer le traitant, ou rendre le dossier à la qualité si la structure
        // désignée n'est pas la bonne.
        imputation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(imputation).toStep(traitement).decision(StepDecision.APPROUVE).label("Imputer à l'agent")
                .icon("pi pi-user-edit").severity(SeveriteAction.INFO).build());
        imputation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(imputation).toStep(validationRq).decision(StepDecision.REJETE)
                .label("Contester l'affectation")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        // Traitement : réservé au titulaire. Il soumet son analyse, ou rend l'imputation.
        traitement.getTransitions().add(WorkflowTransition.builder()
                .fromStep(traitement).toStep(validation).decision(StepDecision.APPROUVE).label("Soumettre le traitement")
                .requiredRole(HABILITATION_TITULAIRE)
                // Traiter, c'est proposer un plan — et un plan se soumet entier. Sans cette
                // condition, le dossier pouvait partir chez le pilote sans aucune action, ou avec
                // des actions sans échéance ni critère auquel confronter le résultat.
                .conditionRequise(FAIT_PLANS_ACTION_COMPLETS)
                .conditionLibelle("le dossier porte au moins une action, et chacune est complète "
                        + "(cause, solution retenue, action proposée, échéance, critère d'efficacité)")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());
        traitement.getTransitions().add(WorkflowTransition.builder()
                .fromStep(traitement).toStep(imputation).decision(StepDecision.REJETE).label("Rendre l'imputation")
                .requiredRole(HABILITATION_TITULAIRE)
                .icon("pi pi-reply").severity(SeveriteAction.WARN).build());

        // Le pilote ne valide que des actions dont le responsable est nommé. L'agent imputé peut
        // l'avoir désigné en écrivant l'action, le pilote peut le désigner ou le corriger ici — mais
        // une action sans responsable ne serait confiée à personne à la validation qualité, et le
        // dossier attendrait indéfiniment le solde d'une action que nul n'a commencée.
        validation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validation).toStep(validationRs).decision(StepDecision.APPROUVE).label("Valider pour le RQ")
                .conditionRequise(FAIT_PLANS_ACTION_AFFECTES)
                .conditionLibelle("chaque action corrective du dossier aura un responsable désigné")
                .icon("pi pi-check").severity(SeveriteAction.SUCCESS).build());
        validation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validation).toStep(traitement).decision(StepDecision.REJETE).label("Retourner pour retraitement")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        validationRs.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validationRs).toStep(suiviRq).decision(StepDecision.APPROUVE).label("Approuver et suivre")
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());
        validationRs.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validationRs).toStep(traitement).decision(StepDecision.REJETE).label("Renvoyer au traitement")
                .icon("pi pi-times-circle").severity(SeveriteAction.DANGER).build());

        suiviRq.getTransitions().add(WorkflowTransition.builder()
                .fromStep(suiviRq).toStep(cloture).decision(StepDecision.APPROUVE).label("Clôturer la NC")
                // La clôture attend que les actions correctives soient menées : c'est la seule
                // chose qu'un système qualité ne doit pas laisser passer.
                .conditionRequise(FAIT_PLANS_ACTION_SOLDES)
                .conditionLibelle("toutes les actions correctives du dossier ont été réalisées, "
                        + "vérifiées et reconnues efficaces")
                .icon("pi pi-lock").severity(SeveriteAction.SUCCESS).build());
        suiviRq.getTransitions().add(WorkflowTransition.builder()
                .fromStep(suiviRq).toStep(traitement).decision(StepDecision.REJETE)
                .label("Efficacité insuffisante : reprendre")
                .icon("pi pi-replay").severity(SeveriteAction.WARN).build());

    }

    /**
     * Circuit par défaut d'une action corrective.
     *
     * <p>Il suivait trois états — à traiter, traité, rejeté — et son responsable déclarait seul son
     * action faite, ce qui la comptait aussitôt soldée. Deux manques, du point de vue de la
     * qualité : personne ne <b>constatait</b> la réalisation, et personne ne <b>mesurait
     * l'efficacité</b>, alors qu'un critère avait justement été fixé à la définition de l'action
     * pour être confronté au résultat. Une action corrective ne vaut pas par son exécution mais par
     * son effet : c'est ce que demande la norme, et c'est aussi le seul moyen de savoir si la
     * non-conformité ne reviendra pas.</p>
     *
     * <p>D'où quatre temps et trois responsabilités distinctes — celui qui fait n'est pas celui qui
     * constate, et celui qui constate n'est pas celui qui juge de l'effet :</p>
     * <ol>
     *   <li><b>À réaliser</b> — le responsable de l'action, et lui seul ({@code @TITULAIRE}) ;</li>
     *   <li><b>Réalisation à vérifier</b> — le pilote du processus concerné constate que l'action
     *       annoncée a bien été menée ;</li>
     *   <li><b>Efficacité à mesurer</b> — le responsable qualité confronte le résultat au critère
     *       d'efficacité fixé au départ ;</li>
     *   <li><b>Soldée</b> — fin du circuit. C'est seulement ici que l'action compte pour soldée, et
     *       donc que la clôture de la non-conformité peut s'ouvrir.</li>
     * </ol>
     *
     * <p>Chaque rejet renvoie à l'étape de réalisation : une action inefficace n'est pas une action
     * ratée dont on prend acte, c'est une action à reprendre.</p>
     */
    static Workflow circuitPlanActionParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Plan d'Action")
                .description("Workflow par défaut pour le suivi d'une action corrective, de sa réalisation "
                        + "à la mesure de son efficacité")
                .resourceType("PLAN_ACTION")
                .build();

        // 1. NON_TRAITER — l'action est confiée, elle reste à mener.
        WorkflowStep step1 = WorkflowStep.builder()
                .code("NON_TRAITER")
                .nomEtape("À réaliser")
                .stepOrder(1)
                .etatTraitement("NON_TRAITER")
                .description("Action corrective confiée à son responsable, en attente de réalisation")
                // L'action revient à la personne qui en répond, désignée à l'ouverture du circuit
                // depuis le responsable inscrit sur le plan. Un rôle l'aurait ouverte à tout agent,
                // sur toute action — c'est l'écueil qu'« agent imputé » nous avait déjà valu.
                .responsableRole(HABILITATION_TITULAIRE)
                .emailTemplateCode("actionAMener")
                .build();
        // La cause et la solution retenue sont désormais posées à la <b>proposition</b> du plan, par
        // la personne imputée : c'est elle qui recherche les causes, et le plan qu'elle soumet à son
        // supérieur doit être complet pour qu'il ait quelque chose à valider. Elles restent offertes
        // ici — l'exécution révèle parfois que la cause n'était pas celle qu'on croyait, et c'est
        // alors le responsable de l'action qui est le mieux placé pour le dire — mais ne sont plus
        // <b>exigées</b> : elles le sont en amont, et les redemander reviendrait à faire ressaisir
        // ce que le dossier porte déjà. Rattachées à l'approbation : décliner une attribution
        // n'oblige à rendre compte de rien.
        step1.getFields().add(WorkflowStepField.builder().step(step1).fieldName(CHAMP_CAUSES_IDENTIFIEES)
                .fieldLabel("Causes identifiées")
                .type(FieldType.TEXT)
                .decision(StepDecision.APPROUVE)
                .isRequired(false).build());
        step1.getFields().add(WorkflowStepField.builder().step(step1).fieldName(CHAMP_SOLUTIONS_RETENUES)
                .fieldLabel("Solutions retenues")
                .type(FieldType.TEXT)
                .decision(StepDecision.APPROUVE)
                .isRequired(false).build());

        // 2. EN_VERIFICATION — ce que le responsable annonce, un autre le constate.
        WorkflowStep step2 = WorkflowStep.builder()
                .code("EN_VERIFICATION")
                .nomEtape("Réalisation à vérifier")
                .stepOrder(2)
                .etatTraitement("EN_VERIFICATION")
                .description("Le responsable déclare l'action réalisée ; le pilote doit le constater")
                .responsableRole("PILOTE")
                .emailTemplateCode("actionAVerifier")
                .build();

        // 3. EFFICACITE_A_MESURER — l'action a été faite ; a-t-elle produit l'effet attendu ?
        WorkflowStep step3 = WorkflowStep.builder()
                .code("EFFICACITE_A_MESURER")
                .nomEtape("Efficacité à mesurer")
                .stepOrder(3)
                .etatTraitement("EFFICACITE_A_MESURER")
                .description("Le responsable qualité confronte le résultat au critère d'efficacité fixé")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("actionEfficaciteAMesurer")
                .build();
        // Le critère d'efficacité était recueilli à la définition de l'action et n'était jamais
        // confronté à rien. Ce constat est ce qui distingue une action close d'une action efficace.
        step3.getFields().add(WorkflowStepField.builder().step(step3).fieldName(CHAMP_CONSTAT_EFFICACITE)
                .fieldLabel("Constat d'efficacité")
                .type(FieldType.TEXT)
                .decision(StepDecision.APPROUVE)
                .isRequired(true).build());

        // 4. TRAITER — fin de circuit. C'est ici, et pas avant, que l'action est soldée.
        WorkflowStep step4 = WorkflowStep.builder()
                .code("TRAITER")
                .nomEtape("Soldée")
                .stepOrder(4)
                .etatTraitement("TRAITER")
                .description("Action réalisée et reconnue efficace : elle ne retient plus la clôture du dossier")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("actionSoldee")
                .build();

        // 5. REJECTED — l'attribution a été déclinée, l'action attend un autre responsable.
        WorkflowStep step5 = WorkflowStep.builder()
                .code("REJECTED")
                .nomEtape("Déclinée")
                .stepOrder(5)
                .etatTraitement("REJECTED")
                .description("Attribution déclinée : l'action attend d'être confiée à quelqu'un d'autre")
                .responsableRole("PILOTE")
                .emailTemplateCode("rejectPlanAction")
                // Ré-attribuer, c'est nommer un nouveau responsable : sans cela l'action repartait
                // vers celui-là même qui venait de la décliner, et tournait en rond.
                .champTitulaire(CHAMP_RESPONSABLE_PLAN)
                .build();
        step5.getFields().add(WorkflowStepField.builder().step(step5).fieldName(CHAMP_RESPONSABLE_PLAN)
                .fieldLabel("Nouveau responsable de l'action")
                .type(FieldType.SELECT)
                .options(SourceDeChoix.UTILISATEURS_DE_MA_STRUCTURE.getCle())
                .decision(StepDecision.APPROUVE)
                .isRequired(true).build());

        // Le responsable réalise son action, ou décline une attribution qui ne le concerne pas.
        step1.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step1).toStep(step2).decision(StepDecision.APPROUVE).label("Déclarer l'action réalisée")
                .requiredRole(HABILITATION_TITULAIRE)
                .icon("pi pi-check").severity(SeveriteAction.SUCCESS).build());
        step1.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step1).toStep(step5).decision(StepDecision.REJETE).label("Décliner l'attribution")
                .requiredRole(HABILITATION_TITULAIRE)
                .icon("pi pi-times-circle").severity(SeveriteAction.DANGER).build());

        // Le pilote constate la réalisation, ou demande que l'action soit reprise.
        step2.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step2).toStep(step3).decision(StepDecision.APPROUVE).label("Confirmer la réalisation")
                .requiredRole("PILOTE")
                .icon("pi pi-verified").severity(SeveriteAction.SUCCESS).build());
        step2.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step2).toStep(step1).decision(StepDecision.REJETE).label("Demander une reprise")
                .requiredRole("PILOTE")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        // Le responsable qualité juge de l'effet. Une action inefficace n'est pas une action close :
        // elle repart chez son responsable, sans quoi la non-conformité serait soldée sans avoir été
        // traitée — le seul résultat qu'un système qualité ne doit jamais produire.
        step3.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step3).toStep(step4).decision(StepDecision.APPROUVE).label("Action efficace — solder")
                .requiredRole("RESPONSABLE_QUALITE")
                .icon("pi pi-flag").severity(SeveriteAction.SUCCESS).build());
        step3.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step3).toStep(step1).decision(StepDecision.REJETE).label("Efficacité non atteinte — reprendre")
                .requiredRole("RESPONSABLE_QUALITE")
                .icon("pi pi-replay").severity(SeveriteAction.DANGER).build());

        // Une action déclinée n'est pas une action morte : le pilote la réattribue, sans quoi elle
        // resterait indéfiniment à l'écart et la non-conformité ne pourrait jamais être close.
        step5.getTransitions().add(WorkflowTransition.builder()
                .fromStep(step5).toStep(step1).decision(StepDecision.APPROUVE).label("Ré-attribuer")
                .requiredRole("PILOTE")
                .icon("pi pi-refresh").severity(SeveriteAction.INFO).build());

        workflow.addStep(step1);
        workflow.addStep(step2);
        workflow.addStep(step3);
        workflow.addStep(step4);
        workflow.addStep(step5);

        return workflow;
    }


    /**
     * Circuit par défaut d'une demande de modification ou de suppression de document.
     *
     * <p>Trois étapes, volontairement courtes : le demandeur soumet, le responsable qualité
     * instruit, et la décision clôt le circuit. C'est cette clôture qui déclenche l'aboutissement
     * côté support-service — dépôt du fichier remplaçant pour une modification, retrait du document
     * pour une suppression — d'où une étape terminale explicite plutôt qu'une fin déduite.</p>
     *
     * <p>Le rejet renvoie au demandeur : une demande refusée doit pouvoir être reprise et
     * réargumentée, non disparaître.</p>
     */
    static Workflow circuitDemandeDocumentParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Demande Document")
                .description("Circuit de validation des demandes de modification et de suppression de document")
                .resourceType("DEMANDE_DOCUMENT")
                .build();

        WorkflowStep soumission = WorkflowStep.builder()
                .code("DEMANDE_SOUMISSION")
                .nomEtape("Soumission de la demande")
                .stepOrder(1)
                .etatTraitement("SOUMISSION")
                .description("Rédaction et dépôt de la demande")
                // Le demandeur, et lui seul : c'est son objectif qui sera instruit.
                .responsableRole(HABILITATION_CREATEUR)
                // Comme la rédaction d'un document : l'étape ne s'annonce que lorsque la demande
                // revient à son auteur. L'habilitation désignant déjà le créateur, le courriel le
                // trouve sans désignation supplémentaire.
                .emailTemplateCode("demandeRenvoyeeAuDemandeur")
                .build();

        WorkflowStep instruction = WorkflowStep.builder()
                .code("DEMANDE_INSTRUCTION")
                .nomEtape("Instruction de la demande")
                .stepOrder(2)
                .etatTraitement("INSTRUCTION")
                .description("Examen de la demande au titre de la qualité")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("demandeAInstruire")
                .build();
        instruction.getFields().add(WorkflowStepField.builder().step(instruction)
                .fieldName("avisQualite").fieldLabel("Avis du responsable qualité")
                .type(FieldType.TEXT).isRequired(true).build());

        WorkflowStep decision = WorkflowStep.builder()
                .code("DEMANDE_DECISION")
                .nomEtape("Décision")
                .stepOrder(3)
                .etatTraitement("DECISION")
                .description("Suite donnée à la demande")
                .responsableRole("RESPONSABLE_QUALITE")
                .emailTemplateCode("demandeRetenue")
                .build();

        soumission.getTransitions().add(WorkflowTransition.builder()
                .fromStep(soumission).toStep(instruction)
                .decision(StepDecision.APPROUVE).label("Soumettre la demande")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());

        instruction.getTransitions().add(WorkflowTransition.builder()
                .fromStep(instruction).toStep(decision)
                .decision(StepDecision.APPROUVE).label("Retenir la demande")
                .icon("pi pi-arrow-right").severity(SeveriteAction.INFO).build());
        instruction.getTransitions().add(WorkflowTransition.builder()
                .fromStep(instruction).toStep(soumission)
                .decision(StepDecision.REJETE).label("Renvoyer au demandeur")
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        // Terminale et déclarée comme telle : sans ce marqueur, le moteur ignore la transition et
        // l'aboutissement — remplacement du fichier ou retrait du document — n'aurait pas lieu.
        decision.getTransitions().add(WorkflowTransition.builder()
                .fromStep(decision).terminal(true)
                .decision(StepDecision.APPROUVE).label("Accepter et exécuter")
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());
        decision.getTransitions().add(WorkflowTransition.builder()
                .fromStep(decision).terminal(true)
                .decision(StepDecision.REJETE).label("Refuser la demande")
                .icon("pi pi-times-circle").severity(SeveriteAction.DANGER).build());

        workflow.addStep(soumission);
        workflow.addStep(instruction);
        workflow.addStep(decision);

        return workflow;
    }

    /**
     * Circuit par défaut d'un résultat de mesure du pilotage par processus (planification-service).
     *
     * <p>Une seule étape : le titulaire du dossier valide ou rejette le résultat soumis. Les deux
     * issues terminent le circuit : un résultat rejeté est corrigé dans le module, puis soumis de
     * nouveau, ce qui ouvre un nouveau circuit.</p>
     *
     * <p><b>Le titulaire, et non le rôle {@code PILOTE}.</b> C'est le module qui sait qui décide :
     * le pilote <i>nommé</i> du processus, ou le responsable qualité quand le pilote a lui-même
     * demandé la rectification — il ne juge pas sa propre demande. Le module l'inscrit comme
     * titulaire à l'ouverture du circuit, ou le redésigne ensuite. Le rôle disait autre chose : il
     * ouvrait la décision à tout porteur de {@code PILOTE} dans la structure — un ancien pilote
     * resté doté du rôle, un pilote d'intérim — et la fermait au responsable qualité, que le module
     * désigne pourtant pour les rectifications. L'habilitation est posée sur les transitions, qui
     * priment sur l'étape. Voir {@link RattrapageDesResultatsDeMesure} pour les installations où
     * ce circuit est déjà en base.</p>
     */
    static Workflow circuitResultatMesureParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Résultat de mesure")
                .description("Validation par le pilote du processus des résultats d'indicateurs soumis")
                .resourceType("RESULTAT_MESURE")
                .build();

        WorkflowStep aValider = WorkflowStep.builder()
                .code("RESULTAT_A_VALIDER")
                .nomEtape("Résultat à valider")
                .stepOrder(1)
                .etatTraitement("A_VALIDER")
                .description("Le pilote du processus valide ou rejette le résultat de mesure soumis")
                // Le rôle de l'étape ne sert plus qu'à adresser le courriel d'étape aux pilotes de
                // la structure, et à concorder avec le catalogue partagé (common). La décision, elle,
                // est portée par les transitions, dont l'habilitation prime : le titulaire.
                .responsableRole("PILOTE")
                .emailTemplateCode("resultatAValider")
                .build();

        // Valider fait entrer le résultat dans le calcul de la performance.
        aValider.getTransitions().add(WorkflowTransition.builder()
                .fromStep(aValider).terminal(true)
                .decision(StepDecision.APPROUVE).label("Valider le résultat")
                .requiredRole(HABILITATION_TITULAIRE)
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());
        // Rejeter renvoie le résultat à son auteur pour correction : ce n'est pas un refus ferme.
        aValider.getTransitions().add(WorkflowTransition.builder()
                .fromStep(aValider).terminal(true)
                .decision(StepDecision.REJETE).label("Rejeter pour correction")
                .requiredRole(HABILITATION_TITULAIRE)
                .icon("pi pi-undo").severity(SeveriteAction.WARN).build());

        workflow.addStep(aValider);
        return workflow;
    }

    /**
     * L'approbation du programme annuel d'audit : une étape, que la direction tranche.
     *
     * <p>Les deux issues terminent le circuit. Renvoyé, le programme se reprend dans le module, puis
     * se soumet de nouveau, ce qui rouvre un circuit. Qui approuve se change ici, comme pour tout
     * autre circuit : le module n'en sait rien.</p>
     */
    static Workflow circuitProgrammeAuditParDefaut() {
        Workflow circuit = Workflow.builder().nom("Workflow Défaut Programme d'audit")
                .description("Approbation du programme annuel d'audit").resourceType("PROGRAMME_AUDIT").build();
        WorkflowStep approbation = etapeAudit("PROGRAMME_AUDIT_APPROBATION", "Approbation du programme d'audit", 1,
                "A_APPROUVER", "DIRECTION", "programmeAuditAApprouver",
                "La direction approuve le programme d'audit ou le renvoie avec ses observations");
        approbation.getTransitions().add(decisionAudit(approbation, "APPROUVER_LE_PROGRAMME", StepDecision.APPROUVE,
                "Approuver le programme", null, "programmeAuditApprouve"));
        approbation.getTransitions().add(decisionAudit(approbation, "RENVOYER_LE_PROGRAMME", StepDecision.REJETE,
                "Renvoyer pour reprise", null, "programmeAuditRenvoye"));
        circuit.addStep(approbation);
        return circuit;
    }

    /** La modification d'un programme déjà approuvé, tranchée comme le programme lui-même. */
    static Workflow circuitModificationProgrammeParDefaut() {
        Workflow circuit = Workflow.builder().nom("Workflow Défaut Modification du programme d'audit")
                .description("Approbation des demandes de modification d'un programme d'audit approuvé")
                .resourceType("MODIFICATION_PROGRAMME").build();
        WorkflowStep approbation = etapeAudit("MODIFICATION_PROGRAMME_APPROBATION", "Approbation de la modification", 1,
                "A_APPROUVER", "DIRECTION", "modificationProgrammeAApprouver",
                "La direction approuve ou refuse la modification ; le programme en vigueur ne change pas d'ici là");
        approbation.getTransitions().add(decisionAudit(approbation, "APPROUVER_LA_MODIFICATION", StepDecision.APPROUVE,
                "Approuver la modification", null, "modificationProgrammeApprouvee"));
        approbation.getTransitions().add(decisionAudit(approbation, "REFUSER_LA_MODIFICATION", StepDecision.REJETE,
                "Refuser la modification", null, "modificationProgrammeRefusee"));
        circuit.addStep(approbation);
        return circuit;
    }

    /**
     * Le rapport d'audit : vérifié par le responsable qualité, puis approuvé par la direction.
     *
     * <p>L'élaboration qui précède et la diffusion qui suit se font dans le module. Un renvoi, à
     * l'une ou l'autre étape, rend le rapport à l'équipe d'audit et termine le circuit : corrigé, il
     * le reprend depuis la vérification.</p>
     */
    static Workflow circuitRapportAuditParDefaut() {
        Workflow circuit = Workflow.builder().nom("Workflow Défaut Rapport d'audit")
                .description("Vérification puis approbation du rapport d'audit, avant sa diffusion")
                .resourceType("RAPPORT_AUDIT").build();
        WorkflowStep verification = etapeAudit("RAPPORT_AUDIT_VERIFICATION", "Vérification du rapport", 1, "A_VERIFIER",
                "RESPONSABLE_QUALITE", "rapportAuditAVerifier",
                "Le responsable qualité vérifie le rapport ou le renvoie à l'équipe d'audit");
        WorkflowStep approbation = etapeAudit("RAPPORT_AUDIT_APPROBATION", "Approbation du rapport", 2, "A_APPROUVER",
                "DIRECTION", "rapportAuditAApprouver",
                "La direction approuve le rapport, ce qui le diffuse, ou le renvoie à l'équipe d'audit");
        verification.getTransitions().add(decisionAudit(verification, "VERIFIER_LE_RAPPORT", StepDecision.APPROUVE,
                "Valider la vérification", approbation, null));
        verification.getTransitions().add(decisionAudit(verification, "RENVOYER_A_LA_VERIFICATION", StepDecision.REJETE,
                "Renvoyer pour correction", null, "rapportAuditRenvoye"));
        approbation.getTransitions().add(decisionAudit(approbation, "APPROUVER_LE_RAPPORT", StepDecision.APPROUVE,
                "Approuver et diffuser", null, "rapportAuditApprouve"));
        approbation.getTransitions().add(decisionAudit(approbation, "RENVOYER_A_L_APPROBATION", StepDecision.REJETE,
                "Renvoyer pour correction", null, "rapportAuditRenvoye"));
        circuit.addStep(verification);
        circuit.addStep(approbation);
        return circuit;
    }

    private static WorkflowStep etapeAudit(String code, String nom, int ordre, String etat, String role, String gabarit,
                                           String description) {
        return WorkflowStep.builder().code(code).nomEtape(nom).stepOrder(ordre).etatTraitement(etat)
                .responsableRole(role).emailTemplateCode(gabarit).description(description).build();
    }

    /** Une décision d'un circuit du module Audit ; sans étape suivante, elle termine le circuit et prévient qui l'a ouvert. */
    private static WorkflowTransition decisionAudit(WorkflowStep depuis, String code, StepDecision decision, String libelle,
                                                    WorkflowStep vers, String gabarit) {
        boolean approuve = decision == StepDecision.APPROUVE;
        return WorkflowTransition.builder().fromStep(depuis).code(code).decision(decision).label(libelle)
                .toStep(vers).terminal(vers == null).requiredRole(depuis.getResponsableRole())
                .emailTemplateCode(gabarit)
                .destinataireCourriel(vers == null ? RolesPlateforme.HABILITATION_CREATEUR : null)
                .icon(approuve ? "pi pi-check-circle" : "pi pi-undo")
                .severity(approuve ? SeveriteAction.SUCCESS : SeveriteAction.WARN).build();
    }

    /** Faits que le module Risques déclare sur la fiche, et sur lesquels le circuit s'aiguille. */
    static final String FAIT_RISQUE_FICHE_COMPLETE = "RISQUE_FICHE_COMPLETE";
    static final String FAIT_RISQUE_ANALYSE_COMPLETE = "RISQUE_ANALYSE_COMPLETE";
    static final String FAIT_RISQUE_VERS_TRAITEMENT = "RISQUE_VERS_TRAITEMENT";
    static final String FAIT_RISQUE_VERS_ACCEPTATION = "RISQUE_VERS_ACCEPTATION";
    static final String FAIT_RISQUE_VERS_ARBITRAGE = "RISQUE_VERS_ARBITRAGE";
    static final String FAIT_RISQUE_OPTION_TRAITER = "RISQUE_OPTION_TRAITER";
    static final String FAIT_RISQUE_OPTION_ACCEPTER = "RISQUE_OPTION_ACCEPTER";
    static final String FAIT_RISQUE_CIBLE_ATTEINTE = "RISQUE_CIBLE_ATTEINTE";
    static final String FAIT_RISQUE_CIBLE_NON_ATTEINTE = "RISQUE_CIBLE_NON_ATTEINTE";
    static final String FAIT_RISQUE_CLOTURABLE = "RISQUE_CLOTURABLE";
    static final String FAIT_RISQUE_PLANS_SOLDES = "RISQUE_PLANS_SOLDES";
    static final String FAIT_RISQUE_REVUE_MAITRISE = "RISQUE_REVUE_MAITRISE";
    static final String FAIT_RISQUE_REVUE_A_TRAITER = "RISQUE_REVUE_A_TRAITER";

    /**
     * Cible du circuit de revue d'un risque, dans la famille RISQUE : planification-service la
     * demande à la réouverture ({@code CircuitDesRisques.CIBLE_REVUE}). Le circuit par défaut,
     * sans cible, reste celui de la déclaration.
     */
    static final String CIBLE_REVUE_RISQUE = "REVUE";

    /** Le champ qui nomme le nouveau responsable ; planification-service le lit pour mettre la fiche à jour. */
    static final String CHAMP_RISQUE_RESPONSABLE = "responsableId";

    /**
     * Cible du circuit de réexamen d'une opportunité reportée, dans la famille OPPORTUNITE
     * ({@code CircuitDesOpportunites.CIBLE_REEXAMEN}).
     */
    static final String CIBLE_REEXAMEN_OPPORTUNITE = "REEXAMEN";

    /**
     * Circuit par défaut d'un risque (module Risques et opportunités, planification-service).
     *
     * <p>Huit étapes : identification, analyse, validation, arbitrage de la direction, traitement,
     * suivi, réévaluation, clôture. L'état de chaque étape est le code du statut métier que le
     * module inscrit sur la fiche ; les issues terminales se lisent au code de la transition jouée
     * (accepter, rejeter, mettre sous surveillance, clore).</p>
     *
     * <p><b>Les aiguillages reposent sur des faits.</b> Le moteur n'oriente pas de lui-même : à la
     * validation, trois actions approuvent — vers le traitement, l'acceptation ou l'arbitrage — et
     * seule celle dont le fait est établi est franchissable. Le module les déclare d'après la fiche
     * (option de traitement, criticité au regard de l'appétence, réglage « arbitrage direction »).</p>
     *
     * <p>Le titulaire est le responsable du risque, sauf au suivi où le module désigne le pilote du
     * processus.</p>
     */
    static Workflow circuitRisqueParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Risque")
                .description("Identification, analyse, validation, traitement, suivi, réévaluation et clôture d'un risque")
                .resourceType("RISQUE")
                .build();

        WorkflowStep identification = etapeRisque("RISQUE_IDENTIFICATION", "Identification", 1, "BROUILLON",
                HABILITATION_CREATEUR, "risqueAIdentifier", "Le déclarant complète la fiche et la soumet");
        WorkflowStep analyse = etapeRisque("RISQUE_ANALYSE", "Analyse", 2, "EN_ANALYSE",
                HABILITATION_TITULAIRE, "risqueAAnalyser",
                "Le responsable analyse le risque, le cote et propose une option de traitement");
        // Hors du parcours ordinaire, d'où son rang : on n'y passe que si le responsable désigné
        // refuse. Le risque reste « en analyse », il change seulement de mains.
        WorkflowStep reaffectation = etapeRisque("RISQUE_REAFFECTATION", "Réaffectation", 9, "EN_ANALYSE",
                "RESPONSABLE_QUALITE", "risqueAReaffecter", "Le responsable qualité désigne un autre responsable du risque");
        reaffectation.setChampTitulaire(CHAMP_RISQUE_RESPONSABLE);
        reaffectation.getFields().add(WorkflowStepField.builder().step(reaffectation)
                .fieldName(CHAMP_RISQUE_RESPONSABLE).fieldLabel("Nouveau responsable du risque")
                .type(FieldType.SELECT).options(SourceDeChoix.UTILISATEURS.getCle())
                .isRequired(true).build());
        WorkflowStep validation = etapeRisque("RISQUE_VALIDATION", "Validation", 3, "A_VALIDER",
                "RESPONSABLE_QUALITE", "risqueAValider", "Le responsable qualité valide la cotation et le traitement proposé");
        WorkflowStep arbitrage = etapeRisque("RISQUE_ARBITRAGE", "Arbitrage direction", 4, "A_VALIDER",
                "DIRECTION", "risqueAArbitrer", "La direction arbitre un risque hors appétence");
        WorkflowStep traitement = etapeRisque("RISQUE_TRAITEMENT", "Traitement", 5, "EN_TRAITEMENT",
                HABILITATION_TITULAIRE, "risqueATraiter", "Le responsable met en œuvre le traitement validé");
        WorkflowStep suivi = etapeRisque("RISQUE_SUIVI", "Suivi", 6, "EN_SUIVI",
                HABILITATION_TITULAIRE, "risqueASuivre", "Le pilote du processus observe le risque traité");
        WorkflowStep reevaluation = etapeRisque("RISQUE_REEVALUATION", "Réévaluation", 7, "A_REEVALUER",
                HABILITATION_TITULAIRE, "risqueAReevaluer", "Le responsable cote la criticité actuelle et la compare à la cible");
        WorkflowStep cloture = etapeRisque("RISQUE_CLOTURE", "Clôture", 8, "A_CLOTURER",
                "RISK_MANAGER", "risqueACloturer", "Le gestionnaire des risques met le risque sous surveillance ou le clôt");

        identification.getTransitions().add(transitionRisque(identification, "SOUMETTRE", StepDecision.APPROUVE,
                "Soumettre", analyse, HABILITATION_CREATEUR, FAIT_RISQUE_FICHE_COMPLETE,
                "la fiche porte l'événement redouté, la catégorie, la source et le responsable", "pi pi-send", SeveriteAction.PRIMARY));

        analyse.getTransitions().add(transitionRisque(analyse, "PROPOSER_A_LA_VALIDATION", StepDecision.APPROUVE,
                "Proposer à la validation", validation, HABILITATION_TITULAIRE, FAIT_RISQUE_ANALYSE_COMPLETE,
                "causes et conséquences sont saisies, les cotations brute et actuelle faites, et l'option de "
                        + "traitement choisie (avec sa cible, ou la justification d'une acceptation)",
                "pi pi-send", SeveriteAction.PRIMARY));
        analyse.getTransitions().add(transitionRisque(analyse, "REFUSER_LA_RESPONSABILITE", StepDecision.REJETE,
                "Refuser la responsabilité", reaffectation, HABILITATION_TITULAIRE, null, null,
                "pi pi-user-minus", SeveriteAction.WARN));
        reaffectation.getTransitions().add(transitionRisque(reaffectation, "REAFFECTER_LE_RISQUE", StepDecision.APPROUVE,
                "Désigner ce responsable", analyse, "RESPONSABLE_QUALITE", null, null,
                "pi pi-user-plus", SeveriteAction.PRIMARY));

        validation.getTransitions().add(transitionRisque(validation, "VALIDER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Valider le traitement", traitement, "RESPONSABLE_QUALITE", FAIT_RISQUE_VERS_TRAITEMENT,
                "le traitement est proposé et le risque reste dans l'appétence (sinon : transmettre à la direction)",
                "pi pi-check", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionRisque(validation, "ACCEPTER_LE_RISQUE", StepDecision.APPROUVE,
                "Accepter le risque", null, "RESPONSABLE_QUALITE", FAIT_RISQUE_VERS_ACCEPTATION,
                "l'acceptation est proposée et le risque reste dans l'appétence (sinon : transmettre à la direction)",
                "pi pi-check-circle", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionRisque(validation, "TRANSMETTRE_A_LA_DIRECTION", StepDecision.APPROUVE,
                "Transmettre à la direction", arbitrage, "RESPONSABLE_QUALITE", FAIT_RISQUE_VERS_ARBITRAGE,
                "la criticité dépasse l'appétence et l'arbitrage de la direction est requis",
                "pi pi-arrow-up", SeveriteAction.WARN));
        validation.getTransitions().add(transitionRisque(validation, "RENVOYER_A_L_ANALYSE", StepDecision.REJETE,
                "Renvoyer à l'analyse", analyse, "RESPONSABLE_QUALITE", null, null, "pi pi-undo", SeveriteAction.WARN));
        validation.getTransitions().add(transitionRisque(validation, "REJETER_LE_RISQUE", StepDecision.REJETE,
                "Rejeter le risque", null, "RESPONSABLE_QUALITE", null, null, "pi pi-times-circle", SeveriteAction.DANGER));

        arbitrage.getTransitions().add(transitionRisque(arbitrage, "ENGAGER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Engager le traitement", traitement, "DIRECTION", FAIT_RISQUE_OPTION_TRAITER,
                "l'option proposée est de traiter le risque", "pi pi-check", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionRisque(arbitrage, "ACCEPTER_LE_RISQUE", StepDecision.APPROUVE,
                "Accepter le risque", null, "DIRECTION", FAIT_RISQUE_OPTION_ACCEPTER,
                "l'option proposée est d'accepter le risque", "pi pi-check-circle", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionRisque(arbitrage, "RENVOYER_A_L_ANALYSE", StepDecision.REJETE,
                "Renvoyer à l'analyse", analyse, "DIRECTION", null, null, "pi pi-undo", SeveriteAction.WARN));

        // Les actions vivent dans le module Plans d'action (écart C4) : le traitement n'est réalisé
        // que lorsque toutes celles du risque sont soldées, ce que planification-service déclare.
        traitement.getTransitions().add(transitionRisque(traitement, "TRAITEMENT_REALISE", StepDecision.APPROUVE,
                "Traitement réalisé", suivi, HABILITATION_TITULAIRE, FAIT_RISQUE_PLANS_SOLDES,
                "toutes les actions du risque sont soldées", "pi pi-check", SeveriteAction.SUCCESS));

        suivi.getTransitions().add(transitionRisque(suivi, "DEMANDER_LA_REEVALUATION", StepDecision.APPROUVE,
                "Demander la réévaluation", reevaluation, HABILITATION_TITULAIRE, null, null,
                "pi pi-refresh", SeveriteAction.PRIMARY));
        suivi.getTransitions().add(transitionRisque(suivi, "RISQUE_SURVENU", StepDecision.REJETE,
                "Le risque s'est produit", analyse, HABILITATION_TITULAIRE, null, null,
                "pi pi-exclamation-triangle", SeveriteAction.DANGER));

        reevaluation.getTransitions().add(transitionRisque(reevaluation, "PROPOSER_LA_CLOTURE", StepDecision.APPROUVE,
                "Proposer la clôture", cloture, HABILITATION_TITULAIRE, FAIT_RISQUE_CIBLE_ATTEINTE,
                "la criticité actuelle atteint la cible", "pi pi-send", SeveriteAction.PRIMARY));
        reevaluation.getTransitions().add(transitionRisque(reevaluation, "RELANCER_LE_TRAITEMENT", StepDecision.REJETE,
                "Relancer le traitement", traitement, HABILITATION_TITULAIRE, FAIT_RISQUE_CIBLE_NON_ATTEINTE,
                "la criticité actuelle n'atteint pas la cible", "pi pi-replay", SeveriteAction.WARN));
        reevaluation.getTransitions().add(transitionRisque(reevaluation, "REANALYSER", StepDecision.REJETE,
                "Le risque a changé : nouvelle analyse", analyse, HABILITATION_TITULAIRE, null, null,
                "pi pi-undo", SeveriteAction.SECONDARY));

        cloture.getTransitions().add(transitionRisque(cloture, "METTRE_SOUS_SURVEILLANCE", StepDecision.APPROUVE,
                "Mettre sous surveillance", null, "RISK_MANAGER", null, null, "pi pi-eye", SeveriteAction.SUCCESS));
        cloture.getTransitions().add(transitionRisque(cloture, "CLORE_LE_RISQUE", StepDecision.CLOTURE,
                "Clore le risque", null, "RISK_MANAGER", FAIT_RISQUE_CLOTURABLE,
                "la criticité actuelle est revenue dans l'appétence et aucune action du risque n'est en cours", "pi pi-lock", SeveriteAction.WARN));
        cloture.getTransitions().add(transitionRisque(cloture, "REFUSER_LA_CLOTURE", StepDecision.REJETE,
                "Refuser la clôture", reevaluation, "RISK_MANAGER", null, null, "pi pi-undo", SeveriteAction.DANGER));

        for (WorkflowStep etape : List.of(identification, analyse, validation, arbitrage, traitement, suivi,
                reevaluation, cloture, reaffectation)) {
            workflow.addStep(etape);
        }
        return workflow;
    }

    /**
     * Circuit de revue d'un risque déjà validé, ouvert à chaque réouverture (réponse C10).
     *
     * <p>Un risque sous surveillance ou clos a terminé son circuit, et une instance terminée ne se
     * rouvre pas : chaque revue — date échue, événement, décision du gestionnaire — ouvre une
     * instance de ce circuit. Il commence à la réévaluation ; si la criticité actuelle n'est plus
     * maîtrisée, il repasse par la validation (et l'arbitrage hors appétence) avant un nouveau
     * traitement, puis le suivi ; il finit à la clôture, comme le circuit par défaut. Pas
     * d'identification ni de rejet : le risque a déjà été reconnu.</p>
     *
     * <p>Mêmes états et mêmes codes d'issue que le circuit par défaut : le registre lit les deux
     * de la même façon. La réévaluation exige une criticité actuelle cotée depuis l'ouverture de
     * l'étape (faits {@code RISQUE_REVUE_*}) : on ne remet pas un risque sous surveillance sur la
     * foi de la cotation précédente.</p>
     */
    static Workflow circuitRevueRisque() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Revue Risque")
                .description("Réévaluation d'un risque sous surveillance ou clos, et nouveau traitement s'il le faut")
                .resourceType("RISQUE")
                .cibleId(CIBLE_REVUE_RISQUE)
                .build();

        WorkflowStep reevaluation = etapeRisque("RISQUE_REEVALUATION", "Réévaluation", 1, "A_REEVALUER",
                HABILITATION_TITULAIRE, "risqueAReevaluer",
                "Le responsable cote la criticité actuelle et dit si le risque reste maîtrisé");
        WorkflowStep validation = etapeRisque("RISQUE_VALIDATION", "Validation", 2, "A_VALIDER",
                "RESPONSABLE_QUALITE", "risqueAValider", "Le responsable qualité valide le nouveau traitement proposé");
        WorkflowStep arbitrage = etapeRisque("RISQUE_ARBITRAGE", "Arbitrage direction", 3, "A_VALIDER",
                "DIRECTION", "risqueAArbitrer", "La direction arbitre un risque hors appétence");
        WorkflowStep traitement = etapeRisque("RISQUE_TRAITEMENT", "Traitement", 4, "EN_TRAITEMENT",
                HABILITATION_TITULAIRE, "risqueATraiter", "Le responsable met en œuvre le traitement validé");
        WorkflowStep suivi = etapeRisque("RISQUE_SUIVI", "Suivi", 5, "EN_SUIVI",
                HABILITATION_TITULAIRE, "risqueASuivre", "Le pilote du processus observe le risque traité");
        WorkflowStep cloture = etapeRisque("RISQUE_CLOTURE", "Clôture", 6, "A_CLOTURER",
                "RISK_MANAGER", "risqueACloturer", "Le gestionnaire des risques remet le risque sous surveillance ou le clôt");

        reevaluation.getTransitions().add(transitionRisque(reevaluation, "PROPOSER_LA_CLOTURE", StepDecision.APPROUVE,
                "Le risque reste maîtrisé", cloture, HABILITATION_TITULAIRE, FAIT_RISQUE_REVUE_MAITRISE,
                "la criticité actuelle, cotée pendant cette revue, atteint la cible (ou, sans cible, reste dans "
                        + "l'appétence)", "pi pi-send", SeveriteAction.PRIMARY));
        reevaluation.getTransitions().add(transitionRisque(reevaluation, "PROPOSER_UN_TRAITEMENT", StepDecision.APPROUVE,
                "Proposer un nouveau traitement", validation, HABILITATION_TITULAIRE, FAIT_RISQUE_REVUE_A_TRAITER,
                "la criticité actuelle, cotée pendant cette revue, n'est plus maîtrisée", "pi pi-replay",
                SeveriteAction.WARN));

        validation.getTransitions().add(transitionRisque(validation, "VALIDER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Valider le traitement", traitement, "RESPONSABLE_QUALITE", FAIT_RISQUE_VERS_TRAITEMENT,
                "le traitement est proposé et le risque reste dans l'appétence (sinon : transmettre à la direction)",
                "pi pi-check", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionRisque(validation, "ACCEPTER_LE_RISQUE", StepDecision.APPROUVE,
                "Accepter le risque", null, "RESPONSABLE_QUALITE", FAIT_RISQUE_VERS_ACCEPTATION,
                "l'acceptation est proposée et le risque reste dans l'appétence (sinon : transmettre à la direction)",
                "pi pi-check-circle", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionRisque(validation, "TRANSMETTRE_A_LA_DIRECTION", StepDecision.APPROUVE,
                "Transmettre à la direction", arbitrage, "RESPONSABLE_QUALITE", FAIT_RISQUE_VERS_ARBITRAGE,
                "la criticité dépasse l'appétence et l'arbitrage de la direction est requis",
                "pi pi-arrow-up", SeveriteAction.WARN));
        validation.getTransitions().add(transitionRisque(validation, "RENVOYER_A_LA_REEVALUATION", StepDecision.REJETE,
                "Renvoyer à la réévaluation", reevaluation, "RESPONSABLE_QUALITE", null, null, "pi pi-undo",
                SeveriteAction.WARN));

        arbitrage.getTransitions().add(transitionRisque(arbitrage, "ENGAGER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Engager le traitement", traitement, "DIRECTION", FAIT_RISQUE_OPTION_TRAITER,
                "l'option proposée est de traiter le risque", "pi pi-check", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionRisque(arbitrage, "ACCEPTER_LE_RISQUE", StepDecision.APPROUVE,
                "Accepter le risque", null, "DIRECTION", FAIT_RISQUE_OPTION_ACCEPTER,
                "l'option proposée est d'accepter le risque", "pi pi-check-circle", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionRisque(arbitrage, "RENVOYER_A_LA_REEVALUATION", StepDecision.REJETE,
                "Renvoyer à la réévaluation", reevaluation, "DIRECTION", null, null, "pi pi-undo", SeveriteAction.WARN));

        traitement.getTransitions().add(transitionRisque(traitement, "TRAITEMENT_REALISE", StepDecision.APPROUVE,
                "Traitement réalisé", suivi, HABILITATION_TITULAIRE, FAIT_RISQUE_PLANS_SOLDES,
                "toutes les actions du risque sont soldées", "pi pi-check", SeveriteAction.SUCCESS));

        suivi.getTransitions().add(transitionRisque(suivi, "DEMANDER_LA_REEVALUATION", StepDecision.APPROUVE,
                "Demander la réévaluation", reevaluation, HABILITATION_TITULAIRE, null, null,
                "pi pi-refresh", SeveriteAction.PRIMARY));
        suivi.getTransitions().add(transitionRisque(suivi, "RISQUE_SURVENU", StepDecision.REJETE,
                "Le risque s'est produit", reevaluation, HABILITATION_TITULAIRE, null, null,
                "pi pi-exclamation-triangle", SeveriteAction.DANGER));

        cloture.getTransitions().add(transitionRisque(cloture, "METTRE_SOUS_SURVEILLANCE", StepDecision.APPROUVE,
                "Remettre sous surveillance", null, "RISK_MANAGER", null, null, "pi pi-eye", SeveriteAction.SUCCESS));
        cloture.getTransitions().add(transitionRisque(cloture, "CLORE_LE_RISQUE", StepDecision.CLOTURE,
                "Clore le risque", null, "RISK_MANAGER", FAIT_RISQUE_CLOTURABLE,
                "la criticité actuelle est revenue dans l'appétence et aucune action du risque n'est en cours", "pi pi-lock", SeveriteAction.WARN));
        cloture.getTransitions().add(transitionRisque(cloture, "REFUSER_LA_CLOTURE", StepDecision.REJETE,
                "Refuser la clôture", reevaluation, "RISK_MANAGER", null, null, "pi pi-undo", SeveriteAction.DANGER));

        for (WorkflowStep etape : List.of(reevaluation, validation, arbitrage, traitement, suivi, cloture)) {
            workflow.addStep(etape);
        }
        return workflow;
    }

    static final String FAIT_OPPORTUNITE_FICHE_COMPLETE = "OPPORTUNITE_FICHE_COMPLETE";
    static final String FAIT_OPPORTUNITE_COTATION_COMPLETE = "OPPORTUNITE_COTATION_COMPLETE";
    static final String FAIT_OPPORTUNITE_PLANS_ACTION_SOLDES = "OPPORTUNITE_PLANS_ACTION_SOLDES";
    static final String FAIT_OPPORTUNITE_BENEFICES_MESURES = "OPPORTUNITE_BENEFICES_MESURES";

    static final String CHAMP_OPPORTUNITE_STRATEGIE = "strategie";
    static final String CHAMP_OPPORTUNITE_DATE_REEXAMEN = "dateReexamen";
    static final String CHAMP_OPPORTUNITE_MOTIF_ABANDON = "motifAbandon";

    /** Circuit léger d'une opportunité, distinct du circuit de risque (annexe A3). */
    static Workflow circuitOpportuniteParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Opportunité")
                .description("Identification, évaluation, décision, concrétisation et bilan d'une opportunité")
                .resourceType("OPPORTUNITE")
                .build();

        WorkflowStep identification = etapeOpportunite("OPPORTUNITE_IDENTIFICATION", "Identification", 1,
                "BROUILLON", HABILITATION_CREATEUR, "opportuniteAIdentifier",
                "Le déclarant complète l'opportunité et la soumet à son porteur");
        WorkflowStep evaluation = etapeOpportunite("OPPORTUNITE_EVALUATION", "Évaluation", 2,
                "IDENTIFIEE", HABILITATION_TITULAIRE, "opportuniteAEvaluer",
                "Le porteur cote l'attractivité et la faisabilité, puis décrit le bénéfice attendu");
        WorkflowStep decision = etapeOpportunite("OPPORTUNITE_DECISION", "Décision", 3,
                "EVALUEE", "DIRECTION", "opportuniteADecider",
                "La direction retient, reporte, abandonne ou renvoie l'opportunité à compléter");
        WorkflowStep concretisation = etapeOpportunite("OPPORTUNITE_CONCRETISATION", "Concrétisation", 4,
                "EN_CONCRETISATION", HABILITATION_TITULAIRE, "opportuniteAConcretiser",
                "Le porteur mène les actions et fait mesurer les bénéfices");
        WorkflowStep bilan = etapeOpportunite("OPPORTUNITE_BILAN", "Bilan et clôture", 5,
                "EN_CONCRETISATION", "RISK_MANAGER", "opportuniteABilan",
                "Le gestionnaire des risques déclare l'opportunité réalisée ou abandonnée");

        identification.getTransitions().add(transitionOpportunite(identification, "SOUMETTRE",
                StepDecision.APPROUVE, "Soumettre", evaluation, FAIT_OPPORTUNITE_FICHE_COMPLETE,
                "la fiche et son porteur sont renseignés", null, "pi pi-send", SeveriteAction.PRIMARY));
        evaluation.getTransitions().add(transitionOpportunite(evaluation, "EVALUER",
                StepDecision.APPROUVE, "Soumettre à la décision", decision, FAIT_OPPORTUNITE_COTATION_COMPLETE,
                "l'attractivité et la faisabilité sont cotées et le bénéfice attendu est renseigné",
                null, "pi pi-send", SeveriteAction.PRIMARY));

        decision.getTransitions().add(transitionOpportunite(decision, "RETENIR",
                StepDecision.APPROUVE, "Retenir et concrétiser", concretisation, null, null,
                "opportuniteRetenue", "pi pi-check", SeveriteAction.SUCCESS));
        decision.getTransitions().add(transitionOpportunite(decision, "REPORTER",
                StepDecision.REJETE, "Reporter", null, null, null,
                "opportuniteReportee", "pi pi-calendar", SeveriteAction.WARN));
        decision.getTransitions().add(transitionOpportunite(decision, "ABANDONNER",
                StepDecision.REJETE, "Abandonner", null, null, null,
                "opportuniteAbandonnee", "pi pi-times-circle", SeveriteAction.DANGER));
        decision.getTransitions().add(transitionOpportunite(decision, "DEMANDER_COMPLEMENT",
                StepDecision.REJETE, "Renvoyer à compléter", evaluation, null, null,
                "opportuniteACompleter", "pi pi-undo", SeveriteAction.WARN));

        concretisation.getTransitions().add(transitionOpportunite(concretisation, "CONCRETISATION_TERMINEE",
                StepDecision.APPROUVE, "Présenter le bilan", bilan, FAIT_OPPORTUNITE_PLANS_ACTION_SOLDES,
                "toutes les actions de concrétisation sont soldées", "opportunitePretePourBilan",
                "pi pi-flag", SeveriteAction.SUCCESS));
        bilan.getTransitions().add(transitionOpportunite(bilan, "DECLARER_REALISEE",
                StepDecision.CLOTURE, "Déclarer exploitée", null, FAIT_OPPORTUNITE_BENEFICES_MESURES,
                "les bénéfices obtenus ont été mesurés et comparés à la cible", "opportuniteRealisee",
                "pi pi-check-circle", SeveriteAction.SUCCESS));
        bilan.getTransitions().add(transitionOpportunite(bilan, "ABANDONNER",
                StepDecision.REJETE, "Abandonner", null, null, null,
                "opportuniteAbandonnee", "pi pi-times-circle", SeveriteAction.DANGER));

        decision.getFields().add(champOpportunite(decision, CHAMP_OPPORTUNITE_STRATEGIE,
                "Stratégie de concrétisation", FieldType.SELECT, "RETENIR",
                "[\"EXPLOITER\",\"PARTAGER\",\"AMELIORER\"]"));
        decision.getFields().add(champOpportunite(decision, CHAMP_OPPORTUNITE_DATE_REEXAMEN,
                "Date de réexamen", FieldType.DATE, "REPORTER", null));
        decision.getFields().add(champOpportunite(decision, CHAMP_OPPORTUNITE_MOTIF_ABANDON,
                "Motif de l'abandon", FieldType.TEXT, "ABANDONNER", null));
        bilan.getFields().add(champOpportunite(bilan, CHAMP_OPPORTUNITE_MOTIF_ABANDON,
                "Motif de l'abandon", FieldType.TEXT, "ABANDONNER", null));

        for (WorkflowStep etape : List.of(identification, evaluation, decision, concretisation, bilan)) {
            workflow.addStep(etape);
        }
        return workflow;
    }

    /**
     * Le circuit d'une opportunité reportée parvenue à sa date de réexamen : le même, moins
     * l'identification, et ouvert à la décision — l'évaluation n'y sert que si la direction la redemande.
     *
     * <p>Rejouer les deux premières étapes du circuit par défaut ne pouvait pas aboutir : elles
     * exigent des faits que le module ne déclare qu'après avoir ouvert le circuit.</p>
     */
    static Workflow circuitReexamenOpportunite() {
        Workflow workflow = circuitOpportuniteParDefaut();
        workflow.setNom("Workflow Réexamen Opportunité");
        workflow.setDescription("Nouvelle décision sur une opportunité reportée, parvenue à sa date de réexamen");
        workflow.setCibleId(CIBLE_REEXAMEN_OPPORTUNITE);
        workflow.getSteps().removeIf(e -> "OPPORTUNITE_IDENTIFICATION".equals(e.getCode()));
        List<String> ordre = List.of("OPPORTUNITE_DECISION", "OPPORTUNITE_EVALUATION",
                "OPPORTUNITE_CONCRETISATION", "OPPORTUNITE_BILAN");
        workflow.getSteps().forEach(e -> e.setStepOrder(ordre.indexOf(e.getCode()) + 1));
        workflow.getSteps().sort(java.util.Comparator.comparingInt(WorkflowStep::getStepOrder));
        return workflow;
    }

    private static WorkflowStep etapeOpportunite(String code, String nom, int ordre, String etat,
                                                 String responsable, String gabarit, String description) {
        return WorkflowStep.builder()
                .code(code).nomEtape(nom).stepOrder(ordre).etatTraitement(etat)
                .responsableRole(responsable).emailTemplateCode(gabarit).description(description)
                .destinataireCourriel(HABILITATION_TITULAIRE.equals(responsable) ? "@PORTEUR" : null)
                .build();
    }

    private static WorkflowTransition transitionOpportunite(
            WorkflowStep depuis, String code, StepDecision decision, String libelle, WorkflowStep vers,
            String fait, String sensDuFait, String gabarit, String icone, SeveriteAction couleur) {
        return WorkflowTransition.builder()
                .fromStep(depuis).code(code).decision(decision).label(libelle).toStep(vers)
                .terminal(vers == null).requiredRole(depuis.getResponsableRole())
                .requiredPermission(permissionOpportunite(depuis, code))
                .conditionRequise(fait).conditionLibelle(sensDuFait).emailTemplateCode(gabarit)
                .destinataireCourriel(vers == null ? "@PORTEUR" : null)
                .copieCourriel(copieDecisionOpportunite(code))
                .icon(icone).severity(couleur).build();
    }

    private static String copieDecisionOpportunite(String action) {
        return switch (action) {
            case "SOUMETTRE" -> "RESPONSABLE_QUALITE";
            case "RETENIR", "REPORTER", "ABANDONNER", "DECLARER_REALISEE" -> "@DECLARANT,@RESPONSABLE";
            default -> null;
        };
    }

    private static String permissionOpportunite(WorkflowStep etape, String action) {
        if ("ABANDONNER".equals(action)) {
            return "OPPORTUNITE_BILAN".equals(etape.getCode()) ? "RSK_MANAGE" : "RSK_ACCEPT_HIGH";
        }
        return switch (action) {
            case "SOUMETTRE" -> "RSK_SUBMIT";
            case "EVALUER" -> "RSK_ASSESS";
            case "RETENIR", "REPORTER", "DEMANDER_COMPLEMENT" -> "RSK_ACCEPT_HIGH";
            case "CONCRETISATION_TERMINEE" -> "RSK_TREAT";
            case "DECLARER_REALISEE" -> "RSK_MANAGE";
            default -> null;
        };
    }

    private static WorkflowStepField champOpportunite(
            WorkflowStep etape, String nom, String libelle, FieldType type, String action, String options) {
        return WorkflowStepField.builder()
                .step(etape).fieldName(nom).fieldLabel(libelle).type(type)
                .isRequired(true).actionCode(action).options(options).build();
    }

    private static WorkflowStep etapeRisque(String code, String nom, int ordre, String etat, String responsable,
                                            String gabarit, String description) {
        return WorkflowStep.builder()
                .code(code)
                .nomEtape(nom)
                .stepOrder(ordre)
                .etatTraitement(etat)
                .description(description)
                .responsableRole(responsable)
                .emailTemplateCode(gabarit)
                .delaiJours(delaiRisque(code))
                // Le suivi est une période d'observation, comptée en jours calendaires.
                .delaiOuvre(delaiRisque(code) != null && !"RISQUE_SUIVI".equals(code))
                .roleEscalade(escaladeRisque(code))
                .destinataireCourriel(destinataireRisque(code))
                .build();
    }

    /** Délais du guide du module ; celui du traitement dépend de la criticité et vit sur la fiche. */
    private static Integer delaiRisque(String code) {
        return switch (code) {
            case "RISQUE_ANALYSE", "RISQUE_REEVALUATION" -> 10;
            case "RISQUE_VALIDATION", "RISQUE_ARBITRAGE", "RISQUE_CLOTURE" -> 5;
            case "RISQUE_SUIVI" -> 30;
            default -> null;
        };
    }

    /**
     * La personne qui tient l'étape, lue sur la fiche plutôt que sur le titulaire : le module ne
     * redésigne celui-ci qu'après le franchissement, et le courriel partait à l'ancien.
     */
    private static String destinataireRisque(String code) {
        return switch (code) {
            case "RISQUE_ANALYSE", "RISQUE_TRAITEMENT", "RISQUE_REEVALUATION" -> "@RESPONSABLE";
            case "RISQUE_SUIVI" -> "@PILOTE";
            default -> null;
        };
    }

    /** La clôture n'escalade pas : elle est déjà au gestionnaire des risques. */
    private static String escaladeRisque(String code) {
        return switch (code) {
            case "RISQUE_ANALYSE" -> "RESPONSABLE_QUALITE";
            case "RISQUE_VALIDATION", "RISQUE_ARBITRAGE", "RISQUE_SUIVI", "RISQUE_REEVALUATION" -> "RISK_MANAGER";
            default -> null;
        };
    }

    /** Une transition du circuit d'un risque ; sans destination, elle termine le circuit. */
    private static WorkflowTransition transitionRisque(WorkflowStep depuis, String code, StepDecision decision,
                                                       String libelle, WorkflowStep vers, String habilitation,
                                                       String fait, String sensDuFait, String icone,
                                                       SeveriteAction couleur) {
        return WorkflowTransition.builder()
                .fromStep(depuis)
                .code(code)
                .decision(decision)
                .label(libelle)
                .toStep(vers)
                .terminal(vers == null)
                .requiredRole(habilitation)
                .requiredPermission(permissionRisque(depuis, code))
                .emailTemplateCode(gabaritDecisionRisque(code))
                .destinataireCourriel(destinataireDecisionRisque(code))
                .copieCourriel(copieDecisionRisque(code))
                .conditionRequise(fait)
                .conditionLibelle(sensDuFait)
                // Guide du module, WF-05 : personne n'a à constater que la dernière action est soldée.
                .automatique("TRAITEMENT_REALISE".equals(code))
                .icon(icone)
                .severity(couleur)
                .build();
    }

    /** Le modèle propre à une décision (guide du module, section 6) ; à défaut, celui de l'étape atteinte. */
    private static String gabaritDecisionRisque(String action) {
        return switch (action) {
            case "REJETER_LE_RISQUE" -> "risqueRejete";
            case "ACCEPTER_LE_RISQUE" -> "risqueAccepte";
            case "RENVOYER_A_L_ANALYSE", "RENVOYER_A_LA_REEVALUATION" -> "risqueACompleter";
            case "RISQUE_SURVENU" -> "risqueSurvenu";
            case "RELANCER_LE_TRAITEMENT" -> "risqueCibleNonAtteinte";
            case "REANALYSER" -> "risqueAReanalyser";
            case "METTRE_SOUS_SURVEILLANCE" -> "risqueSousSurveillance";
            case "CLORE_LE_RISQUE" -> "risqueClos";
            case "REFUSER_LA_CLOTURE" -> "risqueClotureRefusee";
            default -> null;
        };
    }

    /** Une décision qui termine le circuit n'atteint aucune étape : elle nomme elle-même qui prévenir. */
    private static String destinataireDecisionRisque(String action) {
        return switch (action) {
            case "REJETER_LE_RISQUE" -> "@DECLARANT";
            // La fiche nomme encore celui qui a refusé ; le titulaire, lui, vient d'être désigné.
            case "REAFFECTER_LE_RISQUE" -> HABILITATION_TITULAIRE;
            case "ACCEPTER_LE_RISQUE", "METTRE_SOUS_SURVEILLANCE", "CLORE_LE_RISQUE" -> "@RESPONSABLE";
            default -> null;
        };
    }

    private static String copieDecisionRisque(String action) {
        return switch (action) {
            case "SOUMETTRE", "RELANCER_LE_TRAITEMENT" -> "RESPONSABLE_QUALITE";
            case "VALIDER_LE_TRAITEMENT", "ENGAGER_LE_TRAITEMENT", "ACCEPTER_LE_RISQUE" -> "@DECLARANT,@PILOTE";
            case "TRANSMETTRE_A_LA_DIRECTION" -> "RISK_MANAGER";
            case "REJETER_LE_RISQUE", "TRAITEMENT_REALISE" -> "@RESPONSABLE";
            case "METTRE_SOUS_SURVEILLANCE", "CLORE_LE_RISQUE" -> "@DECLARANT,@PILOTE,RESPONSABLE_QUALITE";
            default -> null;
        };
    }

    private static String permissionRisque(WorkflowStep etape, String action) {
        if ("SOUMETTRE".equals(action)) {
            return "RSK_SUBMIT";
        }
        if ("ACCEPTER_LE_RISQUE".equals(action)) {
            return "RISQUE_ARBITRAGE".equals(etape.getCode()) ? "RSK_ACCEPT_HIGH" : "RSK_ACCEPT";
        }
        if ("ENGAGER_LE_TRAITEMENT".equals(action)
                || ("RENVOYER_A_L_ANALYSE".equals(action) && "RISQUE_ARBITRAGE".equals(etape.getCode()))) {
            return "RSK_ACCEPT";
        }
        return switch (action) {
            case "PROPOSER_A_LA_VALIDATION", "PROPOSER_LA_CLOTURE", "RELANCER_LE_TRAITEMENT",
                    "REANALYSER", "PROPOSER_UN_TRAITEMENT", "REFUSER_LA_RESPONSABILITE" -> "RSK_ASSESS";
            case "VALIDER_LE_TRAITEMENT", "TRANSMETTRE_A_LA_DIRECTION", "RENVOYER_A_L_ANALYSE",
                    "REJETER_LE_RISQUE", "RENVOYER_A_LA_REEVALUATION", "REAFFECTER_LE_RISQUE" -> "RSK_VALIDATE";
            case "TRAITEMENT_REALISE", "DEMANDER_LA_REEVALUATION", "RISQUE_SURVENU" -> "RSK_TREAT";
            case "METTRE_SOUS_SURVEILLANCE", "CLORE_LE_RISQUE", "REFUSER_LA_CLOTURE" -> "RSK_MANAGE";
            default -> null;
        };
    }


    // Faits déclarés par contexte-service (FaitsDeLEnjeu).
    static final String FAIT_ENJEU_FICHE_COMPLETE = "ENJEU_FICHE_COMPLETE";
    static final String FAIT_ENJEU_EVALUATION_COMPLETE = "ENJEU_EVALUATION_COMPLETE";
    static final String FAIT_ENJEU_SANS_ARBITRAGE = "ENJEU_SANS_ARBITRAGE";
    static final String FAIT_ENJEU_ARBITRAGE_REQUIS = "ENJEU_ARBITRAGE_REQUIS";
    static final String FAIT_ENJEU_TRAITEMENT_SANS_ARBITRAGE = "ENJEU_TRAITEMENT_SANS_ARBITRAGE";
    static final String FAIT_ENJEU_A_TRAITER = "ENJEU_A_TRAITER";
    static final String FAIT_ENJEU_SANS_TRAITEMENT = "ENJEU_SANS_TRAITEMENT";
    static final String FAIT_ENJEU_ACTIONS_SOLDEES = "ENJEU_ACTIONS_SOLDEES";
    static final String FAIT_ENJEU_EFFICACITE_EVALUEE = "ENJEU_EFFICACITE_EVALUEE";
    static final String FAIT_ENJEU_PLAN_EFFICACE = "ENJEU_PLAN_EFFICACE";
    static final String FAIT_ENJEU_PLAN_NON_EFFICACE = "ENJEU_PLAN_NON_EFFICACE";
    /** La revue est instruite : nouvelle évaluation, évolution constatée, décision proposée. */
    static final String FAIT_ENJEU_REVUE_COMPLETE = "ENJEU_REVUE_COMPLETE";
    /** Catégorie du circuit de revue d'un enjeu, celle que contexte-service demande ({@code CircuitDesEnjeux.CIBLE_REVUE}). */
    static final String CIBLE_REVUE_ENJEU = "REVUE";
    /** Une preuve de réalisation est jointe à l'action. */
    static final String FAIT_ACTION_PREUVE_DEPOSEE = "ACTION_PREUVE_DEPOSEE";

    /** Le champ de la réaffectation, que contexte-service recopie sur la fiche. */
    static final String CHAMP_ENJEU_RESPONSABLE = "responsableId";
    static final String CHAMP_ENJEU_JUSTIFICATION_CLOTURE = "justificationCloture";

    /**
     * Circuit d'un enjeu interne ou externe (ISO 9001 §4.1) : identification, évaluation de la
     * pertinence, validation, arbitrage de la direction s'il y a lieu, puis, quand un plan d'actions
     * répond à l'enjeu, traitement, évaluation de son efficacité et clôture.
     *
     * <p>Valider n'est pas décider : la pertinence est celle que porte la fiche, et le module en tire
     * le statut final. À la validation, une seule issue favorable est ouverte, selon que l'enjeu
     * relève ou non de la direction — priorité haute, confidentialité, lien climatique, budget — et
     * qu'il a ou non des actions à engager : le module déclare le fait correspondant.</p>
     *
     * <p>Le passage du traitement à l'évaluation est automatique : il attend que toutes les actions
     * soient soldées ou annulées.</p>
     */
    static Workflow circuitEnjeuParDefaut() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Défaut Enjeu")
                .description("Identification, évaluation de la pertinence, validation, arbitrage et traitement d'un enjeu interne ou externe")
                .resourceType("ENJEU")
                .build();

        WorkflowStep identification = etapeEnjeu("ENJEU_IDENTIFICATION", "Identification", 1, "BROUILLON",
                HABILITATION_CREATEUR, "enjeuAIdentifier", "Le déclarant complète la fiche et la soumet");
        WorkflowStep evaluation = etapeEnjeu("ENJEU_EVALUATION", "Évaluation de la pertinence", 2, "EN_EVALUATION",
                HABILITATION_TITULAIRE, "enjeuAEvaluer", "Le responsable évalue la pertinence de l'enjeu et la justifie");
        WorkflowStep validation = etapeEnjeu("ENJEU_VALIDATION", "Validation", 3, "A_VALIDER",
                "RESPONSABLE_QUALITE", "enjeuAValider", "Le responsable qualité valide l'évaluation");
        WorkflowStep arbitrage = etapeEnjeu("ENJEU_ARBITRAGE", "Arbitrage direction", 4, "A_VALIDER",
                "DIRECTION", "enjeuAArbitrer", "La direction confirme la décision ou la renvoie");
        WorkflowStep traitement = etapeEnjeu("ENJEU_TRAITEMENT", "Traitement", 5, "EN_TRAITEMENT",
                HABILITATION_TITULAIRE, "enjeuTraitementEngage",
                "Les responsables d'action réalisent le plan, que le responsable de l'enjeu coordonne");
        WorkflowStep efficacite = etapeEnjeu("ENJEU_EFFICACITE", "Évaluation de l'efficacité du plan", 6, "A_EVALUER_EFFICACITE",
                HABILITATION_TITULAIRE, "enjeuEfficaciteAEvaluer", "Le responsable de l'enjeu mesure le critère d'efficacité du plan");
        WorkflowStep cloture = etapeEnjeu("ENJEU_CLOTURE", "Clôture du traitement", 7, "A_EVALUER_EFFICACITE",
                "RESPONSABLE_QUALITE", "enjeuEfficaciteSoumise", "Le responsable qualité clôt le traitement ou le relance");
        // Hors du parcours ordinaire, d'où son rang : on n'y passe que si le responsable désigné refuse.
        WorkflowStep reaffectation = etapeEnjeu("ENJEU_REAFFECTATION", "Réaffectation", 8, "EN_EVALUATION",
                "RESPONSABLE_QUALITE", "enjeuAReaffecter", "Le responsable qualité désigne un autre responsable de l'enjeu");
        reaffectation.setChampTitulaire(CHAMP_ENJEU_RESPONSABLE);
        reaffectation.getFields().add(WorkflowStepField.builder().step(reaffectation)
                .fieldName(CHAMP_ENJEU_RESPONSABLE).fieldLabel("Nouveau responsable de l'enjeu")
                .type(FieldType.SELECT).options(SourceDeChoix.UTILISATEURS.getCle())
                .isRequired(true).build());

        identification.getTransitions().add(transitionEnjeu(identification, "SOUMETTRE", StepDecision.APPROUVE,
                "Soumettre", evaluation, FAIT_ENJEU_FICHE_COMPLETE,
                "la fiche porte la description, la catégorie, la nature de l'influence, l'origine, le lien climatique et le responsable",
                "pi pi-send", SeveriteAction.PRIMARY));

        evaluation.getTransitions().add(transitionEnjeu(evaluation, "PROPOSER_A_LA_VALIDATION", StepDecision.APPROUVE,
                "Proposer à la validation", validation, FAIT_ENJEU_EVALUATION_COMPLETE,
                "la pertinence est décidée et justifiée ; un enjeu pertinent a ses processus, son orientation ou résultat attendu, "
                        + "son influence et ses modalités de surveillance",
                "pi pi-send", SeveriteAction.PRIMARY));
        evaluation.getTransitions().add(transitionEnjeu(evaluation, "REFUSER_LA_RESPONSABILITE", StepDecision.REJETE,
                "Refuser la responsabilité", reaffectation, null, null, "pi pi-user-minus", SeveriteAction.WARN));
        reaffectation.getTransitions().add(transitionEnjeu(reaffectation, "REAFFECTER_L_ENJEU", StepDecision.APPROUVE,
                "Désigner ce responsable", evaluation, null, null, "pi pi-user-plus", SeveriteAction.PRIMARY));

        validation.getTransitions().add(transitionEnjeu(validation, "VALIDER_L_ENJEU", StepDecision.APPROUVE,
                "Valider l'enjeu", null, FAIT_ENJEU_SANS_ARBITRAGE,
                "l'enjeu n'a pas d'action à engager et ne relève pas de la direction", "pi pi-check", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionEnjeu(validation, "ENGAGER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Valider l'enjeu et son plan d'actions", traitement, FAIT_ENJEU_TRAITEMENT_SANS_ARBITRAGE,
                "l'enjeu a un plan d'actions et ne relève pas de la direction", "pi pi-play", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionEnjeu(validation, "TRANSMETTRE_A_LA_DIRECTION", StepDecision.APPROUVE,
                "Transmettre à la direction", arbitrage, FAIT_ENJEU_ARBITRAGE_REQUIS,
                "l'enjeu est prioritaire, confidentiel, lié au climat ou d'un budget élevé, et l'arbitrage de la direction est requis",
                "pi pi-arrow-up", SeveriteAction.WARN));
        validation.getTransitions().add(transitionEnjeu(validation, "RENVOYER_A_L_EVALUATION", StepDecision.REJETE,
                "Renvoyer à l'évaluation", evaluation, null, null, "pi pi-undo", SeveriteAction.WARN));
        validation.getTransitions().add(transitionEnjeu(validation, "REJETER_L_ENJEU", StepDecision.REJETE,
                "Rejeter l'enjeu", null, null, null, "pi pi-times-circle", SeveriteAction.DANGER));

        arbitrage.getTransitions().add(transitionEnjeu(arbitrage, "CONFIRMER_L_ENJEU", StepDecision.APPROUVE,
                "Confirmer la décision", null, FAIT_ENJEU_SANS_TRAITEMENT, "l'enjeu n'a pas d'action à engager",
                "pi pi-check-circle", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionEnjeu(arbitrage, "ENGAGER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Confirmer l'enjeu et son plan d'actions", traitement, FAIT_ENJEU_A_TRAITER, "l'enjeu a un plan d'actions",
                "pi pi-play", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionEnjeu(arbitrage, "RENVOYER_A_L_EVALUATION", StepDecision.REJETE,
                "Renvoyer à l'évaluation", evaluation, null, null, "pi pi-undo", SeveriteAction.WARN));

        relierLeTraitement(traitement, efficacite, cloture);

        List.of(identification, evaluation, validation, arbitrage, traitement, efficacite, cloture, reaffectation)
                .forEach(workflow::addStep);
        return workflow;
    }

    /** Traiter, évaluer l'efficacité, clore ou relancer : la même suite après une validation et après une revue. */
    private static void relierLeTraitement(WorkflowStep traitement, WorkflowStep efficacite, WorkflowStep cloture) {
        cloture.getFields().add(WorkflowStepField.builder().step(cloture)
                .fieldName(CHAMP_ENJEU_JUSTIFICATION_CLOTURE).fieldLabel("Pourquoi clore malgré un plan qui n'est pas pleinement efficace")
                .type(FieldType.TEXT).decision(StepDecision.CLOTURE)
                .isRequired(true).build());
        traitement.getTransitions().add(transitionEnjeu(traitement, "TRAITEMENT_REALISE", StepDecision.APPROUVE,
                "Traitement réalisé", efficacite, FAIT_ENJEU_ACTIONS_SOLDEES,
                "toutes les actions du plan sont soldées ou annulées", "pi pi-check", SeveriteAction.SUCCESS));
        efficacite.getTransitions().add(transitionEnjeu(efficacite, "SOUMETTRE_L_EVALUATION_DU_PLAN", StepDecision.APPROUVE,
                "Soumettre l'évaluation", cloture, FAIT_ENJEU_EFFICACITE_EVALUEE,
                "l'efficacité du plan est évaluée : résultat, valeur mesurée, constat et preuve", "pi pi-send", SeveriteAction.PRIMARY));
        cloture.getTransitions().add(transitionEnjeu(cloture, "CLOTURER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Clore le traitement", null, FAIT_ENJEU_PLAN_EFFICACE, "le plan est jugé efficace",
                "pi pi-check-circle", SeveriteAction.SUCCESS));
        cloture.getTransitions().add(transitionEnjeu(cloture, "CLOTURER_AVEC_JUSTIFICATION", StepDecision.CLOTURE,
                "Clore malgré tout", null, FAIT_ENJEU_PLAN_NON_EFFICACE, "le plan n'est pas pleinement efficace",
                "pi pi-lock", SeveriteAction.WARN));
        cloture.getTransitions().add(transitionEnjeu(cloture, "RELANCER_LE_TRAITEMENT", StepDecision.REJETE,
                "Relancer le traitement", traitement, null, null, "pi pi-replay", SeveriteAction.WARN));
    }

    /**
     * Circuit de revue d'un enjeu déjà validé, ouvert à chaque réévaluation : échéance, changement
     * significatif, revue de direction, réactivation.
     *
     * <p>Le responsable réexamine l'enjeu et propose sa décision, que le responsable qualité valide ou
     * retourne ; la direction tranche si un enjeu de priorité haute cesse d'être pertinent, ou le
     * devient. Une revue qui relance un traitement se poursuit comme le circuit par défaut. Les faits
     * de l'aiguillage sont ceux de la validation : le module les établit d'après la revue en cours.</p>
     */
    static Workflow circuitRevueEnjeu() {
        Workflow workflow = Workflow.builder()
                .nom("Workflow Revue Enjeu")
                .description("Réexamen d'un enjeu déjà validé, et nouveau traitement s'il le faut")
                .resourceType("ENJEU")
                .cibleId(CIBLE_REVUE_ENJEU)
                .build();

        WorkflowStep reexamen = etapeEnjeu("ENJEU_REEXAMEN", "Réexamen", 1, "A_REEXAMINER",
                HABILITATION_TITULAIRE, "enjeuAReexaminer", "Le responsable réévalue l'enjeu et propose la suite à lui donner");
        WorkflowStep validation = etapeEnjeu("ENJEU_REVUE_VALIDATION", "Validation de la revue", 2, "A_REEXAMINER",
                "RESPONSABLE_QUALITE", "enjeuRevueAValider", "Le responsable qualité valide la revue ou la retourne");
        WorkflowStep arbitrage = etapeEnjeu("ENJEU_ARBITRAGE", "Arbitrage direction", 3, "A_REEXAMINER",
                "DIRECTION", "enjeuAArbitrer", "La direction confirme la décision de la revue ou la renvoie");
        WorkflowStep traitement = etapeEnjeu("ENJEU_TRAITEMENT", "Traitement", 4, "EN_TRAITEMENT",
                HABILITATION_TITULAIRE, "enjeuTraitementEngage",
                "Les responsables d'action réalisent le plan, que le responsable de l'enjeu coordonne");
        WorkflowStep efficacite = etapeEnjeu("ENJEU_EFFICACITE", "Évaluation de l'efficacité du plan", 5, "A_EVALUER_EFFICACITE",
                HABILITATION_TITULAIRE, "enjeuEfficaciteAEvaluer", "Le responsable de l'enjeu mesure le critère d'efficacité du plan");
        WorkflowStep cloture = etapeEnjeu("ENJEU_CLOTURE", "Clôture du traitement", 6, "A_EVALUER_EFFICACITE",
                "RESPONSABLE_QUALITE", "enjeuEfficaciteSoumise", "Le responsable qualité clôt le traitement ou le relance");

        reexamen.getTransitions().add(transitionEnjeu(reexamen, "SOUMETTRE_LA_REVUE", StepDecision.APPROUVE,
                "Soumettre la revue", validation, FAIT_ENJEU_REVUE_COMPLETE,
                "l'enjeu est réévalué depuis l'ouverture de la revue, son évolution constatée et la décision proposée",
                "pi pi-send", SeveriteAction.PRIMARY));

        validation.getTransitions().add(transitionEnjeu(validation, "VALIDER_LA_REVUE", StepDecision.APPROUVE,
                "Valider la revue", null, FAIT_ENJEU_SANS_ARBITRAGE,
                "la revue ne relance pas de traitement et ne relève pas de la direction", "pi pi-check", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionEnjeu(validation, "ENGAGER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Valider la revue et ses actions", traitement, FAIT_ENJEU_TRAITEMENT_SANS_ARBITRAGE,
                "la revue décide de nouvelles actions et ne relève pas de la direction", "pi pi-play", SeveriteAction.SUCCESS));
        validation.getTransitions().add(transitionEnjeu(validation, "TRANSMETTRE_A_LA_DIRECTION", StepDecision.APPROUVE,
                "Transmettre à la direction", arbitrage, FAIT_ENJEU_ARBITRAGE_REQUIS,
                "la pertinence d'un enjeu de priorité haute change, ou le budget des nouvelles actions dépasse le seuil",
                "pi pi-arrow-up", SeveriteAction.WARN));
        validation.getTransitions().add(transitionEnjeu(validation, "RETOURNER_LA_REVUE", StepDecision.REJETE,
                "Retourner la revue", reexamen, null, null, "pi pi-undo", SeveriteAction.WARN));

        arbitrage.getTransitions().add(transitionEnjeu(arbitrage, "CONFIRMER_LA_REVUE", StepDecision.APPROUVE,
                "Confirmer la décision", null, FAIT_ENJEU_SANS_TRAITEMENT, "la revue ne relance pas de traitement",
                "pi pi-check-circle", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionEnjeu(arbitrage, "ENGAGER_LE_TRAITEMENT", StepDecision.APPROUVE,
                "Confirmer la revue et ses actions", traitement, FAIT_ENJEU_A_TRAITER, "la revue décide de nouvelles actions",
                "pi pi-play", SeveriteAction.SUCCESS));
        arbitrage.getTransitions().add(transitionEnjeu(arbitrage, "RETOURNER_LA_REVUE", StepDecision.REJETE,
                "Retourner la revue", reexamen, null, null, "pi pi-undo", SeveriteAction.WARN));

        relierLeTraitement(traitement, efficacite, cloture);
        List.of(reexamen, validation, arbitrage, traitement, efficacite, cloture).forEach(workflow::addStep);
        return workflow;
    }

    private static WorkflowStep etapeEnjeu(String code, String nom, int ordre, String etat, String responsable,
                                           String gabarit, String description) {
        Integer delai = switch (code) {
            case "ENJEU_EVALUATION", "ENJEU_REEXAMEN" -> 10;
            case "ENJEU_VALIDATION", "ENJEU_REVUE_VALIDATION", "ENJEU_ARBITRAGE", "ENJEU_CLOTURE" -> 5;
            case "ENJEU_EFFICACITE" -> 15;
            default -> null;
        };
        return WorkflowStep.builder()
                .code(code)
                .nomEtape(nom)
                .stepOrder(ordre)
                .etatTraitement(etat)
                .description(description)
                .responsableRole(responsable)
                .emailTemplateCode(gabarit)
                .delaiJours(delai)
                .delaiOuvre(delai != null)
                // Le retard de la validation est déjà celui du responsable qualité : il remonte à la direction.
                .roleEscalade(delai == null ? null
                        : List.of("ENJEU_VALIDATION", "ENJEU_REVUE_VALIDATION", "ENJEU_CLOTURE").contains(code)
                                ? "DIRECTION" : "RESPONSABLE_QUALITE")
                .destinataireCourriel("ENJEU_EVALUATION".equals(code) ? "@RESPONSABLE" : null)
                .build();
    }

    /** Une transition du circuit d'un enjeu, ouverte à l'acteur de l'étape ; sans destination, elle termine le circuit. */
    private static WorkflowTransition transitionEnjeu(WorkflowStep depuis, String code, StepDecision decision, String libelle,
                                                      WorkflowStep vers, String fait, String sensDuFait, String icone,
                                                      SeveriteAction couleur) {
        return WorkflowTransition.builder()
                .fromStep(depuis)
                .code(code)
                .decision(decision)
                .label(libelle)
                .toStep(vers)
                .terminal(vers == null)
                .requiredRole(depuis.getResponsableRole())
                .requiredPermission(permissionEnjeu(depuis.getCode()))
                .automatique("TRAITEMENT_REALISE".equals(code))
                .emailTemplateCode(switch (code) {
                    case "VALIDER_L_ENJEU", "CONFIRMER_L_ENJEU" -> "enjeuValide";
                    case "RENVOYER_A_L_EVALUATION" -> "enjeuACompleter";
                    case "REJETER_L_ENJEU" -> "enjeuRejete";
                    case "CLOTURER_LE_TRAITEMENT", "CLOTURER_AVEC_JUSTIFICATION" -> "enjeuTraitementClos";
                    case "RELANCER_LE_TRAITEMENT" -> "enjeuTraitementRelance";
                    case "VALIDER_LA_REVUE", "CONFIRMER_LA_REVUE" -> "enjeuRevueValidee";
                    case "RETOURNER_LA_REVUE" -> "enjeuRevueRetournee";
                    default -> null;
                })
                .destinataireCourriel(switch (code) {
                    case "VALIDER_L_ENJEU", "CONFIRMER_L_ENJEU", "ENGAGER_LE_TRAITEMENT", "CLOTURER_LE_TRAITEMENT",
                            "CLOTURER_AVEC_JUSTIFICATION", "VALIDER_LA_REVUE", "CONFIRMER_LA_REVUE" -> "@RESPONSABLE";
                    case "REJETER_L_ENJEU" -> "@DECLARANT";
                    // La fiche nomme encore celui qui a refusé ; le titulaire, lui, vient d'être désigné.
                    case "REAFFECTER_L_ENJEU" -> HABILITATION_TITULAIRE;
                    default -> null;
                })
                .copieCourriel(switch (code) {
                    case "SOUMETTRE", "TRANSMETTRE_A_LA_DIRECTION" -> "RESPONSABLE_QUALITE";
                    case "ENGAGER_LE_TRAITEMENT" -> "RESPONSABLE_QUALITE,@DECLARANT";
                    case "CLOTURER_LE_TRAITEMENT", "CLOTURER_AVEC_JUSTIFICATION", "VALIDER_LA_REVUE", "CONFIRMER_LA_REVUE" -> "@SURVEILLANT";
                    case "RELANCER_LE_TRAITEMENT" -> "RESPONSABLE_QUALITE";
                    case "REFUSER_LA_RESPONSABILITE" -> "@DECLARANT";
                    case "VALIDER_L_ENJEU", "CONFIRMER_L_ENJEU" -> "@DECLARANT,@SURVEILLANT";
                    case "REJETER_L_ENJEU" -> "@RESPONSABLE";
                    default -> null;
                })
                .conditionRequise(fait)
                .conditionLibelle(sensDuFait)
                .icon(icone)
                .severity(couleur)
                .build();
    }

    private static String permissionEnjeu(String etape) {
        return switch (etape) {
            case "ENJEU_IDENTIFICATION" -> "ENJ_SUBMIT";
            case "ENJEU_EVALUATION", "ENJEU_TRAITEMENT", "ENJEU_EFFICACITE" -> "ENJ_ASSESS";
            case "ENJEU_REEXAMEN" -> "ENJ_MONITOR";
            case "ENJEU_VALIDATION", "ENJEU_REVUE_VALIDATION", "ENJEU_CLOTURE" -> "ENJ_VALIDATE";
            case "ENJEU_ARBITRAGE" -> "ENJ_ARBITRATE";
            default -> "ENJ_MANAGE";
        };
    }

    static Workflow circuitActionEnjeuParDefaut() {
        return circuitActionParDefaut("ACTION_ENJEU", "Workflow Défaut Action d'un enjeu", FAIT_ACTION_PREUVE_DEPOSEE);
    }

    static Workflow circuitActionRisqueParDefaut() {
        return circuitActionParDefaut("ACTION_RISQUE", "Workflow Défaut Action d'un risque", null);
    }

    static Workflow circuitActionOpportuniteParDefaut() {
        return circuitActionParDefaut("ACTION_OPPORTUNITE", "Workflow Défaut Action d'une opportunité", null);
    }

    /**
     * Circuit d'une action qui traite un enjeu, un risque ou une opportunité : son responsable la
     * réalise, le pilote du processus le constate, le responsable qualité en mesure l'effet.
     *
     * <p>Une même forme pour les trois familles, mais un circuit pour chacune : l'organisme adapte
     * l'un sans toucher aux autres. Les codes de décision et de champ sont ceux que lit
     * {@link AbstractActionDeTraitement}. L'action déclinée revient à celui qui répond du dossier,
     * au nom de qui le module ouvre le circuit : c'est à lui d'en désigner un autre.</p>
     *
     * @param faitDeRealisation ce qu'il faut avoir établi pour déclarer l'action réalisée, ou {@code null}
     */
    private static Workflow circuitActionParDefaut(String famille, String nom, String faitDeRealisation) {
        Workflow workflow = Workflow.builder()
                .nom(nom)
                .description("Réalisation d'une action, vérification, puis mesure de son efficacité")
                .resourceType(famille)
                .build();

        WorkflowStep realisation = etapeAction("ACTION_REALISATION", "À réaliser", 1, StatutAction.A_REALISER,
                HABILITATION_TITULAIRE, "actionConfiee", null, "Le responsable de l'action la réalise");
        WorkflowStep verification = etapeAction("ACTION_VERIFICATION", "Réalisation à vérifier", 2,
                StatutAction.REALISATION_A_VERIFIER, "PILOTE", "actionRealiseeAVerifier", 5, "Le pilote du processus constate la réalisation");
        WorkflowStep efficacite = etapeAction("ACTION_EFFICACITE", "Efficacité à mesurer", 3,
                StatutAction.EFFICACITE_A_MESURER, "RESPONSABLE_QUALITE", "actionEfficaciteAVerifier", null,
                "Le responsable qualité confronte le résultat au critère d'efficacité");
        WorkflowStep reaffectation = etapeAction("ACTION_REAFFECTATION", "À réaffecter", 4, StatutAction.A_REAFFECTER,
                HABILITATION_CREATEUR, "actionAReaffecter", 5, "Celui qui répond du dossier désigne un autre responsable de l'action");
        efficacite.getFields().add(WorkflowStepField.builder().step(efficacite)
                .fieldName(AbstractActionDeTraitement.CHAMP_CONSTAT).fieldLabel("Constat d'efficacité")
                .type(FieldType.TEXT).decision(StepDecision.APPROUVE).isRequired(true).build());
        reaffectation.setChampTitulaire(AbstractActionDeTraitement.CHAMP_RESPONSABLE);
        reaffectation.getFields().add(WorkflowStepField.builder().step(reaffectation)
                .fieldName(AbstractActionDeTraitement.CHAMP_RESPONSABLE).fieldLabel("Nouveau responsable de l'action")
                .type(FieldType.SELECT).options(SourceDeChoix.UTILISATEURS.getCle()).isRequired(true).build());

        WorkflowTransition declarer = transitionAction(realisation, "DECLARER_L_ACTION_REALISEE", StepDecision.APPROUVE,
                "Déclarer l'action réalisée", verification, "pi pi-check", SeveriteAction.SUCCESS);
        declarer.setConditionRequise(faitDeRealisation);
        declarer.setConditionLibelle(faitDeRealisation == null ? null : "une preuve de réalisation est jointe à l'action");
        realisation.getTransitions().add(declarer);
        realisation.getTransitions().add(transitionAction(realisation, AbstractActionDeTraitement.DECLINER, StepDecision.REJETE,
                "Décliner l'attribution", reaffectation, "pi pi-user-minus", SeveriteAction.WARN));
        verification.getTransitions().add(transitionAction(verification, "CONFIRMER_LA_REALISATION", StepDecision.APPROUVE,
                "Confirmer la réalisation", efficacite, "pi pi-verified", SeveriteAction.SUCCESS));
        verification.getTransitions().add(transitionAction(verification, "DEMANDER_UNE_REPRISE", StepDecision.REJETE,
                "Demander une reprise", realisation, "pi pi-undo", SeveriteAction.WARN));
        efficacite.getTransitions().add(transitionAction(efficacite, AbstractActionDeTraitement.SOLDER, StepDecision.APPROUVE,
                "Action efficace : solder", null, "pi pi-flag", SeveriteAction.SUCCESS));
        efficacite.getTransitions().add(transitionAction(efficacite, "EFFICACITE_NON_ATTEINTE", StepDecision.REJETE,
                "Efficacité non atteinte : reprendre", realisation, "pi pi-replay", SeveriteAction.DANGER));
        reaffectation.getTransitions().add(transitionAction(reaffectation, AbstractActionDeTraitement.REAFFECTER,
                StepDecision.APPROUVE, "Désigner ce responsable", realisation, "pi pi-user-plus", SeveriteAction.PRIMARY));

        List.of(realisation, verification, efficacite, reaffectation).forEach(workflow::addStep);
        return workflow;
    }

    private static WorkflowStep etapeAction(String code, String nom, int ordre, StatutAction etat, String responsable,
                                            String gabarit, Integer delai, String description) {
        return WorkflowStep.builder()
                .code(code)
                .nomEtape(nom)
                .stepOrder(ordre)
                .etatTraitement(etat.name())
                .description(description)
                .responsableRole(responsable)
                .emailTemplateCode(gabarit)
                .delaiJours(delai)
                .delaiOuvre(delai != null)
                .roleEscalade(delai == null ? null : "RESPONSABLE_QUALITE")
                .build();
    }

    private static WorkflowTransition transitionAction(WorkflowStep depuis, String code, StepDecision decision, String libelle,
                                                       WorkflowStep vers, String icone, SeveriteAction couleur) {
        return WorkflowTransition.builder()
                .fromStep(depuis)
                .code(code)
                .decision(decision)
                .label(libelle)
                .toStep(vers)
                .terminal(vers == null)
                .requiredRole(depuis.getResponsableRole())
                .emailTemplateCode(switch (code) {
                    case "DEMANDER_UNE_REPRISE", "EFFICACITE_NON_ATTEINTE" -> "actionAReprendre";
                    case AbstractActionDeTraitement.SOLDER -> "actionReconnueEfficace";
                    default -> null;
                })
                .destinataireCourriel(vers == null ? HABILITATION_TITULAIRE : null)
                .copieCourriel(vers == null ? HABILITATION_CREATEUR : null)
                .icon(icone)
                .severity(couleur)
                .build();
    }

    static Workflow circuitQualificationPI() {
        Workflow workflow = Workflow.builder()
                .nom("Circuit qualification PI")
                .description("Circuit de qualification d'une partie intéressée (pertinence + exigences)")
                .resourceType("PI_QUALIFICATION")
                .build();

        WorkflowStep analyse = WorkflowStep.builder()
                .code("PI_ANALYSE")
                .nomEtape("Analyse de pertinence")
                .stepOrder(1)
                .etatTraitement("PI_ANALYSE")
                .description("Évaluation de la pertinence et identification des exigences")
                .responsableRole("PILOTE")
                .build();

        WorkflowStep validation = WorkflowStep.builder()
                .code("PI_VALIDATION")
                .nomEtape("Validation")
                .stepOrder(2)
                .etatTraitement("PI_VALIDATION")
                .description("Validation de la qualification par le responsable qualité")
                .responsableRole("RESPONSABLE_QUALITE")
                .build();

        analyse.getTransitions().add(WorkflowTransition.builder()
                .fromStep(analyse).toStep(validation)
                .decision(StepDecision.APPROUVE).label("Soumettre pour validation")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());

        validation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validation).toStep(analyse)
                .decision(StepDecision.REJETE).label("Retourner pour révision")
                .icon("pi pi-replay").severity(SeveriteAction.WARN).build());

        validation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(validation).toStep(null).terminal(true)
                .decision(StepDecision.APPROUVE).label("Valider la qualification")
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());

        workflow.addStep(analyse);
        workflow.addStep(validation);
        return workflow;
    }

    static Workflow circuitRevuePeriodique() {
        Workflow workflow = Workflow.builder()
                .nom("Circuit révue périodique PI")
                .description("Circuit de révision périodique des parties intéressées")
                .resourceType("PI_REVUE")
                .build();

        WorkflowStep preparation = WorkflowStep.builder()
                .code("PI_REVUE_PREP")
                .nomEtape("Préparation de la révue")
                .stepOrder(1)
                .etatTraitement("PI_REVUE_PREP")
                .description("Collecte des données et préparation de la fiche de révue")
                .responsableRole("PILOTE")
                .build();

        WorkflowStep revue = WorkflowStep.builder()
                .code("PI_REVUE_TENUE")
                .nomEtape("Tenue de la révue")
                .stepOrder(2)
                .etatTraitement("PI_REVUE_TENUE")
                .description("Révue des interactions, des exigences et des prises en compte")
                .responsableRole("RESPONSABLE_QUALITE")
                .build();

        WorkflowStep cloture = WorkflowStep.builder()
                .code("PI_REVUE_CLOTURE")
                .nomEtape("Clôture et décisions")
                .stepOrder(3)
                .etatTraitement("PI_REVUE_CLOTURE")
                .description("Enregistrement des décisions et planification du prochain cycle")
                .responsableRole("RESPONSABLE_QUALITE")
                .build();

        preparation.getTransitions().add(WorkflowTransition.builder()
                .fromStep(preparation).toStep(revue)
                .decision(StepDecision.APPROUVE).label("Lancer la révue")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());

        revue.getTransitions().add(WorkflowTransition.builder()
                .fromStep(revue).toStep(cloture)
                .decision(StepDecision.APPROUVE).label("Clôturer la révue")
                .icon("pi pi-check").severity(SeveriteAction.SUCCESS).build());

        revue.getTransitions().add(WorkflowTransition.builder()
                .fromStep(revue).toStep(preparation)
                .decision(StepDecision.REJETE).label("Retourner en préparation")
                .icon("pi pi-replay").severity(SeveriteAction.WARN).build());

        cloture.getTransitions().add(WorkflowTransition.builder()
                .fromStep(cloture).toStep(null).terminal(true)
                .decision(StepDecision.APPROUVE).label("Enregistrer et clore")
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());

        workflow.addStep(preparation);
        workflow.addStep(revue);
        workflow.addStep(cloture);
        return workflow;
    }

    static Workflow circuitArbitrageConflit() {
        Workflow workflow = Workflow.builder()
                .nom("Circuit arbitrage / conflit PI")
                .description("Circuit de traitement des conflits et désaccords avec les parties intéressées")
                .resourceType("PI_CONFLIT")
                .build();

        WorkflowStep instruction = WorkflowStep.builder()
                .code("PI_CONFLIT_INSTRUCT")
                .nomEtape("Instruction")
                .stepOrder(1)
                .etatTraitement("PI_CONFLIT_INSTRUCT")
                .description("Instruction du dossier de conflit et analyse des positions")
                .responsableRole("PILOTE")
                .build();

        WorkflowStep arbitrage = WorkflowStep.builder()
                .code("PI_CONFLIT_ARBITRAGE")
                .nomEtape("Arbitrage")
                .stepOrder(2)
                .etatTraitement("PI_CONFLIT_ARBITRAGE")
                .description("Décision d'arbitrage par le responsable qualité")
                .responsableRole("RESPONSABLE_QUALITE")
                .build();

        WorkflowStep notification = WorkflowStep.builder()
                .code("PI_CONFLIT_NOTIF")
                .nomEtape("Notification")
                .stepOrder(3)
                .etatTraitement("PI_CONFLIT_NOTIF")
                .description("Notification de la décision à la partie intéressée et clôture")
                .responsableRole("PILOTE")
                .build();

        instruction.getTransitions().add(WorkflowTransition.builder()
                .fromStep(instruction).toStep(arbitrage)
                .decision(StepDecision.APPROUVE).label("Soumettre à l'arbitrage")
                .icon("pi pi-send").severity(SeveriteAction.INFO).build());

        arbitrage.getTransitions().add(WorkflowTransition.builder()
                .fromStep(arbitrage).toStep(notification)
                .decision(StepDecision.APPROUVE).label("Rendre la décision")
                .icon("pi pi-gavel").severity(SeveriteAction.SUCCESS).build());

        arbitrage.getTransitions().add(WorkflowTransition.builder()
                .fromStep(arbitrage).toStep(instruction)
                .decision(StepDecision.REJETE).label("Retourner pour complément")
                .icon("pi pi-replay").severity(SeveriteAction.WARN).build());

        notification.getTransitions().add(WorkflowTransition.builder()
                .fromStep(notification).toStep(null).terminal(true)
                .decision(StepDecision.APPROUVE).label("Clore le dossier")
                .icon("pi pi-check-circle").severity(SeveriteAction.SUCCESS).build());

        workflow.addStep(instruction);
        workflow.addStep(arbitrage);
        workflow.addStep(notification);
        return workflow;
    }
}
