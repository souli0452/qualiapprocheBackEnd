package com.qualiapproche.workflow.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.enumeration.AvancementCircuit;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.workflow.service.NotificationsUtilisateurService;
import com.qualiapproche.workflow.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.workflow.dto.ResultatDecisionDto;
import com.qualiapproche.workflow.dto.ValidationHistoryDto;
import com.qualiapproche.workflow.dto.WorkflowDto;
import com.qualiapproche.workflow.dto.WorkflowStateDto;
import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.TypeRessource;

/**
 * API du service de workflow.
 *
 * <p>Deux familles d'appels y coexistent, et elles ne peuvent pas être protégées de la même
 * façon :</p>
 * <ul>
 *   <li><b>L'administration des circuits</b> (création, modification, suppression) vient du front
 *       et transite par la gateway, qui résout les permissions applicatives et les propage dans
 *       {@code X-User-Permissions}. C'est la seule famille où {@code @perm} peut statuer, et elle
 *       est désormais réservée à {@code workflow-write} — jusqu'ici n'importe quel utilisateur
 *       authentifié pouvait réécrire ou supprimer le circuit de validation de toute
 *       l'organisation.</li>
 *   <li><b>Le pilotage des instances</b> (initiation, décisions, lecture d'état) est appelé de
 *       service à service par support-service et amelioration-service. Leur intercepteur Feign
 *       propage désormais {@code X-User-Permissions} en plus du jeton, mais l'habilitation reste
 *       portée là où elle a du sens : par {@code WorkflowConditionAdapter}, qui exige pour chaque
 *       transition le rôle de son étape, vérifié auprès de user-service. Une permission générale
 *       ne dirait pas qui a le droit de décider de <em>cette</em> étape.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/workflows")
@Slf4j
@RequiredArgsConstructor
@RequirePermissions(
        create = {"workflow-write"},
        update = {"workflow-write"},
        delete = {"workflow-write"},
        // Lecture de la traçabilité : toute permission de lecture d'un module suivi par un circuit.
        // Elle nomme des personnes et rapporte leurs appréciations — la servir à « quiconque est
        // authentifié » revenait à l'ouvrir aux comptes sans aucun droit métier.
        read = {"workflow-read", "workflow-write", "workflow-validate",
                "nc-read", "nc-write", "nc-validate", "NC_READ", "CONSULTATION_NC",
                "document-read", "document-write", "DOC_READ",
                "demande-document-read", "demande-document-write",
                "plan-action-read", "plan-action-write", "TRAITEMENT_PLAN",
                // Les résultats du pilotage passent eux aussi par un circuit.
                "pilotage-read", "pilotage-write", "pilotage-validate",
                // Le programme d'audit, ses modifications et les rapports aussi.
                "audit-read", "audit-write", "audit-conduct", "audit-validate",
                // Les parties intéressées : leur module relaie l'état du circuit sous le jeton du lecteur.
                "PI_READ"}
)
public class WorkflowController {

    /**
     * Garde de la lecture des instances : un service, ou un porteur de l'une des permissions de
     * lecture déclarées sur ce contrôleur.
     *
     * <p>Pourquoi cette permission-là, et pas {@code workflow-read} seule : ces points d'entrée
     * servent les écrans de chaque module — la liste des documents ({@code /instances/states},
     * appelé du navigateur), le détail d'une non-conformité ou d'un plan d'action (relayés par
     * amelioration-service sous le jeton de l'utilisateur), les compteurs des tableaux de bord
     * ({@code /instances/avancement}). Les rôles qui les ouvrent — AGENT, PILOTE, COPILOTE,
     * RESPONSABLE_QUALITE — détiennent tous l'une de ces permissions ({@code workflow-read},
     * {@code nc-read}…), pas forcément {@code workflow-read} : le copilote ne l'a pas. La garde ne
     * retire donc rien à un utilisateur métier ; elle ferme la porte au compte qui n'a aucun droit
     * dans aucun module suivi par un circuit.</p>
     *
     * <p>Ce n'est pas un contrôle par dossier : le circuit ne connaît ni la confidentialité d'un
     * document ni ses partages, qui appartiennent au module. Celui-ci reste seul juge de ce qu'il
     * affiche.</p>
     */
    static final String GARDE_DE_LECTURE = "@perm.appelDeService() or @perm.canRead(this)";

    /**
     * En-têtes que la passerelle ajoute à toute requête qu'elle relaie, et qu'un appel Feign entre
     * services ne porte pas : {@code RelaisDeLUtilisateur} ne transmet que le jeton et les
     * permissions signées.
     */
    private static final List<String> EN_TETES_DE_LA_PASSERELLE =
            List.of("X-Forwarded-For", "X-Forwarded-Host", "X-Forwarded-Prefix", "Forwarded");

    private final WorkflowService workflowService;
    private final NotificationsUtilisateurService notificationsUtilisateurService;
    private final com.qualiapproche.common.config.PermissionChecker perm;

    @GetMapping
    public ResponseEntity<Page<WorkflowDto>> getAllWorkflows(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(workflowService.getAllWorkflows(pageable));
    }

    @PostMapping
    @PreAuthorize("@perm.canCreate(this)")
    public ResponseEntity<WorkflowDto> createWorkflow(
            @RequestBody WorkflowDto workflowDto) {
        return ResponseEntity.ok(workflowService.createWorkflow(workflowDto));
    }

    @PutMapping("/{workflowId}")
    @PreAuthorize("@perm.canUpdate(this)")
    public ResponseEntity<WorkflowDto> updateWorkflow(@PathVariable UUID workflowId,
            @RequestBody WorkflowDto workflowDto) {
        return ResponseEntity.ok(workflowService.updateWorkflow(workflowId, workflowDto));
    }

    @DeleteMapping("/{workflowId}")
    @PreAuthorize("@perm.canDelete(this)")
    public ResponseEntity<Void> deleteWorkflow(@PathVariable UUID workflowId) {
        workflowService.deleteWorkflow(workflowId);
        return ResponseEntity.ok().build();
    }

    /**
     * Familles de ressources sur lesquelles un circuit peut être ouvert.
     *
     * <p>Le front proposait une saisie libre pour ce champ, d'où des circuits configurés sur un
     * code de type documentaire ('PRO', 'ENR'…) qu'aucun service métier n'ouvre jamais. Cette
     * liste est la seule valable : à présenter en choix fermé.</p>
     */
    @GetMapping("/resource-types")
    public ResponseEntity<List<String>> getResourceTypes() {
        return ResponseEntity.ok(TypeRessource.valeursAutorisees());
    }

    @GetMapping("/type/{documentType}")
    public ResponseEntity<Page<WorkflowDto>> getWorkflowsByType(@PathVariable String documentType,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(workflowService.getWorkflowsByType(documentType, pageable));
    }

    /**
     * Sélection déterministe du workflow actif pour un type : à utiliser à la place de
     * {@code /type/{documentType}} + "premier élément" côté services appelants.
     */
    @GetMapping("/type/{documentType}/active")
    public ResponseEntity<WorkflowDto> getActiveWorkflowByType(@PathVariable String documentType) {
        return ResponseEntity.ok(workflowService.getActiveWorkflowByType(documentType));
    }

    /**
     * Circuit à ouvrir pour un dossier, d'après sa famille et sa catégorie.
     *
     * <p>Un seul point d'entrée pour toute la règle : le circuit réservé à cette catégorie — le
     * circuit propre à un type de document, par exemple — et à défaut le circuit par défaut de la
     * famille. Les modules métier posent ainsi une seule question et ne rejouent pas la règle : deux
     * implémentations auraient fini par ne plus dire la même chose.</p>
     *
     * <p>{@code cible} omise revient à demander le circuit par défaut, ce que fait
     * {@code /type/{famille}/active}. Répond 404 quand ni l'un ni l'autre n'existe.</p>
     */
    @GetMapping("/actif")
    public ResponseEntity<WorkflowDto> circuitAOuvrir(
            @RequestParam("famille") String famille,
            @RequestParam(value = "cible", required = false) String cible) {
        return ResponseEntity.ok(workflowService.circuitPourFamilleEtCible(famille, cible));
    }

    @GetMapping("/{workflowId}")
    public ResponseEntity<WorkflowDto> getWorkflowById(@PathVariable UUID workflowId) {
        return ResponseEntity.ok(workflowService.getWorkflowById(workflowId));
    }

    /**
     * Dernière instance de circuit d'une ressource.
     *
     * <p>Gardée comme l'historique : elle porte les valeurs saisies à chaque étape, leur auteur et
     * leur date. Ouverte jusqu'ici à quiconque était authentifié, elle livrait ces saisies pour
     * n'importe quel identifiant de dossier — y compris à un compte sans aucun droit métier. Voir
     * {@link #GARDE_DE_LECTURE}.</p>
     */
    @PreAuthorize(GARDE_DE_LECTURE)
    @GetMapping("/instances/{resourceId}")
    public ResponseEntity<WorkflowInstanceDto> getLastValidationInstance(@PathVariable UUID resourceId) {
        WorkflowInstanceDto instance = workflowService.getLastValidationInstance(resourceId);
        return instance != null ? ResponseEntity.ok(instance) : ResponseEntity.notFound().build();
    }

    /** État complet d'une ressource, saisies comprises : même garde que l'historique. */
    @PreAuthorize(GARDE_DE_LECTURE)
    @GetMapping("/instances/{resourceId}/state")
    public ResponseEntity<WorkflowStateDto> getWorkflowState(@PathVariable UUID resourceId) {
        WorkflowStateDto state = workflowService.getWorkflowStateForResource(resourceId);
        if (state == null) {
            state = WorkflowStateDto.builder()
                    .allowedActions(java.util.Collections.emptyList())
                    .build();
        }
        return ResponseEntity.ok(state);
    }

    /**
     * États de plusieurs ressources en un seul appel, pour l'affichage d'une liste : sans cela,
     * une page de N documents déclenchait N requêtes. Même garde que l'état d'une seule ressource :
     * le lot ne doit pas être le moyen de contourner celle-ci.
     */
    @PreAuthorize(GARDE_DE_LECTURE)
    @PostMapping("/instances/states")
    public ResponseEntity<java.util.Map<UUID, WorkflowStateDto>> getWorkflowStates(
            @RequestBody List<UUID> resourceIds) {
        return ResponseEntity.ok(workflowService.getWorkflowStatesForResources(resourceIds));
    }

    /**
     * Où en est chacune des ressources citées — non engagée, en cours, terminée — et rien d'autre.
     *
     * <p>Destiné aux tableaux de bord, qui comptent des dossiers sans en afficher aucun : leur
     * rendre l'état complet aurait fait payer, pour un simple total, le prix d'une page de fiches.
     * Deux requêtes, quel que soit le nombre de dossiers.</p>
     *
     * <p>C'est ce qui permet à un module de compter ses dossiers clos ou jamais soumis sans nommer
     * d'étape : la règle reste au circuit, elle ne se recopie pas ailleurs.</p>
     *
     * <p>Gardé comme les états : moins bavard, il dit tout de même, pour n'importe quel
     * identifiant, si un dossier existe au circuit et où il en est.</p>
     */
    @PreAuthorize(GARDE_DE_LECTURE)
    @PostMapping("/instances/avancement")
    public ResponseEntity<java.util.Map<UUID, AvancementCircuit>> avancementDesRessources(
            @RequestBody List<UUID> resourceIds) {
        return ResponseEntity.ok(workflowService.avancementDesRessources(resourceIds));
    }

    /**
     * Les dossiers d'une famille que l'appelant a ouverts et qui ne sont pas arrivés, chacun avec
     * son avancement.
     *
     * <p>Pendant de {@code /instances/mine}, qui dit ce qu'il a à décider : celui-ci dit ce qu'il
     * a déposé et qui attend. Les deux ensemble donnent à l'accueil ses pastilles sans qu'aucun
     * module ait à nommer un statut de brouillon.</p>
     */
    @GetMapping("/instances/miennes")
    public ResponseEntity<java.util.Map<UUID, AvancementCircuit>> mesDossiersOuverts(
            @RequestParam("resourceType") String resourceType) {
        return ResponseEntity.ok(workflowService.mesDossiersOuverts(resourceType));
    }

    /**
     * Ressources d'une famille sur lesquelles l'appelant a une décision à prendre.
     *
     * <p>Destiné aux listes « à traiter » des modules métier : c'est le circuit qui sait qui peut
     * agir, un module qui le déduirait de son propre état de dossier afficherait des dossiers que
     * le moteur refuse ensuite de faire avancer.</p>
     *
     * <p>Rendue en liste, sans borne, pour les appelants de service (support-service et
     * amelioration-service la consomment par Feign) ; l'écran paginé lit
     * {@code /instances/mine/pagine}.</p>
     */
    @GetMapping("/instances/mine")
    public ResponseEntity<List<UUID>> ressourcesADecider(@RequestParam("resourceType") String resourceType) {
        return ResponseEntity.ok(workflowService.ressourcesADeciderParLAppelant(resourceType));
    }

    /**
     * La liste « à traiter » de l'appelant, page par page.
     *
     * <p>Le moteur calcule la sélection complète avant d'en rendre la fenêtre demandée : le filtre
     * « que puis-je décider » ne se pousse pas en base. La page porte donc sur le résultat.</p>
     */
    @GetMapping("/instances/mine/pagine")
    public ResponseEntity<Page<UUID>> ressourcesADeciderPagines(
            @RequestParam("resourceType") String resourceType,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(workflowService.ressourcesADeciderParLAppelant(resourceType, pageable));
    }

    /**
     * Combien de dossiers attendent l'appelant, étape par étape.
     *
     * <p>Le compteur que {@code /instances/mine} ne savait pas donner : la liste des identifiants
     * obligeait l'appelant à redemander l'état de chacun pour les regrouper, soit une requête par
     * ligne affichée.</p>
     *
     * <p>Les clés sont les libellés que l'éditeur a donnés aux étapes : aucune n'est nommée dans le
     * code, ni ici ni dans le service. Le compte ne porte que sur ce que l'appelant peut décider,
     * portée et habilitation déjà appliquées par le moteur.</p>
     *
     * <p><b>Les identifiants, et non leur nombre.</b> Le compte appartient au module appelant :
     * lui seul sait quels dossiers existent encore, et le moteur qui comptait pour lui annonçait
     * des dossiers supprimés que la liste « à traiter » n'affichait pas. Voir
     * {@link WorkflowService#dossiersADeciderParEtape}.</p>
     *
     * <p>Rendue nue : {@code GlobalResponseHandler} l'enveloppe, et le décodeur Feign des services
     * appelants en réextrait {@code data}. L'envelopper ici aussi ferait décoder l'enveloppe comme
     * s'il s'agissait de la carte, et l'appelant recevrait un objet vide sans la moindre erreur.
     * Une carte n'est pas paginée : rien n'oblige à la protéger comme les {@code List}.</p>
     */
    @GetMapping("/instances/mine/par-etape")
    public ResponseEntity<java.util.Map<String, List<UUID>>> mesDossiersParEtape(
            @RequestParam("resourceType") String resourceType) {
        return ResponseEntity.ok(workflowService.dossiersADeciderParEtape(resourceType));
    }

    /**
     * Faits connus, à proposer dans l'éditeur de circuits.
     *
     * <p>Enveloppé explicitement : {@code GlobalResponseHandler} pagine d'office toute réponse de
     * type {@code List}, et le sélecteur de l'éditeur recevrait un objet paginé là où il attend un
     * tableau.</p>
     */
    @GetMapping("/faits")
    public ResponseEntity<ApiResponse<List<String>>> faitsConnus() {
        return ResponseEntity.ok(ApiResponse.success(workflowService.faitsConnus()));
    }

    /**
     * Redésigne le titulaire d'un dossier en cours.
     *
     * <p>Appelé de service à service, quand le module métier change la personne qui répond du
     * dossier hors d'une décision de circuit. Les deux doivent dire la même chose, sans quoi l'étape
     * reste ouverte à celui qui n'en répond plus.</p>
     *
     * <p>Réservé aux services : un utilisateur qui pourrait se désigner titulaire s'ouvrirait
     * lui-même les étapes réservées au titulaire.</p>
     */
    @PreAuthorize("@perm.appelDeService()")
    @PutMapping("/instances/{resourceId}/titulaire")
    public ResponseEntity<Void> designerTitulaire(
            @PathVariable UUID resourceId,
            @RequestParam(value = "titulaireId", required = false) String titulaireId) {
        workflowService.designerTitulaire(resourceId, titulaireId);
        return ResponseEntity.ok().build();
    }

    /**
     * Prend la même décision sur plusieurs dossiers.
     *
     * <p>Rend un compte rendu par dossier, et non un simple succès : le moteur juge chacun pour
     * lui-même, et une partie de la sélection peut être refusée — habilitation manquante, étape
     * changée depuis l'affichage de la liste, champ requis absent. Le code de retour reste 200 :
     * un refus partiel n'est pas une erreur de la demande, c'est son résultat.</p>
     */
    @PostMapping("/decisions-groupees")
    public ResponseEntity<List<ResultatDecisionDto>> deciderEnLot(
            @RequestParam("decision") StepDecision decision,
            @RequestParam("resourceIds") List<UUID> resourceIds,
            @RequestBody(required = false) WorkflowValidationRequestDto request) {
        return ResponseEntity.ok(workflowService.deciderEnLot(resourceIds, decision, request));
    }

    /**
     * Traçabilité du circuit d'une ressource : décisions, auteurs, commentaires, valeurs saisies.
     *
     * <p>Rendue en liste, sans borne, pour les appelants de service (amelioration-service la
     * consomme par Feign pour ses visas de clôture) ; l'écran paginé lit
     * {@code /instances/{resourceId}/history/pagine}.</p>
     */
    @PreAuthorize("@perm.appelDeService() or @perm.canRead(this)")
    @GetMapping("/instances/{resourceId}/history")
    public ResponseEntity<List<ValidationHistoryDto>> getValidationHistory(
            @PathVariable UUID resourceId) {
        return ResponseEntity.ok(workflowService.getValidationHistory(resourceId));
    }

    /** La traçabilité d'une ressource, page par page : les décisions se lisent feuille par feuille. */
    @PreAuthorize("@perm.appelDeService() or @perm.canRead(this)")
    @GetMapping("/instances/{resourceId}/history/pagine")
    public ResponseEntity<Page<ValidationHistoryDto>> historiqueDesDecisions(
            @PathVariable UUID resourceId,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(workflowService.historiqueDesDecisions(resourceId, pageable));
    }

    /**
     * Ouvre un circuit sur un dossier.
     *
     * <p><b>Réservé aux modules métier.</b> {@code titulaireId} et {@code structureId} viennent de
     * la requête : laissé ouvert au navigateur, ce point d'entrée permettait à n'importe qui
     * d'ouvrir un circuit sur un dossier existant — dont le circuit est clos, par exemple — en s'y
     * inscrivant créateur et titulaire, dans la structure de son choix, puis d'en franchir les
     * étapes réservées au titulaire jusqu'au rappel qui fait avancer le module.</p>
     *
     * <p>Il ne pouvait pas pour autant être réservé à {@code @perm.appelDeService()} : support-,
     * amelioration- et planification-service l'appellent <b>dans la requête de l'utilisateur</b>,
     * sous son jeton relayé, et c'est ce qui fait de lui le créateur du dossier ({@code @CREATEUR}).
     * Ce sont eux qui nomment le titulaire et la structure — le responsable d'un plan d'action, le
     * pilote nommé du processus, le processus audité — après leurs propres contrôles. Le front, lui,
     * ne l'appelle jamais. D'où deux gardes :</p>
     * <ul>
     *   <li>la permission de lecture du circuit, comme ses autres points d'entrée
     *       ({@link #GARDE_DE_LECTURE}) ;</li>
     *   <li>le refus de tout appel qui arrive <b>par la passerelle</b> sans être un appel de
     *       service : c'est le chemin du navigateur, et lui seul — un appel Feign va droit au
     *       service. Voir {@link #arriveParLaPasserelle()}.</li>
     * </ul>
     */
    @PreAuthorize(GARDE_DE_LECTURE)
    @PostMapping("/initiate")
    public ResponseEntity<WorkflowInstanceDto> initiateWorkflow(
            @RequestParam("resourceId") UUID resourceId,
            @RequestParam("resourceType") String resourceType,
            @RequestParam("workflowId") UUID workflowId,
            @RequestParam(value = "titulaireId", required = false) String titulaireId,
            // Référence lisible du dossier (« NC-2026-014 ») : citée par les courriels d'étape.
            @RequestParam(value = "reference", required = false) String reference,
            // La structure que le dossier concerne, quand ce n'est pas celle du déclarant : une NC
            // relevée par un audit vise le processus audité. Absente, celle du déclarant.
            @RequestParam(value = "structureId", required = false) String structureId,
            // Le créateur, quand un service ouvre le circuit pour lui (reprise des écarts d'audit).
            // Refusé à tout autre appelant : un utilisateur n'ouvre un dossier qu'en son nom.
            @RequestParam(value = "auNomDe", required = false) String auNomDe) {

        if (arriveParLaPasserelle() && !perm.appelDeService()) {
            throw new com.qualiapproche.common.exception.BusinessException(
                    "Un circuit s'ouvre par le module du dossier, pas directement.",
                    org.springframework.http.HttpStatus.FORBIDDEN);
        }
        if (auNomDe == null || auNomDe.isBlank()) {
            return ResponseEntity.ok(workflowService.initiateWorkflow(
                    resourceId, resourceType, workflowId, titulaireId, reference, structureId));
        }
        if (!perm.appelDeService()) {
            throw new com.qualiapproche.common.exception.BusinessException(
                    "Seul un service ouvre un circuit au nom d'un autre.", org.springframework.http.HttpStatus.FORBIDDEN);
        }
        return ResponseEntity.ok(com.qualiapproche.common.utils.IdentiteDeleguee.pour(auNomDe, null, null,
                () -> workflowService.initiateWorkflow(resourceId, resourceType, workflowId, titulaireId,
                        reference, structureId)));
    }

    /**
     * Soumet un dossier au nom de son créateur : réservé aux services, et à l'étape du créateur.
     * Voir {@link WorkflowService#soumettrePourLeCreateur}.
     */
    @PreAuthorize("@perm.appelDeService()")
    @PostMapping("/soumettre-pour-le-createur/{resourceId}")
    public ResponseEntity<Void> soumettrePourLeCreateur(
            @PathVariable UUID resourceId,
            @RequestParam("auNomDe") String auNomDe,
            @RequestBody(required = false) WorkflowValidationRequestDto request) {

        workflowService.soumettrePourLeCreateur(resourceId, auNomDe, request);
        return ResponseEntity.ok().build();
    }

    /**
     * L'identité du décideur est celle du jeton, exclusivement.
     *
     * <p>Ces trois points d'entrée acceptaient un en-tête {@code X-User-Id} — jamais lu par le
     * service, qui juge et historise sur {@code SecurityUtils} — mais dont la seule présence
     * laissait croire qu'on pouvait décider au nom d'un autre. Retiré.</p>
     */
    @PostMapping("/validate/{resourceId}")
    public ResponseEntity<Void> validateStep(
            @PathVariable UUID resourceId,
            @RequestBody(required = false) WorkflowValidationRequestDto request) {

        workflowService.validateStep(resourceId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reject/{resourceId}")
    public ResponseEntity<Void> rejectStep(
            @PathVariable UUID resourceId,
            @RequestBody(required = false) WorkflowValidationRequestDto request) {

        workflowService.rejectStep(resourceId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/cloture/{resourceId}")
    public ResponseEntity<Void> clotureStep(
            @PathVariable UUID resourceId,
            @RequestBody(required = false) WorkflowValidationRequestDto request) {

        workflowService.clotureStep(resourceId, request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/execute/{resourceId}")
    public ResponseEntity<Void> executeTransition(
            @PathVariable UUID resourceId,
            @RequestParam("transitionCode") String transitionCode,
            @RequestBody(required = false) WorkflowValidationRequestDto request) {

        workflowService.executeDynamicTransition(resourceId, transitionCode, request);
        return ResponseEntity.ok().build();
    }

    /**
     * La requête a-t-elle été relayée par la passerelle — c'est-à-dire vient-elle du navigateur ?
     *
     * <p>La passerelle ajoute les en-têtes {@code X-Forwarded-*} à tout ce qu'elle relaie, et un
     * client ne peut pas les lui faire retirer. Un appel entre services ne les porte pas.</p>
     *
     * <p>Faute de ces en-têtes, l'appel est tenu pour un appel de service : c'est le cas sûr pour
     * les modules, et un appel direct au service suppose déjà d'être sur le réseau interne. Si un
     * mandataire placé devant ce service venait un jour à consommer ces en-têtes, la garde
     * cesserait d'opérer sans rien casser — d'où la recommandation de fermer aussi ce chemin à la
     * passerelle.</p>
     */
    private static boolean arriveParLaPasserelle() {
        if (!(org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                instanceof org.springframework.web.context.request.ServletRequestAttributes attributs)) {
            return false;
        }
        jakarta.servlet.http.HttpServletRequest requete = attributs.getRequest();
        return EN_TETES_DE_LA_PASSERELLE.stream().anyMatch(nom -> requete.getHeader(nom) != null);
    }
}
