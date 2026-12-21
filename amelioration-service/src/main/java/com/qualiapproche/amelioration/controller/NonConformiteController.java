package com.qualiapproche.amelioration.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import org.springframework.security.access.prepost.PreAuthorize;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.qualiapproche.common.dto.NcStats;
import com.qualiapproche.common.dto.NcEvolutionDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.dto.NotificationDto;
import com.qualiapproche.common.dto.NcCountsDto;
import com.qualiapproche.common.dto.NcDashboardDto;
import com.qualiapproche.common.dto.NcNotificationsResumeDto;
import com.qualiapproche.common.utils.LotsDuMoteur;
import com.qualiapproche.common.utils.PermissionsTableauDeBord;
import com.qualiapproche.common.enumeration.Etat;
import com.qualiapproche.common.enumeration.Status;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springdoc.core.annotations.ParameterObject;

import com.qualiapproche.amelioration.service.NonConformiteService;
import com.qualiapproche.amelioration.service.DeclarationRemonteeService;
import com.qualiapproche.amelioration.service.impl.AccesAuxDossiers;
import com.qualiapproche.common.dto.RemonteesDeClotureDto;
import com.qualiapproche.common.service.GenericService;
import com.qualiapproche.common.web.AbstractController;

import static com.qualiapproche.common.utils.ApiUrls.*;
import com.qualiapproche.amelioration.client.WorkflowClient;
import com.qualiapproche.amelioration.service.impl.FicheClotureNonConformiteService;
import com.qualiapproche.amelioration.service.impl.NotificationsDeLUtilisateurService;
import com.qualiapproche.amelioration.utils.EnTeteFichier;
import com.qualiapproche.common.dto.PlanActionDto;
import com.qualiapproche.common.dto.WorkflowStateDto;
import com.qualiapproche.common.response.ApiResponse;

@RestController
@RequestMapping(NON_CONFORMITE_ROOT_URL)
@RequiredArgsConstructor
@lombok.extern.slf4j.Slf4j
@Tag(name = "Non-Conformités", description = "Gestion des non-conformités, de leur création à leur validation")
@RequirePermissions(
        create = {"nc-write", "SUBMIT_NC", "TRAITEMENT_NC"},
        update = {"nc-write", "SUBMIT_NC", "TRAITEMENT_NC"},
        read = {"nc-read", "nc-write", "NC_READ", "CONSULTATION_NC", "SUBMIT_NC", "TRAITEMENT_NC"},
        delete = {"nc-write", "SUBMIT_NC", "TRAITEMENT_NC"},
        validate = {"nc-validate", "VALIDATION_RQ", "VALIDATION_CHEF"}
)
public class NonConformiteController extends AbstractController<NonConformiteDto> {

    private final NonConformiteService nonConformiteService;
    private final WorkflowClient workflowClient;
    private final FicheClotureNonConformiteService ficheClotureService;
    private final NotificationsDeLUtilisateurService notificationsService;
    private final DeclarationRemonteeService declarationRemonteeService;
    private final AccesAuxDossiers accesAuxDossiers;

    /**
     * La recherche est héritée : {@code POST /search} vient de {@link AbstractController},
     * qui la sert pour toutes les ressources cherchables. Le contrôleur n'a plus qu'à dire quel
     * service la remplit.
     *
     * <p>Elle remplace un filtrage qui se faisait dans le navigateur, sur la page déjà chargée :
     * cocher un processus ne retirait que des lignes de la page courante, les compteurs annonçaient
     * un total qui ne correspondait à rien, et les dossiers des pages suivantes restaient invisibles
     * quel que soit le filtre posé.</p>
     */
    @Override
    protected GenericService<NonConformiteDto> recherche() {
        return nonConformiteService;
    }

    /**
     * Édite la fiche récapitulative d'une non-conformité clôturée, en PDF.
     *
     * <p>Identification du dossier, constat, tableau des plans d'action et visas de chaque niveau
     * du circuit avec leur appréciation. Refusée en 409 tant que le dossier n'est pas clôturé :
     * avant la fin du circuit, le document mentirait dès la décision suivante.</p>
     */
    @Operation(summary = "Éditer la fiche de clôture",
            description = "Rend la fiche PDF d'une non-conformité clôturée : identification, constat, "
                    + "plans d'action et visas du circuit. 409 si le dossier n'est pas clôturé.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/fiche-cloture")
    public ResponseEntity<Resource> editerFicheCloture(@PathVariable UUID id) {
        FicheClotureNonConformiteService.FicheEditee fiche = ficheClotureService.editer(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, EnTeteFichier.attachement(fiche.nomDeFichier()))
                .contentType(MediaType.APPLICATION_PDF)
                .body(new ByteArrayResource(fiche.contenu()));
    }

    /**
     * Enregistre une non-conformité, et la soumet au pilote si l'agent le demande.
     *
     * <p>Enregistrer et soumettre étaient deux visites séparées : l'agent décrivait son constat,
     * quittait l'écran, puis devait retrouver son dossier dans une liste pour le soumettre — alors
     * même que, neuf fois sur dix, il n'avait rien à y ajouter. Le brouillon garde tout son sens
     * pour qui veut relire ou compléter sa description plus tard ; il ne doit simplement plus être
     * un passage obligé.</p>
     *
     * @param soumettre {@code true} pour soumettre dans la foulée au pilote du processus
     */
    @Operation(summary = "Créer une non-conformité",
            description = "Initialise une nouvelle non-conformité, en brouillon ou soumise d'emblée")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/create")
    public ResponseEntity<NonConformiteDto> createNonConformite(
            @RequestBody NonConformiteDto dto,
            @RequestParam(value = "soumettre", defaultValue = "false") boolean soumettre) throws IOException {
        NonConformiteDto createdNonConformite = nonConformiteService.createNonConformite(dto);
        if (soumettre) {
            // Deux gestes, et non un seul : l'enregistrement doit être committé avant que le circuit
            // ne soit franchi, faute de quoi le moteur reviendrait interroger ce service à propos
            // d'un dossier que sa transaction n'a pas encore rendu visible.
            return ResponseEntity.ok(nonConformiteService.soumettre(createdNonConformite.getId()));
        }
        return ResponseEntity.ok(createdNonConformite);
    }

    /**
     * Soumet au pilote du processus une déclaration restée en brouillon.
     *
     * <p>Pendant de l'option de soumission immédiate, pour l'agent qui a préféré relire son constat
     * avant de l'envoyer : c'est le même geste, joué plus tard. La décision passe par le moteur,
     * qui vérifie que l'appelant est bien l'auteur du dossier.</p>
     */
    @Operation(summary = "Soumettre une non-conformité",
            description = "Fait franchir au brouillon l'étape de soumission, vers le pilote du processus")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/soumettre")
    public ResponseEntity<NonConformiteDto> soumettre(@PathVariable UUID id) {
        return ResponseEntity.ok(nonConformiteService.soumettre(id));
    }

    /*-----------------------------------------------------------------------/
    /               Méthode de modification d'une non conformité             /
    /-----------------------------------------------------------------------*/

    @Operation(summary = "Modifier une non-conformité", description = "Met à jour les informations d'une non-conformité existante par son ID")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping(UPDATE_NON_CONFORMITE_PROCESSUS)
    public ResponseEntity<NonConformiteDto> updateNonConformite(@PathVariable UUID id,
            @RequestBody NonConformiteDto dto) throws IOException {
        return ResponseEntity.ok(nonConformiteService.updateNonConformite(id, dto));
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping(UPDATE_MANY_NON_CONFORMITE_PROCESSUS)
    public ResponseEntity<List<NonConformiteDto>> updateManyNonConformite(@RequestBody List<NonConformiteDto> dtos)
            throws IOException {
        return ResponseEntity.ok(nonConformiteService.updateNonConformites(dtos));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ALL_CONFORMITE_IMPUTED)
    public ResponseEntity<Page<NonConformiteDto>> getNonConformiteByUserId(@PathVariable Etat etapeTraitement,
            @PathVariable String userId, @ParameterObject Pageable pageable) throws IOException {
        return ResponseEntity.ok(avecEtatDuCircuit(nonConformiteService.findImupted(userId, etapeTraitement, pageable)));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_NON_CONFORMITE_BY_ETAT_AND_STRUCTORIGIN)
    public ResponseEntity<Page<NonConformiteDto>> getNonConformitesByEtatAndOrigineId(
            @PathVariable Etat etapeTraitement, @PathVariable String structureId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(avecEtatDuCircuit(
                nonConformiteService.getNonConformitesByEtatAndStructureOrigine(etapeTraitement, structureId, pageable)));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_NON_CONFORMITE_BY_ETAT_AND_STRUCTSOUMISSION)
    public ResponseEntity<Page<NonConformiteDto>> getNonConformitesByEtatAndStructureSoumission(
            @PathVariable Etat etapeTraitement, @PathVariable String structureId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(
                avecEtatDuCircuit(nonConformiteService.getNonConformitesByEtatAnStructure(etapeTraitement, structureId, pageable)));
    }

    /*-----------------------------------------------------------------------/
    /               Méthode de création d'une NonConformité                  /
    /-----------------------------------------------------------------------
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(CREATE_NON_CONFORMITE)
    public ResponseEntity<NonConformiteDto> create(@RequestBody NonConformiteDto nonConformiteDto) {
        NonConformiteDto nonConformite = nonConformiteService.create(nonConformiteDto);
        return new ResponseEntity<>(nonConformite, HttpStatus.OK);
    }  */

    /*-----------------------------------------------------------------------/
    /              Méthode de mise à jour d'une NonConformite                /
    /-----------------------------------------------------------------------*/
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping(UPDATE_NON_CONFORMITE)
    public ResponseEntity<NonConformiteDto> update(@RequestBody NonConformiteDto nonConformiteDto) {
        NonConformiteDto nonConformite = nonConformiteService.update(nonConformiteDto);
        return new ResponseEntity<>(nonConformite, HttpStatus.OK);
    }



    /*-----------------------------------------------------------------------/
    /      Méthode de récupération de toutes les NonConformités              /
    /-----------------------------------------------------------------------*/
    @Operation(summary = "Lister toutes les non-conformités", description = "Récupère la liste complète des non-conformités enregistrées")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ALL_NON_CONFORMITE)
    public ResponseEntity<Page<NonConformiteDto>> allNonConformites(@ParameterObject Pageable pageable) {
        return new ResponseEntity<>(avecEtatDuCircuit(nonConformiteService.allNonConformites(pageable)), HttpStatus.OK);
    }
    /*-----------------------------------------------------------------------/
    /      Méthode de récupération de NonConformités par Etat                /
    /-----------------------------------------------------------------------*/

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_ETAT_BAY_NON_CONFORMITE)
    public Page<NonConformiteDto> getNonConformitesByEtat(@PathVariable Etat etapeTraitement, @ParameterObject Pageable pageable) {
        return avecEtatDuCircuit(nonConformiteService.getNonConformitesByEtatNonConformite(etapeTraitement, pageable));
    }

    /**
     * Les non-conformités que l'appelant a à traiter — et elles seules.
     *
     * <p>Les écrans de traitement affichaient toutes les non-conformités portant un état donné :
     * un utilisateur voyait les dossiers des autres structures, les ouvrait, et se heurtait au
     * refus du moteur au moment de décider. C'est le circuit qui désigne les dossiers, puisque
     * c'est lui qui porte l'habilitation de chaque étape.</p>
     *
     * <p>L'état du circuit accompagne chaque ligne : la fiche a besoin des actions ouvertes pour
     * les afficher, et les demander une par une aurait multiplié les requêtes autant que de
     * lignes.</p>
     */
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/a-traiter")
    @Operation(summary = "Non-conformités sur lesquelles l'appelant peut décider")
    public ResponseEntity<Page<NonConformiteDto>> aTraiter(@ParameterObject Pageable pageable) {
        return ResponseEntity.ok(avecEtatDuCircuit(nonConformiteService.aTraiterParLAppelant(pageable)));
    }

    /**
     * Joint à chaque ligne l'état de son circuit.
     *
     * <p>Sans lui, la fiche ouverte depuis une liste n'a pas d'{@code workflowState} et n'affiche
     * aucune action : elle ne le recevait que du point d'entrée « par identifiant », que les écrans
     * de traitement n'appellent pas.</p>
     *
     * <p>Un appel par lot, et non un par ligne : demander l'état dossier par dossier multipliait
     * les requêtes autant que de lignes affichées.</p>
     *
     * <p>Le moteur indisponible n'empêche pas de consulter la liste : elle s'affiche sans ses
     * actions, ce qui vaut mieux qu'un écran en échec.</p>
     */
    private Page<NonConformiteDto> avecEtatDuCircuit(Page<NonConformiteDto> page) {
        // Les actions correctives de chaque dossier sont demandées dans le même lot. La fiche est
        // ouverte depuis la ligne de la liste, sans relecture : sans leur état, ses actions
        // correctives s'affichaient sans aucune décision offerte, quel que soit le rôle de celui
        // qui la regardait. Un aller-retour de plus par dossier aurait coûté bien davantage.
        List<UUID> identifiants = new java.util.ArrayList<>(page.getContent().stream()
                .map(NonConformiteDto::getId)
                .filter(java.util.Objects::nonNull)
                .toList());
        page.getContent().stream()
                .map(NonConformiteDto::getPlanActions)
                .filter(java.util.Objects::nonNull)
                .flatMap(List::stream)
                .map(PlanActionDto::getId)
                .filter(java.util.Objects::nonNull)
                .forEach(identifiants::add);

        if (identifiants.isEmpty()) {
            return page;
        }

        Map<UUID, WorkflowStateDto> etats = new java.util.HashMap<>();
        for (int debut = 0; debut < identifiants.size(); debut += LotsDuMoteur.TAILLE_MAX) {
            List<UUID> lot = identifiants.subList(debut, Math.min(debut + LotsDuMoteur.TAILLE_MAX, identifiants.size()));
            try {
                Map<UUID, WorkflowStateDto> reponse =
                        workflowClient.getWorkflowStates(lot);
                if (reponse != null) {
                    etats.putAll(reponse);
                }
            } catch (Exception e) {
                log.warn("États de circuit indisponibles pour {} non-conformité(s) de cette page : {}",
                        lot.size(), e.getMessage());
            }
        }

        page.getContent().forEach(nc -> {
            nc.setWorkflowState(etats.get(nc.getId()));
            if (nc.getPlanActions() != null) {
                nc.getPlanActions().forEach(plan -> plan.setWorkflowState(etats.get(plan.getId())));
            }
        });
        return page;
    }

    /*-----------------------------------------------------------------------/
    /       Méthode de récupération d'une NonConformité par son ID           /
    /-----------------------------------------------------------------------*/
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(GET_NON_CONFORMITE_BY_ID)
    public ResponseEntity<NonConformiteDto> getNonConformiteById(@PathVariable UUID id) {
        NonConformiteDto nonConformite = nonConformiteService.getNonConformiteById(id);
        nonConformite.setRemontees(declarationRemonteeService.lire(id));
        nonConformite.setWorkflowState(etatWorkflow(id));
        joindreLEtatDesPlans(nonConformite);
        return new ResponseEntity<>(nonConformite, HttpStatus.OK);
    }

    @Operation(summary = "Lire les risques et opportunités déclarés à la clôture")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/remontees")
    public ResponseEntity<RemonteesDeClotureDto> lireLesRemontees(@PathVariable UUID id) {
        accesAuxDossiers.exigerLaNonConformite(id);
        return ResponseEntity.ok(declarationRemonteeService.lire(id));
    }

    @Operation(summary = "Enregistrer les risques et opportunités avant la clôture",
            description = "Enregistre le brouillon sans le publier. Le retour du circuit publie les déclarations "
                    + "quand la clôture est franchie, après validation de la réponse obligatoire.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}/remontees")
    public ResponseEntity<RemonteesDeClotureDto> enregistrerLesRemontees(
            @PathVariable UUID id, @RequestBody RemonteesDeClotureDto saisie) {
        accesAuxDossiers.exigerLaNonConformite(id);
        return ResponseEntity.ok(declarationRemonteeService.enregistrer(id, saisie));
    }

    /**
     * Joint à chaque plan d'action de la fiche l'état de son propre circuit.
     *
     * <p>La fiche n'affichait que {@code workflowStatus}, recopié sur le plan au fil des rappels du
     * moteur : elle disait où le plan était passé, non où il en est. Celui qui doit apprécier
     * l'efficacité des actions pour clore le dossier a besoin de la seconde information.</p>
     *
     * <p>Un seul appel pour toute la fiche, et une indisponibilité du moteur laisse la fiche
     * lisible — les plans s'affichent alors avec la valeur recopiée.</p>
     */
    private void joindreLEtatDesPlans(NonConformiteDto nonConformite) {
        List<PlanActionDto> plans = nonConformite.getPlanActions();
        if (plans == null || plans.isEmpty()) {
            return;
        }
        List<UUID> identifiants = plans.stream()
                .map(PlanActionDto::getId)
                .filter(java.util.Objects::nonNull)
                .toList();
        if (identifiants.isEmpty()) {
            return;
        }
        try {
            Map<UUID, WorkflowStateDto> etats =
                    workflowClient.getWorkflowStates(identifiants);
            if (etats != null) {
                plans.forEach(plan -> plan.setWorkflowState(etats.get(plan.getId())));
            }
        } catch (Exception e) {
            log.warn("États de circuit indisponibles pour les plans d'action de la non-conformité {} : {}",
                    nonConformite.getId(), e.getMessage());
        }
    }

    /**
     * Étape courante et actions autorisées pour l'utilisateur appelant, à l'image de ce que fait
     * déjà le service documentaire : sans cette information, les écrans de non-conformité ne
     * disposaient d'aucun moyen d'afficher les actions du circuit de validation.
     *
     * <p>Une indisponibilité du service de workflow ne doit pas empêcher la consultation de la
     * non-conformité : l'état est alors simplement absent.</p>
     */
    private WorkflowStateDto etatWorkflow(UUID resourceId) {
        try {
            return workflowClient.getWorkflowState(resourceId);
        } catch (Exception e) {
            log.warn("État du workflow indisponible pour la non-conformité {} : {}", resourceId, e.getMessage());
            return null;
        }
    }

    /*-----------------------------------------------------------------------/
    /                Méthode de suppression d'une NonConformité              /
    /-----------------------------------------------------------------------*/
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping(DELETE_NON_CONFORMITE)
    public void deleteById(@PathVariable UUID id) {
        nonConformiteService.delete(id);
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/publish")
    public ResponseEntity<Page<NonConformiteDto>> getAllPublish(@RequestParam(required = false) Status status,
            @RequestParam(required = false) String id, @ParameterObject Pageable pageable) {
        Page<NonConformiteDto> nonConformiteDtos = nonConformiteService.findAll(status, id, pageable);
        return ResponseEntity.ok(nonConformiteDtos);
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<NonConformiteDto>> getAll(@RequestParam(required = false) Status status,
            @RequestParam(required = false) String id, @ParameterObject Pageable pageable) {
        Page<NonConformiteDto> nonConformiteDtos = nonConformiteService.findAll(status, id, pageable);
        return ResponseEntity.ok(nonConformiteDtos);
    }

    @PreAuthorize("@perm.canDelete(this)")
    @PutMapping(path = "delete-multiple")
    public ResponseEntity<Void> deleteMultiple(@RequestBody List<NonConformiteDto> nonConformiteDtos) {
        nonConformiteService.deleteMultiple(nonConformiteDtos);
        return ResponseEntity.ok().build();
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/count-by-status/{id}")
    public ResponseEntity<List<NcStats>> getCountByStatus(@PathVariable String id) {
        return ResponseEntity.ok(nonConformiteService.getNcStats(id));
    }



    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/stats/nf-struct/{annee}")
    public ResponseEntity<Map<String, Long>> statStruct(@PathVariable int annee) {

        return ResponseEntity.ok(nonConformiteService.getNonConformiteStatsByStructure(annee));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/stats/nf/{annee}")
    public ResponseEntity<Map<String, Map<String, Long>>> statMensuel(@PathVariable int annee) {
        return ResponseEntity.ok(nonConformiteService.getStatsParAnnee(annee));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/stats/nf/status/{annee}")
    public ResponseEntity<Map<String, Map<String, Map<String, Long>>>> statMensuelWithStatus(@PathVariable int annee) {
        return ResponseEntity.ok(nonConformiteService.getStatsDetailleesParAnnee(annee));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/stats/nf/status/{annee}/service/{id}")
    public ResponseEntity<Map<String, Map<String, Map<String, Long>>>> statMensuelWithServiceStatus(
            @PathVariable int annee, @PathVariable String id) {
        return ResponseEntity.ok(nonConformiteService.getStatsDetailleesServiceParAnnee(annee, id));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/stats/nf/status/{annee}/{id}")
    public ResponseEntity<Map<String, Map<String, Long>>> statService(@PathVariable int annee,
            @PathVariable String id) {
        return ResponseEntity.ok(nonConformiteService.getStatsMensuellesParService(annee, id));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("get/numero/{numero}")
    public ResponseEntity<NonConformiteDto> getNonConformiteByNumeroRef(@PathVariable String numero) {
        return ResponseEntity.ok(nonConformiteService.getByNumeroRef(numero));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("structure/{id}")
    public ResponseEntity<Page<NonConformiteDto>> getAllByStructure(@PathVariable String id, @ParameterObject Pageable pageable) {
        Page<NonConformiteDto> nonConformiteDtos =
                avecEtatDuCircuit(nonConformiteService.getNonConformitesByStructure(id, pageable));
        return ResponseEntity.ok(nonConformiteDtos);
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping(path = "/stats/nf/niveau/{annee}/service/{id}")
    public ResponseEntity<Map<String, Map<String, Map<String, Long>>>> statsMajeur(@PathVariable int annee,
            @PathVariable String id) {
        return ResponseEntity.ok(nonConformiteService.getStatsNiveauParAnnee(annee, id));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/all/structure/{id}")
    public ResponseEntity<Page<NonConformiteDto>> getAllByStructu(@PathVariable String id, @ParameterObject Pageable pageable) {
        Page<NonConformiteDto> nonConformiteDtos = nonConformiteService.findAllByStructure(id, pageable);
        return ResponseEntity.ok(nonConformiteDtos);
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/initiateur/{id}")
    public ResponseEntity<Page<NonConformiteDto>> getAllByInitiator(@PathVariable String id, @ParameterObject Pageable pageable) {
        Page<NonConformiteDto> nonConformiteDtos = nonConformiteService.findAllByInitiator(id, pageable);
        return ResponseEntity.ok(nonConformiteDtos);
    }


    // --- User specific lists ---

    @Operation(summary = "NC créées par l'utilisateur",
            description = "Récupère toutes les NC actives (Brouillon, Publié, En cours) créées par l'utilisateur")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/user/{userId}")
    public ResponseEntity<Page<NonConformiteDto>> getNCByUser(@PathVariable String userId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(avecEtatDuCircuit(nonConformiteService.findByUser(userId, pageable)));
    }

    @Operation(summary = "NC imputées à l'utilisateur", description = "Récupère toutes les NC qui ont été assignées à cet utilisateur")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/user/{userId}/imputed")
    public ResponseEntity<Page<NonConformiteDto>> getImputedNCByUser(@PathVariable String userId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(avecEtatDuCircuit(nonConformiteService.findImputedByUser(userId, pageable)));
    }

    @Operation(summary = "NC archivées par l'utilisateur", description = "Récupère uniquement les NC archivées par cet utilisateur")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/user/{userId}/archived")
    public ResponseEntity<Page<NonConformiteDto>> getArchivedNCByUser(@PathVariable String userId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(nonConformiteService.findArchivedByUser(userId, pageable));
    }

    /**
     * Ce qui attend l'appelant, calculé à l'instant où il le demande.
     *
     * <p>Sans paramètre : la question ne se pose que pour soi. L'ancien comptage voisin prend un
     * identifiant dans son chemin, si bien que chacun peut lire la charge d'un autre ; ici c'est le
     * jeton qui désigne le destinataire, et lui seul.</p>
     *
     * <p>Enveloppé explicitement : {@code GlobalResponseHandler} pagine d'office toute réponse de
     * type {@code List}, à dix éléments, et la cloche aurait reçu une enveloppe paginée au lieu de
     * son tableau.</p>
     *
     * <p>Sans habilitation propre, au-delà de l'authentification, et pour deux raisons. La ligne ne
     * révèle que ce que l'appelant a lui-même à faire : le moteur a déjà tranché ce qu'il peut
     * décider, et ses brouillons sont les siens. Et la passerelle assemble cette liste avec celles
     * des autres modules par un appel direct, qui ne porte pas l'en-tête de permissions — exiger
     * une permission ici aurait rendu la cloche vide pour tout le monde, en 403 silencieux.</p>
     */
    @Operation(summary = "Ce que l'utilisateur connecté a en attente",
            description = "Lignes de la cloche, recalculées à chaque appel et jamais conservées")
    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<List<NotificationDto>>> notifications() {
        return ResponseEntity.ok(ApiResponse.success(notificationsService.pourLAppelant()));
    }

    /**
     * Les mêmes attentes en nombres, pour les pastilles de l'accueil.
     *
     * <p>L'écran recomposait ces totaux en relisant les lignes de la cloche une à une, et comptait
     * deux fois un plan à la fois ouvert à sa décision et pressé par son échéance. Sans
     * habilitation propre, pour les mêmes raisons que la cloche : rien n'y est révélé que le
     * travail de l'appelant lui-même.</p>
     */
    @Operation(summary = "Ce que l'utilisateur connecté a en attente, en nombres",
            description = "Trois files qui ne se recoupent pas, et leur somme")
    @GetMapping("/notifications/resume")
    public ResponseEntity<NcNotificationsResumeDto> resumeDesNotifications() {
        return ResponseEntity.ok(notificationsService.resume());
    }

    @Operation(summary = "Nombres de NC pour les pastilles", description = "Renvoie les comptes (brouillons, imputées, archivées) pour l'utilisateur")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/user/{userId}/counts")
    public ResponseEntity<NcCountsDto> getNCCountsByUser(@PathVariable String userId) {
        return ResponseEntity.ok(nonConformiteService.getCountsByUser(userId));
    }

    // --- Structure specific lists ---

    @Operation(summary = "NC par structure", description = "Toutes les NC liées à un service (en tant que Soumissionnaire ou Origine)")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/structure/{structureId}")
    public ResponseEntity<Page<NonConformiteDto>> getNCByStructure(@PathVariable String structureId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(avecEtatDuCircuit(nonConformiteService.findByStructure(structureId, pageable)));
    }

    @Operation(summary = "NC de tous les utilisateurs de la structure",
            description = "Récupère toutes les NC créées par n'importe quel agent de cette structure")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/structure/{structureId}/all-users")
    public ResponseEntity<Page<NonConformiteDto>> getNCByStructureAllUsers(@PathVariable String structureId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(avecEtatDuCircuit(nonConformiteService.findByStructureAllUsers(structureId, pageable)));
    }

    // --- Dashboard endpoints ---
    //
    // Trois portées, trois habilitations (cf. PermissionsTableauDeBord). Elles s'ajoutent à la
    // lecture des dossiers plutôt que de s'y substituer : « nc-read » donne accès aux dossiers que
    // l'appelant a le droit de voir, un tableau de bord en rend le dénombrement. Les deux se
    // confondaient, si bien que tout agent pouvait demander les chiffres de l'organisme entier.
    //
    // La permission dit ce que l'appelant peut consulter, jamais sur qui : la structure et la
    // personne regardées sont bornées par le service, seul endroit qui le garantisse.

    @Operation(summary = "Mes non-conformités à traiter, par étape",
            description = "Nombre de dossiers attendant l'appelant, regroupés par étape du circuit. "
                    + "Les clés sont les libellés des étapes tels que l'éditeur les a écrits — "
                    + "aucune n'est nommée dans le code. La portée est celle de l'appelant : le "
                    + "moteur ne retient qu'un dossier dont il peut franchir une transition, ce qui "
                    + "applique déjà l'habilitation de l'étape, la structure du dossier et les "
                    + "permissions de portée.")
    @PreAuthorize("@perm.detient('" + PermissionsTableauDeBord.PERSONNEL + "', '"
            + PermissionsTableauDeBord.STRUCTURE + "', '" + PermissionsTableauDeBord.ORGANISME + "')")
    @GetMapping("/dashboard/par-etape")
    public ResponseEntity<java.util.Map<String, Long>> mesNonConformitesParEtape() {
        return ResponseEntity.ok(nonConformiteService.mesNonConformitesParEtape());
    }

    @Operation(summary = "Tableau de bord de l'organisme",
            description = "Chiffres de toutes les structures. Réservé à la portée transverse.")
    @PreAuthorize("@perm.detient('" + PermissionsTableauDeBord.ORGANISME + "')")
    @GetMapping("/dashboard/rq")
    public ResponseEntity<NcDashboardDto> getDashboardRQ() {
        return ResponseEntity.ok(nonConformiteService.getDashboardRQ());
    }

    @Operation(summary = "Tableau de bord d'une structure",
            description = "Chiffres d'une structure. Bornée à celle de l'appelant, sauf portée globale.")
    @PreAuthorize("@perm.detient('" + PermissionsTableauDeBord.STRUCTURE + "')")
    @GetMapping("/dashboard/pilot/{structureId}")
    public ResponseEntity<NcDashboardDto> getDashboardPilot(@PathVariable String structureId) {
        return ResponseEntity.ok(nonConformiteService.getDashboardPilot(structureId));
    }

    @Operation(summary = "Tableau de bord d'un agent",
            description = "Chiffres des dossiers d'une personne. Borné à l'appelant, sauf portée globale.")
    @PreAuthorize("@perm.detient('" + PermissionsTableauDeBord.PERSONNEL + "')")
    @GetMapping("/dashboard/user/{userId}")
    public ResponseEntity<NcDashboardDto> getDashboardUser(@PathVariable String userId) {
        return ResponseEntity.ok(nonConformiteService.getDashboardUser(userId));
    }

    @Operation(summary = "Evolution des non-conformités",
            description = "Statistiques d'évolution des non-conformités filtrées par année, mois optionnel, et structure optionnelle")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/stats/evolution")
    public ResponseEntity<NcEvolutionDto> getNcEvolution(
            @RequestParam int annee,
            @RequestParam(required = false) Integer mois,
            @RequestParam(required = false) String structureId) {
        return ResponseEntity.ok(nonConformiteService.getNcEvolutionStats(annee, mois, structureId));
    }

    @Operation(summary = "NC par niveau", description = "Récupérer les NC en rapport avec une gravité ou niveau de NC")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/by-niveau/{niveauId}")
    public ResponseEntity<Page<NonConformiteDto>> getByNiveau(@PathVariable UUID niveauId, @ParameterObject Pageable pageable) {
        return ResponseEntity.ok(nonConformiteService.getNonConformitesByNiveau(niveauId, pageable));
    }

}
