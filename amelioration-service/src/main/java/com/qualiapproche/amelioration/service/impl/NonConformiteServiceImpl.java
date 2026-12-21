package com.qualiapproche.amelioration.service.impl;

import java.io.IOException;
import com.qualiapproche.amelioration.numerotation.NumerotationDesNonConformites;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.qualiapproche.common.dto.NcCountsDto;
import com.qualiapproche.common.dto.NcDashboardDto;
import com.qualiapproche.common.dto.NcEvolutionDto;
import com.qualiapproche.common.dto.NcStats;
import com.qualiapproche.common.dto.NonConformiteByStructDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.dto.PlanActionDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.amelioration.entities.NonConformite;
import com.qualiapproche.amelioration.entities.PlanAction;
import com.qualiapproche.amelioration.entities.mappers.NonConformiteMapper;
import com.qualiapproche.amelioration.entities.mappers.PlanActionMapper;
import com.qualiapproche.amelioration.repository.ActionRepository;
import com.qualiapproche.amelioration.repository.EfficaciteRepository;
import com.qualiapproche.amelioration.repository.NiveauNonConformiteRepository;
import com.qualiapproche.amelioration.repository.NonConformiteRepository;
import com.qualiapproche.amelioration.repository.PlanActionRepository;
import com.qualiapproche.amelioration.repository.TypeNonConformiteRepository;
import com.qualiapproche.common.enumeration.Etat;
import com.qualiapproche.common.enumeration.Status;
import com.qualiapproche.common.enumeration.TypeDemande;
import com.qualiapproche.common.enumeration.Circuit;
import com.qualiapproche.amelioration.client.ReferentielClient;
import com.qualiapproche.amelioration.client.WorkflowClient;
import com.qualiapproche.common.service.SendMailService;
import com.qualiapproche.common.base.Participants;
import com.qualiapproche.common.service.AbstractService;
import com.qualiapproche.common.enumeration.AvancementCircuit;
import com.qualiapproche.common.utils.LotsDuMoteur;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.SecurityUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import com.qualiapproche.amelioration.service.NonConformiteService;
import com.qualiapproche.amelioration.service.DeclarationRemonteeService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.function.Function;
import com.qualiapproche.amelioration.specification.NonConformiteSpecification;
import lombok.RequiredArgsConstructor;
import com.qualiapproche.amelioration.repository.PieceJointeRepository;
import com.qualiapproche.common.config.PermissionChecker;
import org.springframework.beans.factory.annotation.Value;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NonConformiteServiceImpl
        extends AbstractService<NonConformite, NonConformiteDto>
        implements NonConformiteService {

    /**
     * Nom du champ d'étape portant le document justificatif d'un rejet.
     *
     * <p>Il est déclaré sous ce nom sur les étapes de rejet du circuit de non-conformité
     * ({@code WorkflowDataInitializer}). Le nom est le seul repère commun entre le circuit et ce
     * service : les identifiants d'étapes diffèrent d'une installation à l'autre.</p>
     */
    private static final String CHAMP_DOC_REJET = "docRejet";

    /**
     * Champs d'étape désignant la structure à qui la non-conformité est confiée.
     *
     * <p>Le passage d'une structure à une autre s'écrivait par une mise à jour ordinaire du
     * dossier : rien ne disait qui l'avait décidé ni quand, et n'importe quel enregistrement
     * pouvait le défaire. Il arrive maintenant par le circuit, avec le reste de la décision.</p>
     */
    private static final String CHAMP_STRUCTURE_DESTINATAIRE_ID = "structureDestinataireId";

    /**
     * Champ d'étape désignant l'agent à qui la non-conformité est imputée.
     *
     * <p>L'imputation passait par une mise à jour du dossier ; elle est maintenant une décision du
     * circuit. Sans cette reprise, l'agent désigné aurait bien été habilité à traiter — le moteur
     * inscrit le titulaire sur l'instance — mais la non-conformité, elle, serait restée sans
     * imputé : elle n'aurait figuré dans aucune de ses listes, et aucun courriel ne l'aurait
     * nommé.</p>
     */
    private static final String CHAMP_AGENT_IMPUTE = "userImputId";

    /**
     * Champ d'étape par lequel le responsable qualité qualifie l'écart : action corrective, ou
     * correction.
     *
     * <p>Ce n'est pas une mention d'affichage : le circuit retenu commande les colonnes que le plan
     * d'action devra porter — une correction remet en conformité sans qu'on ait à rechercher la
     * cause, une action corrective ne vaut que par elle. Il arrive avec la décision qui oriente le
     * dossier, au moment même où le responsable qualité désigne le processus destinataire.</p>
     */
    private static final String CHAMP_CIRCUIT_TRAITEMENT = "circuitTraitement";

    private final NonConformiteRepository nonConformiteRepository;
    private final PieceJointeRepository pieceJointeRepository;
    private final NonConformiteMapper nonConformiteMapper;
    private final PlanActionMapper planActionMapper;
    private final TypeNonConformiteRepository typeNonConformiteRepository;
    private final ReferentielClient referentielClient;
    private final EfficaciteRepository efficaciteRepository;
    private final ActionRepository actionRepository;
    private final NiveauNonConformiteRepository niveauNonConformiteRepository;
    private final PieceJointeStockageService fichierService;
    private final NonConformiteFichierService ncFichierService;
    private final SendMailService sendMailService;
    private final PlanActionRepository planActionRepository;
    private final WorkflowClient workflowClient;
    private final com.qualiapproche.amelioration.messagerie.MessagesAuMoteur messagesAuMoteur;
    private final PlansActionDeLaNonConformiteService plansActionService;
    private final PermissionChecker permissionChecker;
    private final NumerotationDesNonConformites numerotation;
    private final DeclarationRemonteeService declarationRemonteeService;

    @Value("${frontend.url}")
    private String frontendUrl;

    /**
     * Recherche les entités en base et renvoie une exception si l'ID est invalide.
     */
    private UUID findEfficaciteById(UUID id) {
        return id;
    }

    private UUID findNiveauNonConformiteById(UUID id) {
        return id;
    }

    private UUID findActionById(UUID id) {
        return id;
    }

    private UUID findTypeNonConformiteById(UUID id) {
        return id;
    }

    private UUID findTypeProcessusById(UUID id) {
        return id;
    }

    private NonConformiteDto populateAttachments(NonConformiteDto dto) {
        if (dto == null) {
            return null;
        }
        dto.setFichiers(fichierService.getPjByEntityId(dto.getId()));
        completerLesPlansDAction(dto);
        if (dto.getPlanActions() != null) {
            dto.getPlanActions().forEach(plan -> plan.setFichiers(fichierService.getPjByEntityId(plan.getId())));
        }
        return dto;
    }

    /**
     * Ajoute à la fiche les plans d'action que sa collection ne porte pas.
     *
     * <p>Un plan est rattaché à son dossier de <b>deux</b> façons : par la colonne
     * {@code non_conforme_id}, sur laquelle travaillent tous les services, et par la collection
     * {@code NonConformite.planActions}, qui alimente seule la fiche. Un plan créé par
     * {@code PlanActionService} n'écrivait que la première : il existait, les circuits le
     * pilotaient, la clôture du dossier attendait qu'il soit soldé — et la fiche ne le montrait
     * nulle part. On demandait donc au pilote et au responsable qualité de valider des actions
     * qu'aucun écran ne leur présentait.</p>
     *
     * <p>La colonne fait foi, la collection est complétée à la lecture : cela rétablit aussi les
     * dossiers déjà saisis, sans reprise de données.</p>
     */
    private void completerLesPlansDAction(NonConformiteDto dto) {
        if (dto.getId() == null) {
            return;
        }
        List<PlanActionDto> portes = dto.getPlanActions() == null ? new ArrayList<>() : dto.getPlanActions();
        Set<UUID> connus = portes.stream()
                .map(PlanActionDto::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<PlanActionDto> absents = planActionRepository.findPlanActionsByNonConformeId(dto.getId()).stream()
                .filter(plan -> !connus.contains(plan.getId()))
                .map(planActionMapper::toDto)
                .toList();
        if (absents.isEmpty()) {
            return;
        }

        List<PlanActionDto> tous = new ArrayList<>(portes);
        tous.addAll(absents);
        dto.setPlanActions(tous);
    }

    /**
     * Crée une nouvelle NonConformité après validation.
     *
     * @param dto Les données de la NonConformité.
     * @return Le NonConformiteDto correspondant.
     */
    @Override
    public NonConformiteDto createNonConformite(NonConformiteDto dto) throws IOException {
        return createNonConformite(dto, null);
    }

    @Override
    public NonConformiteDto createNonConformite(NonConformiteDto dto, String structureDuDossier) throws IOException {
        return createNonConformite(dto, structureDuDossier, null);
    }

    /**
     * Crée le dossier ; {@code cleOrigine} désigne l'écart d'audit qui l'ouvre, s'il y en a un.
     *
     * <p>L'ordre des gestes est délibéré. La ligne est écrite tout de suite ({@code flush}) : une
     * contrainte violée — écart d'audit déjà transmis, numéro déjà pris — se révèle alors avant
     * tout appel au dehors. Les pièces viennent ensuite, et l'ouverture du circuit en dernier :
     * elle était faite avant les pièces, si bien qu'un échec de celles-ci annulait le dossier mais
     * laissait chez le moteur un circuit « en cours » sur un dossier qui n'existait pas.</p>
     */
    @Transactional
    public NonConformiteDto createNonConformite(NonConformiteDto dto, String structureDuDossier, String cleOrigine)
            throws IOException {
        NonConformite nonConformite = nonConformiteMapper.toEntity(dto);
        // Écrite avec le dossier, et non par une seconde transaction : deux transmissions du même
        // écart laissaient sinon un second dossier, sans clé, que l'idempotence ne voyait plus.
        nonConformite.setCleOrigine(cleOrigine);
        nonConformite.setTypeDemande(TypeDemande.NON_CONFORMITE);
        nonConformite.setVersion("1.0");
        nonConformite.setOriginNonConformiteLibelle(dto.getOriginNonConformiteLibelle());
        nonConformite.setNumeroReference(genererNumeroReference(dto.getStructureSoumissionId(), dto.getStructureSoumissionLibelle()));
        nonConformite.setStructureSoumissionId(dto.getStructureSoumissionId());
        nonConformite.setStructureSoumissionLibelle(dto.getStructureSoumissionLibelle());
        nonConformite.setOrigineId(null);
        nonConformite.setOrigineService(null);
        nonConformite.setOrigineServiceLibelleCourt(null);
        nonConformite.setNiveauNonConformiteId(findNiveauNonConformiteById(dto.getNiveauNonConformiteId()));
        nonConformite.setTypeNonConformiteId(findTypeNonConformiteById(dto.getTypeNonConformiteId()));
        nonConformite.setTypeProcessusId(findTypeProcessusById(dto.getTypeProcessusId()));
        // État de départ, avant toute transition : le circuit prendra la suite. Les deux branches
        // se réaffectaient la valeur qu'elles venaient de lire, ce qui masquait la règle.
        if (nonConformite.getEtatTraitement() == null) {
            nonConformite.setEtatTraitement(Etat.SOUMISSION);
        }
        if (nonConformite.getStatus() == null) {
            nonConformite.setStatus(Status.DRAFT);
        }
            nonConformite.setDateVisaEmetteur(LocalDateTime.now());


        // Sauvegarder la NonConformité avec ses PlanActions automatiquement persistées
        NonConformite savedNonConformite = nonConformiteRepository.saveAndFlush(nonConformite);

        ncFichierService.synchroniser(dto.getFichiers(), savedNonConformite.getId());

        // Initialiser le workflow : une indisponibilité de workflow-service ne doit pas bloquer
        // la création de la non-conformité (aligné sur la politique déjà utilisée pour PlanAction).
        // La non-conformité reste alors sans workflowId ; un correctif ultérieur pourra prévoir
        // une reprise automatique (ex. tâche planifiée) sur les dossiers sans workflow associé.
        try {
            WorkflowSummaryDto activeWorkflow = workflowClient.getActiveWorkflowByType("NON_CONFORMITE");
            UUID workflowId = activeWorkflow.getId();
            savedNonConformite.setWorkflowId(workflowId);

            // La référence lisible : c'est elle que citeront les courriels d'étape.
            UUID dossierId = savedNonConformite.getId();
            String numero = savedNonConformite.getNumeroReference();
            WorkflowInstanceDto workflowInstance = structureDuDossier == null
                    ? workflowClient.initiateWorkflow(savedNonConformite.getId(), "NON_CONFORMITE", workflowId,
                            savedNonConformite.getNumeroReference())
                    : com.qualiapproche.common.utils.IdentiteDeleguee.auNomDe()
                            // Ouvert par un service au nom de l'auteur : c'est lui que le moteur
                            // inscrit comme créateur, et lui seul qui pourra soumettre.
                            .map(auteur -> workflowClient.initiateWorkflowDansLaStructureAuNomDe(
                                    dossierId, "NON_CONFORMITE", workflowId, numero, structureDuDossier, auteur))
                            .orElseGet(() -> workflowClient.initiateWorkflowDansLaStructure(dossierId,
                                    "NON_CONFORMITE", workflowId, numero, structureDuDossier));

            if (workflowInstance != null && workflowInstance.getCurrentStateName() != null) {
                savedNonConformite.setWorkflowStatus(workflowInstance.getCurrentStateName());
            }
            savedNonConformite = nonConformiteRepository.save(savedNonConformite);
        } catch (Exception e) {
            log.error("Erreur lors de l'initialisation du workflow NON_CONFORMITE pour {} : {}",
                    savedNonConformite.getId(), e.getMessage());
        }

        return populateAttachments(nonConformiteMapper.toDto(savedNonConformite));
    }

    /**
     * Soumet au pilote du processus une non-conformité déjà enregistrée.
     *
     * <p>L'agent décrivait son constat, quittait l'écran, puis devait retrouver son dossier dans une
     * liste pour le soumettre — alors qu'il n'avait le plus souvent rien à y ajouter. Le brouillon
     * reste possible, et utile à qui veut relire ou compléter sa description plus tard : il cesse
     * seulement d'être un passage obligé.</p>
     *
     * <p>La décision passe par le moteur comme toutes les autres, sans quoi il n'y aurait ni
     * historique, ni courriel au pilote, ni habilitation vérifiée. Elle est jouée sous le jeton de
     * l'agent, et l'étape de soumission est réservée à l'auteur du dossier.</p>
     *
     * <p><b>Hors transaction, délibérément.</b> Le moteur, une fois sa propre décision committée,
     * revient vers ce service par un appel HTTP pour lui dire quelle étape le dossier a atteinte.
     * Cet appel ouvre sa propre transaction : appelée depuis celle qui vient d'écrire le dossier,
     * elle n'y aurait pas trouvé de dossier du tout, et l'étape n'aurait été inscrite qu'à la
     * prochaine reprise de l'ordonnanceur.</p>
     *
     * <p>Un échec n'annule pas l'enregistrement : le constat est écrit, il ne doit pas se perdre
     * parce que le circuit n'a pas répondu. Le dossier reste alors en brouillon, là où l'agent le
     * retrouvera, et le journal dit pourquoi.</p>
     */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public NonConformiteDto soumettre(UUID id) {
        // Bornée comme la fiche : ce point d'entrée rend le dossier entier, pièces comprises, même
        // quand le moteur refuse la soumission. Sans cette borne, la permission de mise à jour
        // suffisait à lire le dossier de n'importe quelle structure par son identifiant.
        NonConformite nc = consultableOuIntrouvable(nonConformiteRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Non conformité introuvable")));

        if (nc.getWorkflowId() == null) {
            log.warn("Non-conformité {} enregistrée sans circuit : elle ne peut pas être soumise "
                    + "immédiatement et reste en brouillon.", id);
            return populateAttachments(nonConformiteMapper.toDto(nc));
        }

        try {
            WorkflowValidationRequestDto soumission = new WorkflowValidationRequestDto();
            // Toute décision porte un commentaire, et l'historique le montre. Celle-ci n'en a pas
            // de saisi : dire d'où elle vient vaut mieux qu'une ligne muette dans le fil du dossier.
            soumission.setComments("Soumise par son auteur au moment de l'enregistrement.");
            workflowClient.validateStep(id, null, soumission);
            log.info("Non-conformité {} soumise dès son enregistrement.", id);
        } catch (Exception e) {
            log.error("Non-conformité {} enregistrée, mais non soumise : {}. Elle reste en brouillon.",
                    id, e.getMessage());
        }

        // Relue plutôt que rendue de mémoire : le moteur vient d'inscrire sur le dossier l'étape
        // atteinte, et l'objet que nous tenions date d'avant — l'écran aurait annoncé un brouillon
        // là où le dossier est parti chez le pilote.
        return populateAttachments(nonConformiteMapper.toDto(
                nonConformiteRepository.findById(id).orElse(nc)));
    }

    @Override
    public NonConformiteDto updateNonConformite(UUID id, NonConformiteDto dto) throws IOException {
        // Vérifier si la non-conformité existe
        NonConformite existingNonConformite = consultableOuIntrouvable(nonConformiteRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Non-conformité non trouvée avec l'ID : " + id)));
        // Relevé avant la saisie : c'est lui qui dira si l'imputation a changé, et donc s'il faut
        // en avertir le moteur. Voir faireSuivreLImputation.
        String agentAvant = existingNonConformite.getUserImputId();
        // Mise à jour des champs modifiables
        existingNonConformite.setEfficaciteId(findEfficaciteById(dto.getEfficaciteId()));
        existingNonConformite.setNiveauNonConformiteId(findNiveauNonConformiteById(dto.getNiveauNonConformiteId()));
        existingNonConformite.setActionId(findActionById(dto.getActionId()));
        existingNonConformite.setTypeNonConformiteId(findTypeNonConformiteById(dto.getTypeNonConformiteId()));
        existingNonConformite.setTypeProcessusId(findTypeProcessusById(dto.getTypeProcessusId()));
        existingNonConformite.setCircuit(dto.getCircuit());
        existingNonConformite.setOrigineId(dto.getOrigineId());
        existingNonConformite.setOrigineService(dto.getOrigineService());
        existingNonConformite.setOrigineServiceLibelleCourt(dto.getOrigineServiceLibelleCourt());
        existingNonConformite.setActionLibelle(dto.getActionLibelle());

        appliquerLImputationSaisie(existingNonConformite, dto);
        appliquerLesParticipants(existingNonConformite, dto);
        // Mettre à jour les fichiers s'ils sont fournis
        ncFichierService.synchroniser(dto.getFichiers(), id);
        // Les plans d'action ne se sauvegardent plus avec la fiche. Ils étaient recomposés en bloc
        // depuis ce qu'envoyait l'écran, sur une collection en `orphanRemoval` : un client qui en
        // omettait un le supprimait, et l'enregistrement d'une fiche pouvait changer le responsable
        // d'un plan engagé ou effacer une action déjà confiée — contournant les contrôles que
        // PlanActionService pose sur ces deux gestes précisément. Un plan se crée, se corrige et se
        // retire par ses propres points d'entrée, qui savent ce qu'un engagement interdit.
        // Sauvegarde de la mise à jour
        NonConformite updatedNonConformite = nonConformiteRepository.save(existingNonConformite);
        faireSuivreLImputation(updatedNonConformite, agentAvant);
        // Retour DTO
        return populateAttachments(nonConformiteMapper.toDto(updatedNonConformite));
    }

    /**
     * Inscrit l'agent imputé que la saisie désigne — et seulement si elle en désigne un.
     *
     * <p><b>Absent n'est pas vide</b>, comme pour les participants et les pièces jointes : tous les
     * écrans qui enregistrent une fiche ne portent pas l'imputation, et l'écrire telle quelle
     * désimputait le dossier à chaque enregistrement venu d'un écran qui l'ignorait. Le moteur,
     * lui, n'en savait rien : l'étape restait réservée à un titulaire que la fiche n'affichait
     * plus, et personne ne comprenait pourquoi le dossier n'apparaissait dans aucune liste.</p>
     *
     * <p>Retirer une imputation est une décision du circuit, pas l'effet de bord d'une fiche
     * enregistrée. Le courriel n'est repris que s'il est fourni : les écrans qui désignent l'agent
     * ne le connaissent pas tous, et l'effacer ferait taire les relances.</p>
     */
    private void appliquerLImputationSaisie(NonConformite nc, NonConformiteDto dto) {
        if (valeurRenseignee(dto.getUserImputId()) == null) {
            return;
        }
        nc.setUserImputId(dto.getUserImputId());
        nc.setUserImputFullName(dto.getUserImputFullName());
        if (dto.getUserImputeEmail() != null) {
            nc.setUserImputeEmail(dto.getUserImputeEmail());
        }
    }

    /**
     * Inscrit sur le dossier les personnes ayant pris part à l'analyse.
     *
     * <p>Le champ existait en base et s'affichait sur la fiche, mais aucun point d'entrée ne
     * l'écrivait : il était donc vide partout, et la rubrique « Participants » restait invisible sur
     * tous les dossiers. C'est pourtant ce qui dit qui a cherché les causes — une non-conformité
     * s'analyse rarement seul, et la traçabilité de l'analyse en fait partie.</p>
     *
     * <p><b>Absent n'est pas vide.</b> Tous les écrans qui enregistrent la fiche ne montrent pas les
     * participants : {@code null} laisse en place ceux qui y sont, une liste vide les retire — c'est
     * une saisie, pas une omission. Même règle que pour les pièces jointes, et pour la même raison.</p>
     */
    private void appliquerLesParticipants(NonConformite nc, NonConformiteDto dto) {
        if (dto.getParticipants() == null) {
            return;
        }
        if (nc.getParticipants() == null) {
            nc.setParticipants(new Participants());
        }
        nc.getParticipants().setFullNames(new java.util.HashSet<>(dto.getParticipants()));
    }

    @Override
    public List<NonConformiteDto> updateNonConformites(List<NonConformiteDto> dtos) throws IOException {
        dtos.forEach(dto -> {
            NonConformite existingNonConformite = consultableOuIntrouvable(nonConformiteRepository.findById(dto.getId())
                    .orElseThrow(
                            () -> new EntityNotFoundException("Non-conformité non trouvée avec l'ID : " + dto.getId())));
            String agentAvant = existingNonConformite.getUserImputId();
            existingNonConformite.setPertinanceRs(dto.getPertinanceRs());
            existingNonConformite.setJustificationPilote(dto.getJustificationPilote());
            existingNonConformite.setPertinancePilote(dto.getPertinancePilote());
            existingNonConformite.setJustificationRs(dto.getJustificationRs());
            existingNonConformite.setEfficaciteId(findEfficaciteById(dto.getEfficaciteId()));
            existingNonConformite.setNiveauNonConformiteId(findNiveauNonConformiteById(dto.getNiveauNonConformiteId()));
            existingNonConformite.setTypeNonConformiteId(findTypeNonConformiteById(dto.getTypeNonConformiteId()));
            existingNonConformite.setTypeProcessusId(findTypeProcessusById(dto.getTypeProcessusId()));
            if (dto.getCircuit() != null) {
                existingNonConformite.setCircuit(dto.getCircuit());
            }
            if (dto.getOrigineId() != null) {
                existingNonConformite.setOrigineId(dto.getOrigineId());
            }
            if (dto.getOrigineService() != null) {
                existingNonConformite.setOrigineService(dto.getOrigineService());
            }
            if (dto.getOrigineServiceLibelleCourt() != null) {
                existingNonConformite.setOrigineServiceLibelleCourt(dto.getOrigineServiceLibelleCourt());
            }

            appliquerLImputationSaisie(existingNonConformite, dto);
            existingNonConformite.setPertinanceRs(dto.getPertinanceRs());
            existingNonConformite.setActionPreventive(dto.getActionPreventive());
            existingNonConformite.setPertinanceRsSuivi(dto.getPertinanceRsSuivi());
            existingNonConformite.setNumeroFdac(dto.getNumeroFdac());

            ncFichierService.synchroniser(dto.getFichiers(), dto.getId());

            existingNonConformite.setDelaisMiseOeuvre(dto.getDelaisMiseOeuvre());

            if (dto.getParticipants() != null && !dto.getParticipants().isEmpty()) {
                dto.getParticipants().forEach(participant -> {
                    existingNonConformite.getParticipants().getFullNames().add(participant);
                });
            }
            existingNonConformite.setUserImputFullName(dto.getUserImputFullName());
            // Les actions correctives ne se réécrivent plus depuis la fiche. Ce bloc vidait la
            // collection — en `orphanRemoval`, cela les **supprimait** — puis en recréait à partir
            // de ce que l'écran renvoyait : chaque enregistrement effaçait le responsable, le
            // critère et le constat d'efficacité, l'observation, et jusqu'au rattachement au
            // circuit, remplaçant les actions par des jumelles amnésiques portant de nouveaux
            // identifiants. Une action se crée, se corrige et se retire par PlanActionService, qui
            // sait ce qu'un engagement interdit.
            nonConformiteRepository.save(existingNonConformite);
            faireSuivreLImputation(existingNonConformite, agentAvant);
        });
        return dtos.stream().map(this::populateAttachments).toList();
    }

    @Override
    public NonConformiteDto update(NonConformiteDto nonConformiteDto) {
        return nonConformiteRepository.findById(nonConformiteDto.getId())
                .map(this::consultableOuIntrouvable)
                .map(nonConformiteExisted -> {
            String agentAvant = nonConformiteExisted.getUserImputId();
            nonConformiteMapper.updateEntityFromDto(nonConformiteDto, nonConformiteExisted);
            appliquerLImputationSaisie(nonConformiteExisted, nonConformiteDto);
            // Les pièces jointes suivent la fiche, ici comme dans les deux autres points d'entrée
            // de mise à jour. Le mapper les ignore — à raison, la collection est en orphanRemoval
            // et les réécrire depuis ce que l'écran renvoie les détruirait — mais les ignorer
            // partout signifiait qu'un fichier ajouté depuis un écran passant par ici était perdu
            // sans erreur, la réponse paraissant valide.
            ncFichierService.synchroniser(nonConformiteDto.getFichiers(), nonConformiteDto.getId());
            faireSuivreLImputation(nonConformiteExisted, agentAvant);
            return populateAttachments(nonConformiteMapper.toDto((nonConformiteExisted)));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucune NonConformité trouvée."));
    }

    @Override
    public Page<NonConformiteDto> allNonConformites(Pageable pageable) {
        return visiblesParLAppelant(pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    /**
     * Non-conformités que l'appelant a le droit de voir.
     *
     * <p>Ce point d'entrée rendait la table entière : la restriction n'existait que dans le choix
     * des écrans, si bien qu'un agent obtenait les dossiers de toutes les structures en demandant
     * simplement la liste générale. Elle est désormais appliquée par le service, seul endroit qui
     * la garantisse.</p>
     *
     * <p>L'administration et la responsabilité qualité continuent de tout voir : leur fonction est
     * transverse. Voir, et non décider — l'habilitation des étapes, elle, reste entière.</p>
     */
    private Page<NonConformite> visiblesParLAppelant(Pageable pageable) {
        if (permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            return nonConformiteRepository.findAll(pageable);
        }
        return nonConformiteRepository.findVisiblesPar(
                SecurityUtils.getCurrentUserStructureId(), SecurityUtils.getCurrentUserId(), pageable);
    }

    @Override
    public Page<NonConformiteDto> findImupted(String userId, Etat etat, Pageable pageable) {
        exigerSoiMeme(userId);
        return nonConformiteRepository.findByUserImputIdAndEtatTraitement(userId, etat, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> getNonConformitesByEtatNonConformite(Etat etat, Pageable pageable) {
        // Même borne que la liste générale : l'état n'est qu'un filtre, il n'ouvre aucun droit.
        Page<NonConformite> page = permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES)
                ? nonConformiteRepository.findByEtatTraitement(etat, pageable)
                : nonConformiteRepository.findVisiblesParEtat(etat,
                        SecurityUtils.getCurrentUserStructureId(), SecurityUtils.getCurrentUserId(), pageable);
        return page.map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    /**
     * Non-conformités sur lesquelles l'appelant a une décision ouverte.
     *
     * <p>Les identifiants viennent du moteur, qui applique l'habilitation de l'étape courante.
     * Aucune règle de visibilité n'est rejouée ici : elle serait la seconde, et les deux
     * divergeraient.</p>
     *
     * <p>Le moteur hors d'atteinte rend une liste vide plutôt qu'une erreur : mieux vaut une liste
     * de travail momentanément vide, qui se remplira au rétablissement, qu'un écran en échec.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public Page<NonConformiteDto> aTraiterParLAppelant(Pageable pageable) {
        List<UUID> aDecider;
        try {
            aDecider = workflowClient.ressourcesADecider("NON_CONFORMITE");
        } catch (Exception e) {
            log.warn("Liste « à traiter » indisponible, le service de workflow est injoignable : {}", e.getMessage());
            return Page.empty(pageable);
        }

        if (aDecider == null || aDecider.isEmpty()) {
            return Page.empty(pageable);
        }
        return nonConformiteRepository.findByIdIn(aDecider, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> getNonConformitesByEtatAnStructure(Etat etat, String uuid, Pageable pageable) {
        exigerSaStructure(uuid);
        return nonConformiteRepository.findAllByEtatTraitementAndStructureSoumissionId(etat, uuid, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> getNonConformitesByStructure(String uuid, Pageable pageable) {
        exigerSaStructure(uuid);
        return nonConformiteRepository.findAllByOrigineId(uuid, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> getNonConformitesByEtatAndStructureOrigine(Etat etat, String uuid, Pageable pageable) {
        exigerSaStructure(uuid);
        return nonConformiteRepository.findAllByEtatTraitementAndOrigineId(etat, uuid, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public NonConformiteDto getNonConformiteById(UUID id) {
        NonConformite nc = nonConformiteRepository.findById(id)
                .filter(this::peutConsulter)
                // Même réponse qu'un dossier inexistant : « il existe, mais pas pour vous » en dirait trop.
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cette NonConformité n'existe pas."));
        return populateAttachments(nonConformiteMapper.toDto(nc));
    }

    /**
     * Qui peut ouvrir la fiche d'un dossier.
     *
     * <p>La fiche se lisait par son seul identifiant, sans aucune borne, alors que la liste l'est :
     * tout agent connecté lisait le dossier de n'importe quelle structure, pièces jointes comprises.
     * La règle est désormais celle de la liste — sa structure, déclaré ou imputé, portée
     * transverse — élargie aux acteurs du dossier qu'une autre structure peut fournir : le
     * responsable d'un de ses plans d'action, et quiconque doit décider à une étape de son circuit
     * ou de celui d'un de ses plans. Les appels au service de circuit ne se font qu'en dernier
     * recours.</p>
     */
    @Override
    public boolean peutConsulter(NonConformite nc) {
        if (permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES, PermissionsPortee.DECIDER_PARTOUT)) {
            return true;
        }
        String structure = SecurityUtils.getCurrentUserStructureId();
        String moi = SecurityUtils.getCurrentUserId();
        if (structure != null && (structure.equals(nc.getStructureSoumissionId()) || structure.equals(nc.getOrigineId()))) {
            return true;
        }
        if (moi == null) {
            return false;
        }
        if (moi.equals(nc.getCreatedById()) || moi.equals(nc.getUserImputId())) {
            return true;
        }
        List<PlanAction> plans = planActionRepository.findPlanActionsByNonConformeId(nc.getId());
        if (plans.stream().anyMatch(p -> p.getResponsableId() != null && moi.equals(p.getResponsableId().toString()))) {
            return true;
        }
        try {
            if (workflowClient.ressourcesADecider("NON_CONFORMITE").contains(nc.getId())) {
                return true;
            }
            if (!plans.isEmpty()) {
                List<UUID> aDecider = workflowClient.ressourcesADecider("PLAN_ACTION");
                return plans.stream().anyMatch(p -> aDecider.contains(p.getId()));
            }
        } catch (Exception e) {
            log.warn("Circuit injoignable pour juger de l'accès au dossier {} : accès refusé. {}", nc.getId(), e.getMessage());
        }
        return false;
    }

    @Override

    @Transactional
    public void delete(UUID id) {
        supprimerLeDossier(consultableOuIntrouvable(nonConformiteRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cette NonConformité n'existe pas."))));
    }

    /**
     * Supprime un dossier et tout ce qui n'existe que par lui.
     *
     * <p>La suppression n'emportait que la ligne du dossier : ses plans d'action restaient en base
     * — liés par {@code plan_action.non_conforme_id}, que la collection {@code planActions} ne lit
     * pas —, leurs circuits restaient « en cours » chez le moteur, et les pièces restaient sur le
     * serveur de fichiers. Tout part désormais : les plans dans la transaction, le moteur et les
     * fichiers <b>après</b> son commit — une suppression qui échoue ne doit rien avoir détruit
     * ailleurs.</p>
     *
     * <p>Un dossier ouvert par un audit ne se supprime pas : le constat y renvoie, et ne le
     * retransmettrait jamais — la trace de l'écart serait perdue des deux côtés.</p>
     */
    private void supprimerLeDossier(NonConformite nc) {
        if (nc.getCleOrigine() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La non-conformité " + nc.getNumeroReference()
                    + " a été ouverte par un audit, qui y renvoie : elle ne peut pas être supprimée.");
        }
        UUID id = nc.getId();
        List<UUID> plans = planActionRepository.findPlanActionsByNonConformeId(id).stream()
                .map(PlanAction::getId).toList();
        planActionRepository.deleteAllById(plans);
        nonConformiteRepository.delete(nc);
        nonConformiteRepository.flush();
        // Dans la transaction : le moteur n'oublie le dossier que si sa suppression est validée.
        messagesAuMoteur.oublierRessource(id);
        plans.forEach(messagesAuMoteur::oublierRessource);
        apresLeCommit(() -> {
            purgerLesPieces(id);
            plans.forEach(this::purgerLesPieces);
        });
    }

    private static void apresLeCommit(Runnable geste) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            geste.run();
                        }
                    });
        } else {
            geste.run();
        }
    }

    /** Les pièces du dossier (ou d'un de ses plans), contenu compris ; un échec se journalise. */
    private void purgerLesPieces(UUID dossierId) {
        try {
            fichierService.supprimerTout(dossierId);
        } catch (Exception e) {
            log.warn("Pièces du dossier {} non purgées du serveur de fichiers : {}", dossierId, e.getMessage());
        }
    }

    /**
     * Suppression en lot, tout ou rien.
     *
     * <p>La boucle supprimait sans transaction : un identifiant invalide au milieu laissait
     * supprimés tous ceux qui le précédaient, et l'appelant recevait une erreur qui ne disait pas
     * lesquels. La liste est vérifiée d'abord, puis effacée.</p>
     */
    @Transactional
    public void deleteMultiple(List<NonConformiteDto> nonConformiteDtos) {
        nonConformiteDtos.forEach(dto -> {
            if (!nonConformiteRepository.existsById(dto.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Actualité invalide, impossible de supprimer.");
            }
        });
        nonConformiteDtos.forEach(dto -> supprimerLeDossier(
                consultableOuIntrouvable(nonConformiteRepository.findById(dto.getId()).orElseThrow())));
    }

    @Transactional(readOnly = true)
    public List<NcStats> getNcStats(String structureSoumissionId) {
        exigerSaStructure(structureSoumissionId);
        return nonConformiteRepository.countByStatusForStructure(structureSoumissionId);
    }

    @Transactional(readOnly = true)
    public Page<NonConformiteDto> findAll(final Status status, final String structureSoumissionId, Pageable pageable) {
        log.debug("Request to get all Actualities");

        Page<NonConformite> nonConformites;

        if (Objects.nonNull(status)) {
            // Note: complex logic combining multiple status queries should ideally be one repository query.
            // For now, we will just use the exact status or fallback to findAll if not possible cleanly with Pageable.
            // La structure vient de la requête : elle doit être celle de l'appelant.
            exigerSaStructure(structureSoumissionId);
            nonConformites = nonConformiteRepository.findAllByStatusAndStructureSoumissionId(status,
                    structureSoumissionId, pageable);
        } else {
            nonConformites = visiblesParLAppelant(pageable);
        }

        return nonConformites.map(actuality -> {
            NonConformiteDto nonConformiteDto = nonConformiteMapper.toDto(actuality);
            return populateAttachments(nonConformiteDto);
        });
    }

    @Override
    public Page<NonConformiteDto> findAllByStructure(String structureSoumissionId, Pageable pageable) {
        exigerSaStructure(structureSoumissionId);
        // Ideally this should be a single query like: findAllByStructureSoumissionIdOrOrigineIdAndStatusIsNot(..., pageable)
        // We will just use findAllByStructureSoumissionIdOrOrigineId for now
        Page<NonConformite> nonConformites = nonConformiteRepository
                .findAllByStructureSoumissionIdOrOrigineId(structureSoumissionId, structureSoumissionId, pageable);

        return nonConformites.map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    /**
     * Le numéro de la non-conformité, tiré de la série de sa structure pour l'année (voir
     * {@code NumerotationDesNonConformites}). Le sigle vient du référentiel ; à défaut, du libellé reçu.
     */
    public String genererNumeroReference(String structureSoumissionId, String structureSoumissionLibelle) {
        String sigle = structureSoumissionLibelle;
        if (structureSoumissionId != null) {
            try {
                StructureDto structure = referentielClient.getStructureById(UUID.fromString(structureSoumissionId));
                if (structure != null && structure.getLibelleCourt() != null) {
                    sigle = structure.getLibelleCourt();
                }
            } catch (Exception e) {
                log.error("Error fetching structure sigle for reference generation: {}", e.getMessage());
            }
        }
        return numerotation.attribuer(structureSoumissionId, sigle, LocalDate.now().getYear());
    }

    @Override
    public Map<String, Long> getNonConformiteStatsByStructure(int annee) {
        LocalDateTime debutAnnee = LocalDateTime.of(annee, 1, 1, 0, 0, 0);
        LocalDateTime finAnnee = LocalDateTime.of(annee, 12, 31, 23, 59, 59, 999999999);

        // 2. Appel du repository avec les dates précises
        return nonConformiteRepository
                .getNonConformiteStatsByStructureAndPeriod(debutAnnee, finAnnee)
                .stream()
                .collect(Collectors.toMap(
                        NonConformiteByStructDto::getOrigineServiceLibelleCourt,
                        NonConformiteByStructDto::getCount));
    }

    @Override
    public Map<String, Map<String, Long>> getStatsParAnnee(int annee) {
        Map<String, Long> stats = new LinkedHashMap<>();

        // Initialiser tous les mois à 0
        List<String> mois = Arrays.asList(
                "janvier", "février", "mars", "avril", "mai", "juin",
                "juillet", "août", "septembre", "octobre", "novembre", "décembre");
        mois.forEach(m -> stats.put(m, 0L));

        // Remplir avec les données de la base
        nonConformiteRepository.countByMonth(annee).forEach(row -> {
            int moisIndex = ((Number) row[0]).intValue() - 1;
            long count = ((Number) row[1]).longValue();
            stats.put(mois.get(moisIndex), count);
        });

        return Map.of(String.valueOf(annee), stats);
    }

    public Map<String, Map<String, Map<String, Long>>> getStatsDetailleesParAnnee(int annee) {
        // 1. Plage temporelle
        LocalDateTime debutAnnee = LocalDateTime.of(annee, 1, 1, 0, 0, 0);
        LocalDateTime finAnnee = LocalDateTime.of(annee, 12, 31, 23, 59, 59, 999_999_999);

        // 2. Debug: Vérifier les données existantes
        log.debug("Vérification des statuts en base:");
        nonConformiteRepository.countStatusForDebug(debutAnnee, finAnnee)
                .forEach(row -> log.debug("Statut: {}, Count: {}", row[0], row[1]));

        // 3. Statuts à inclure (convertir les enums en String)
        List<String> statutsFiltres = Arrays.stream(Status.values())
                .filter(s -> Set.of(
                        Status.APPROVED,
                        Status.REJECTED,
                        Status.IN_PROGRESS).contains(s))
                .map(Enum::name)
                .collect(Collectors.toList());

        // 4. Initialisation de la structure de réponse
        Map<String, Map<String, Long>> statsMensuelles = new LinkedHashMap<>();
        List<String> nomsMois = List.of("janvier", "février", "mars", "avril", "mai", "juin",
                "juillet", "août", "septembre", "octobre", "novembre", "décembre");

        nomsMois.forEach(mois -> {
            Map<String, Long> stats = new LinkedHashMap<>();
            statutsFiltres.forEach(statut -> stats.put(statut, 0L));
            statsMensuelles.put(mois, stats);
        });

        // 5. Récupération des données
        List<Object[]> resultats = nonConformiteRepository.countByMonthAndStatus(
                debutAnnee,
                finAnnee,
                statutsFiltres);

        log.debug("Résultats de la requête:");
        resultats.forEach(row -> log.debug("Mois: {}, Statut: {}, Count: {}", row[0], row[1], row[2]));

        // 6. Traitement des résultats
        resultats.forEach(row -> {
            try {
                int moisIndex = ((Number) row[0]).intValue() - 1;
                String statut = ((String) row[1]).toUpperCase();
                long count = ((Number) row[2]).longValue();

                if (moisIndex >= 0 && moisIndex < nomsMois.size()) {
                    String mois = nomsMois.get(moisIndex);
                    statsMensuelles.get(mois).put(statut, count);
                }
            } catch (Exception e) {
                log.error("Erreur traitement ligne: {}", Arrays.toString(row), e);
            }
        });

        return Map.of(String.valueOf(annee), statsMensuelles);
    }

    @Override
    public NonConformiteDto getByNumeroRef(String numeroRef) {
        // Même règle que la fiche par identifiant : le numéro se lit sur les courriels et les
        // documents imprimés, il n'est pas un secret — il ne doit pas ouvrir davantage que l'identifiant.
        NonConformite nc = nonConformiteRepository.getNonConformiteByNumeroReference(numeroRef);
        if (nc == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cette NonConformité n'existe pas.");
        }
        return populateAttachments(nonConformiteMapper.toDto(consultableOuIntrouvable(nc)));
    }

    private static final List<String> STATUTS = Arrays.asList(
            "APPROVED", "REJECTED", "IN_PROGRESS");

    private static final List<String> MOIS = Arrays.asList(
            "janvier", "février", "mars", "avril", "mai", "juin",
            "juillet", "août", "septembre", "octobre", "novembre", "décembre");

    @Override
    public Map<String, Map<String, Long>> getStatsMensuellesParService(int annee, String origineServiceId) {
        // 1. Définir la plage temporelle exacte pour l'année
        LocalDateTime debutAnnee = LocalDateTime.of(annee, 1, 1, 0, 0, 0);
        LocalDateTime finAnnee = LocalDateTime.of(annee, 12, 31, 23, 59, 59, 999_999_999);

        // 2. Récupérer les données
        List<Object[]> resultats = nonConformiteRepository.countByMonthAndService(
                debutAnnee,
                finAnnee,
                origineServiceId);

        // 3. Initialiser la structure de réponse
        Map<String, Long> statsParMois = new LinkedHashMap<>();
        List<String> nomsMois = List.of(
                "janvier", "février", "mars", "avril", "mai", "juin",
                "juillet", "août", "septembre", "octobre", "novembre", "décembre");

        // Initialiser tous les mois à 0
        nomsMois.forEach(mois -> statsParMois.put(mois, 0L));

        // 4. Peupler les résultats
        resultats.forEach(row -> {
            try {
                int moisIndex = ((Number) row[0]).intValue() - 1; // Conversion 1-12 → 0-11
                long count = ((Number) row[1]).longValue();

                if (moisIndex >= 0 && moisIndex < nomsMois.size()) {
                    statsParMois.put(nomsMois.get(moisIndex), count);
                }
            } catch (Exception e) {
                log.error("Erreur traitement ligne statistiques: {}", Arrays.toString(row), e);
            }
        });

        // 5. Structurer la réponse finale
        return Collections.singletonMap(String.valueOf(annee), statsParMois);
    }

    @Override
    public Map<String, Map<String, Map<String, Long>>> getStatsDetailleesServiceParAnnee(int annee,
            String origineServiceId) {
        // 1. Plage temporelle
        LocalDateTime debutAnnee = LocalDateTime.of(annee, 1, 1, 0, 0, 0);
        LocalDateTime finAnnee = LocalDateTime.of(annee, 12, 31, 23, 59, 59, 999_999_999);

        // 2. Debug: Vérifier les données existantes
        log.debug("Vérification des statuts en base:");
        nonConformiteRepository.countStatusForDebug(debutAnnee, finAnnee)
                .forEach(row -> log.debug("Statut: {}, Count: {}", row[0], row[1]));

        // 3. Statuts à inclure (convertir les enums en String)
        List<String> statutsFiltres = Arrays.stream(Status.values())
                .filter(s -> Set.of(
                        Status.APPROVED,
                        Status.REJECTED,
                        Status.IN_PROGRESS).contains(s))
                .map(Enum::name)
                .collect(Collectors.toList());

        // 4. Initialisation de la structure de réponse
        Map<String, Map<String, Long>> statsMensuelles = new LinkedHashMap<>();
        List<String> nomsMois = List.of("janvier", "février", "mars", "avril", "mai", "juin",
                "juillet", "août", "septembre", "octobre", "novembre", "décembre");

        nomsMois.forEach(mois -> {
            Map<String, Long> stats = new LinkedHashMap<>();
            statutsFiltres.forEach(statut -> stats.put(statut, 0L));
            statsMensuelles.put(mois, stats);
        });

        // 5. Récupération des données
        List<Object[]> resultats = nonConformiteRepository.countByMonthAndStatus(
                debutAnnee,
                finAnnee,
                statutsFiltres);

        log.debug("Résultats de la requête:");
        resultats.forEach(row -> log.debug("Mois: {}, Statut: {}, Count: {}", row[0], row[1], row[2]));

        // 6. Traitement des résultats
        resultats.forEach(row -> {
            try {
                int moisIndex = ((Number) row[0]).intValue() - 1;
                String statut = ((String) row[1]).toUpperCase();
                long count = ((Number) row[2]).longValue();

                if (moisIndex >= 0 && moisIndex < nomsMois.size()) {
                    String mois = nomsMois.get(moisIndex);
                    statsMensuelles.get(mois).put(statut, count);
                }
            } catch (Exception e) {
                log.error("Erreur traitement ligne: {}", Arrays.toString(row), e);
            }
        });

        return Map.of(String.valueOf(annee), statsMensuelles);
    }

    @Override
    public Map<String, Map<String, Map<String, Long>>> getStatsNiveauParAnnee(int annee, String origineServiceId) {
        LocalDateTime debutAnnee = LocalDateTime.of(annee, 1, 1, 0, 0, 0);
        LocalDateTime finAnnee = LocalDateTime.of(annee, 12, 31, 23, 59, 59, 999_999_999);

        // 2. Récupération de tous les niveaux existants
        List<String> tousNiveaux = niveauNonConformiteRepository.findAllLibelles();
        log.debug("Niveaux disponibles: {}", tousNiveaux);

        // 3. Initialisation de la structure de réponse
        Map<String, Map<String, Long>> statsMensuelles = new LinkedHashMap<>();
        List<String> nomsMois = List.of("janvier", "février", "mars", "avril", "mai", "juin",
                "juillet", "août", "septembre", "octobre", "novembre", "décembre");

        nomsMois.forEach(mois -> {
            Map<String, Long> stats = new LinkedHashMap<>();
            tousNiveaux.forEach(niveau -> stats.put(niveau, 0L));
            statsMensuelles.put(mois, stats);
        });

        // 4. Récupération des données
        List<Object[]> resultats = nonConformiteRepository.countByMonthAndNiveau(
                debutAnnee,
                finAnnee,
                origineServiceId);

        // 5. Traitement des résultats
        resultats.forEach(row -> {
            try {
                int moisIndex = ((Number) row[0]).intValue() - 1;
                String niveau = (String) row[1];
                long count = ((Number) row[2]).longValue();

                if (moisIndex >= 0 && moisIndex < nomsMois.size() && tousNiveaux.contains(niveau)) {
                    String mois = nomsMois.get(moisIndex);
                    statsMensuelles.get(mois).put(niveau, count);
                }
            } catch (Exception e) {
                log.error("Erreur traitement ligne: {}", Arrays.toString(row), e);
            }
        });

        return Map.of(String.valueOf(annee), statsMensuelles);

    }

    @Override
    public Page<NonConformiteDto> findAllByInitiator(String userId, Pageable pageable) {
        exigerSoiMeme(userId);
        return nonConformiteRepository.findAllByCreatedById(userId, pageable)
                .map(nonConformiteMapper::toDto)
                .map(this::populateAttachments);
    }

    @Override
    public Page<NonConformiteDto> findByUser(String userId, Pageable pageable) {
        exigerSoiMeme(userId);
        return nonConformiteRepository.findAllByCreatedById(userId, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> findImputedByUser(String userId, Pageable pageable) {
        exigerSoiMeme(userId);
        return nonConformiteRepository.findAllByUserImputId(userId, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> findArchivedByUser(String userId, Pageable pageable) {
        exigerSoiMeme(userId);
        return nonConformiteRepository.findAllByCreatedByIdAndStatus(userId, Status.ARCHIVED, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public NcCountsDto getCountsByUser(String userId) {
        exigerSoiMeme(userId);
        return NcCountsDto.builder()
                .brouillons(nonConformiteRepository.countByCreatedByIdAndStatus(userId, Status.DRAFT))
                .imputees(nonConformiteRepository.countByUserImputId(userId))
                .archives(nonConformiteRepository.countByCreatedByIdAndStatus(userId, Status.ARCHIVED))
                .build();
    }

    @Override
    public Page<NonConformiteDto> findByStructure(String structureId, Pageable pageable) {
        exigerSaStructure(structureId);
        return nonConformiteRepository.findAllByStructureSoumissionIdOrOrigineId(structureId, structureId, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    @Override
    public Page<NonConformiteDto> findByStructureAllUsers(String structureId, Pageable pageable) {
        exigerSaStructure(structureId);
        return nonConformiteRepository.findAllByCurrentUserStructure(structureId, pageable)
                .map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    /**
     * Combien de non-conformités attendent l'appelant, étape par étape.
     *
     * <p>Demandé au moteur, qui seul sait qui peut décider quoi. Le module ne nomme aucune étape :
     * les clés sont les libellés que porte le circuit, de sorte qu'une étape ajoutée, renommée ou
     * retirée se voie dans le compte sans qu'une ligne change ici.</p>
     *
     * <p>La portée n'est pas calculée non plus : le moteur ne retient qu'un dossier dont l'appelant
     * peut franchir une transition, ce qui applique déjà l'habilitation de l'étape, la structure du
     * dossier et les permissions de portée. Un agent compte les siens, un pilote ceux de sa
     * structure, une fonction transverse ceux de l'organisme — sans qu'aucun rôle soit nommé.</p>
     *
     * <p>Moteur muet : une carte vide plutôt qu'une erreur. Le reste de l'accueil ne dépend pas de
     * lui, et un écran en erreur vaut moins qu'un compteur absent.</p>
     */
    @Override
    public Map<String, Long> mesNonConformitesParEtape() {
        Map<String, List<UUID>> parEtape;
        try {
            parEtape = workflowClient.mesDossiersParEtape("NON_CONFORMITE");
        } catch (Exception e) {
            log.warn("Compte par étape indisponible : {}", e.getMessage());
            return Map.of();
        }
        if (parEtape == null || parEtape.isEmpty()) {
            return Map.of();
        }

        // Le moteur désigne les dossiers, il ne les compte pas : une non-conformité supprimée ici
        // laisse son instance en cours chez lui, et elle gonflait le compteur d'une ligne que la
        // liste « à traiter » — qui, elle, relit la table — n'affichait pas. Une seule requête pour
        // toutes les étapes : les compter étape par étape en aurait coûté une par ligne du tableau.
        Set<UUID> designees = parEtape.values().stream()
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .collect(Collectors.toSet());
        Set<UUID> existantes = new HashSet<>(nonConformiteRepository.idsExistantsParmi(designees));

        Map<String, Long> compte = new java.util.TreeMap<>();
        parEtape.forEach((etape, dossiers) -> {
            if (dossiers == null) {
                return;
            }
            long retenus = dossiers.stream().filter(existantes::contains).count();
            // Une étape dont tous les dossiers ont disparu ne s'affiche pas à zéro : l'écran
            // annoncerait une file de travail vide là où il n'y a rien à annoncer du tout.
            if (retenus > 0) {
                compte.put(etape, retenus);
            }
        });
        return compte;
    }

    @Override
    public NcDashboardDto getDashboardRQ() {
        List<NonConformite> all = nonConformiteRepository.findAll();
        return buildDashboardDto(all);
    }

    @Override
    public NcDashboardDto getDashboardPilot(String structureId) {
        exigerSonProprePerimetre(structureId, SecurityUtils.getCurrentUserStructureId(),
                "Ce tableau de bord est celui d'une autre structure.");
        List<NonConformite> all = nonConformiteRepository.findAllByStructureSoumissionIdOrOrigineId(structureId, structureId, Pageable.unpaged())
                .getContent();
        return buildDashboardDto(all);
    }

    @Override
    public NcDashboardDto getDashboardUser(String userId) {
        exigerSonProprePerimetre(userId, SecurityUtils.getCurrentUserId(),
                "Ce tableau de bord est celui d'une autre personne.");
        List<NonConformite> all = nonConformiteRepository.findAllByUserInvolved(userId, Pageable.unpaged()).getContent();
        return buildDashboardDto(all);
    }

    /**
     * Refuse un tableau de bord demandé sur un périmètre qui n'est pas celui de l'appelant.
     *
     * <p>La permission dit ce qu'on peut consulter, elle ne dit pas <b>sur qui</b> : ces deux
     * points d'entrée prennent leur périmètre dans l'URL, et rien ne le confrontait à l'appelant.
     * Il suffisait donc de connaître l'identifiant d'une structure — ou d'un collègue — pour lire
     * ses chiffres. Le tableau d'une personne dit ce qu'elle a déclaré et ce qui lui est imputé :
     * ce n'est pas une donnée publique dans l'organisation.</p>
     *
     * <p>L'administration et la responsabilité qualité passent outre : leur fonction est transverse
     * et c'est le sens même de leur portée. Voir, et non décider — l'habilitation des étapes reste
     * entière.</p>
     *
     * <p>Refus en 403 et non en 404 : le périmètre demandé existe et l'appelant le sait, la
     * dissimulation ne protégerait rien.</p>
     */
    private void exigerSonProprePerimetre(String demande, String sien, String refus) {
        if (permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            return;
        }
        if (demande == null || sien == null || !demande.equals(sien)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, refus);
        }
    }

    /**
     * Les listes « par structure » ne se lisent que sur la sienne.
     *
     * <p>Même défaut que les tableaux de bord, et même règle : la structure venait de l'URL et
     * personne ne la confrontait à l'appelant, de sorte qu'un agent lisait les dossiers de toute
     * structure dont il connaissait l'identifiant — pièces jointes comprises. Les listes générales
     * bornent par la structure du jeton ; celles-ci, qui la reçoivent en paramètre, exigent
     * désormais qu'elle soit la même. La portée transverse ({@code portee-toutes-structures} : la
     * responsabilité qualité, l'administration) passe outre, comme partout.</p>
     */
    private void exigerSaStructure(String structureId) {
        exigerSonProprePerimetre(structureId, SecurityUtils.getCurrentUserStructureId(),
                "Ces non-conformités sont celles d'une autre structure.");
    }

    /**
     * Les listes « par utilisateur » ne se lisent que pour soi.
     *
     * <p>Ce qu'une personne a déclaré, ce qui lui est imputé, ce qu'elle a archivé : rien de cela
     * n'est public dans l'organisation, et l'identifiant pris dans l'URL suffisait à le lire.</p>
     */
    private void exigerSoiMeme(String userId) {
        exigerSonProprePerimetre(userId, SecurityUtils.getCurrentUserId(),
                "Ces non-conformités sont celles d'une autre personne.");
    }

    /**
     * Le dossier, s'il est consultable par l'appelant ; sinon la même réponse qu'un dossier absent.
     *
     * <p>{@link #peutConsulter} ne gardait que la fiche : la lecture par numéro, la mise à jour et
     * la suppression par identifiant ne regardaient rien d'autre que la permission générale, et
     * suffisaient donc à lire, réécrire ou effacer le dossier d'une autre structure. 404 et non
     * 403 : « il existe, mais pas pour vous » en dirait trop.</p>
     */
    private NonConformite consultableOuIntrouvable(NonConformite nc) {
        if (!peutConsulter(nc)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cette NonConformité n'existe pas.");
        }
        return nc;
    }

    /**
     * Les chiffres d'un périmètre de dossiers.
     *
     * <p>L'avancement — en cours, clôturés — est demandé au moteur, dossier par dossier mais en
     * lots. Le déduire du libellé de l'étape ou de {@code Status.DRAFT} reviendrait à tenir ici une
     * seconde table de règles : elle cesserait d'être exacte à la première étape ajoutée au
     * circuit, et ne saurait rien dire d'un second circuit servant la même famille de dossiers.
     * C'est la même raison qui a fait passer les listes « à traiter » par le moteur.</p>
     *
     * <p>Un dossier sur lequel le moteur ne dit rien — ceux d'avant la bascule, qui n'ont pas
     * d'instance de circuit — est rattrapé sur {@code Etat.CLOTURE}. Ce n'est pas une règle
     * concurrente : ce champ reçoit {@code Etat.valueOf(etatCode)}, le code d'état que le circuit
     * porte sur l'étape atteinte, et rien d'autre. Le lire, c'est lire la décision du moteur depuis
     * la ligne où il l'a écrite, faute de pouvoir la lui redemander. Le moteur reste interrogé en
     * premier et tranche seul dès qu'il répond, de sorte qu'un dossier rouvert compte bien parmi
     * les dossiers en cours malgré l'état qu'il conserve.</p>
     *
     * <p>Sans ce rattrapage, les dossiers clôturés avant la bascule ne figuraient nulle part :
     * comptés dans le total, absents des deux compteurs.</p>
     *
     * <p>Le respect des délais, lui, se lit sur les actions correctives : c'est leur échéance qui
     * est tenue ou non, la non-conformité n'en porte aucune.</p>
     */
    private NcDashboardDto buildDashboardDto(List<NonConformite> ncs) {
        Map<Status, Long> statsByStatus = ncs.stream()
                .filter(nc -> nc.getStatus() != null)
                .collect(Collectors.groupingBy(NonConformite::getStatus, Collectors.counting()));

        Map<Status, Map<String, Long>> statsByStatusAndGravity = ncs.stream()
                .filter(nc -> nc.getStatus() != null && nc.getNiveauNonConformiteLibelle() != null)
                .collect(Collectors.groupingBy(
                        NonConformite::getStatus,
                        Collectors.groupingBy(NonConformite::getNiveauNonConformiteLibelle, Collectors.counting())
                ));

        List<UUID> dossiers = ncs.stream()
                .map(NonConformite::getId)
                .filter(Objects::nonNull)
                .toList();

        Map<UUID, AvancementCircuit> avancements = avancementDesDossiers(dossiers);

        long enCours = 0;
        long cloturees = 0;
        long sansAvancement = 0;
        for (NonConformite nc : ncs) {
            AvancementCircuit avancement = avancements.get(nc.getId());
            if (avancement != null) {
                // Le moteur a répondu : il tranche seul. NON_ENGAGE en est une — le dossier n'est
                // ni en cours ni clos, mais il est renseigné et ne manque donc pas au compte.
                if (avancement == AvancementCircuit.TERMINE) {
                    cloturees++;
                } else if (avancement == AvancementCircuit.EN_COURS) {
                    enCours++;
                }
            } else if (nc.getEtatTraitement() == Etat.CLOTURE) {
                cloturees++;
            } else {
                sansAvancement++;
            }
        }

        RespectDesEcheances echeances = respectDesEcheances(dossiers);

        long total = ncs.size();
        // Le moteur muet sur une partie du périmètre laisse les comptes incomplets. Le taux, lui,
        // est rendu nul plutôt que faux : c'est le chiffre qui se lit comme un jugement, et
        // l'annoncer sur un dénominateur amputé aurait affirmé une contre-performance imaginaire.
        boolean avancementComplet = sansAvancement == 0;

        return NcDashboardDto.builder()
                .totalNC(total)
                .total(total)
                .enCours(enCours)
                .cloturees(cloturees)
                .enRetard(echeances.dossiersEnRetard())
                .tauxSla(echeances.tauxSla())
                .tauxResolution(avancementComplet ? pourcentage(cloturees, total) : null)
                .statsByStatus(statsByStatus)
                .statsByStatusAndGravity(statsByStatusAndGravity)
                .build();
    }

    /**
     * Où en est chacun des dossiers du périmètre, demandé au moteur par lots.
     *
     * <p>Le point d'entrée en lot refuse au-delà d'un certain nombre, et un tableau de bord porte
     * volontiers sur toute la table : le découpage est donc obligatoire. Un lot que le moteur ne
     * rend pas est omis plutôt que fatal — le reste du tableau, qui ne dépend pas de lui, vaut
     * mieux qu'un écran en erreur — et l'appelant sait alors que le compte est incomplet parce
     * qu'il manque des dossiers à l'appel.</p>
     */
    private Map<UUID, AvancementCircuit> avancementDesDossiers(List<UUID> dossiers) {
        Map<UUID, AvancementCircuit> avancements = new java.util.HashMap<>();
        for (int debut = 0; debut < dossiers.size(); debut += LotsDuMoteur.TAILLE_MAX) {
            List<UUID> lot = dossiers.subList(debut, Math.min(debut + LotsDuMoteur.TAILLE_MAX, dossiers.size()));
            try {
                Map<UUID, AvancementCircuit> reponse = workflowClient.avancementDesRessources(lot);
                if (reponse != null) {
                    avancements.putAll(reponse);
                }
            } catch (Exception e) {
                log.warn("Avancement indisponible pour {} dossier(s) du tableau de bord : {}",
                        lot.size(), e.getMessage());
            }
        }
        return avancements;
    }

    /**
     * Ce que les actions correctives du périmètre disent du respect des délais.
     *
     * <p>Deux lectures distinctes sur la même liste, et il ne faut pas les confondre :</p>
     * <ul>
     *   <li><b>le dossier en retard</b> porte au moins une action dont l'échéance est passée et qui
     *       n'est pas soldée — c'est un constat sur <i>maintenant</i>, il appelle une relance ;</li>
     *   <li><b>l'action hors délai</b> a été réalisée après son échéance, ou ne l'est toujours pas
     *       alors que l'échéance est passée — c'est un constat sur le <i>parcours</i>, il alimente
     *       le taux. Une action réalisée en retard puis soldée reste hors délai : l'oublier ferait
     *       remonter le taux à mesure qu'on solde les dossiers en retard.</li>
     * </ul>
     *
     * <p>Une action sans échéance saisie est écartée du taux plutôt que comptée dans les temps :
     * rien ne permet de dire qu'elle l'est, et l'y verser aurait récompensé l'absence de saisie.</p>
     */
    private RespectDesEcheances respectDesEcheances(List<UUID> dossiers) {
        if (dossiers.isEmpty()) {
            return new RespectDesEcheances(0, null);
        }

        LocalDate aujourdHui = LocalDate.now();
        Set<UUID> enRetard = new java.util.HashSet<>();
        long avecEcheance = 0;
        long horsDelai = 0;

        for (PlanAction plan : planActionRepository.findByNonConformeIdIn(dossiers)) {
            LocalDate echeance = plan.getDateEcheance();
            if (echeance == null) {
                continue;
            }
            avecEcheance++;

            boolean echue = aujourdHui.isAfter(echeance);
            if (echue && !PlansActionDeLaNonConformiteService.estSoldee(plan)
                    && plan.getNonConformeId() != null) {
                enRetard.add(plan.getNonConformeId());
            }

            // La date de traitement est posée à la réalisation, non au solde : c'est bien le
            // moment où l'action a été menée que l'on confronte à son échéance.
            LocalDate realisation = plan.getDateTraitement();
            if (realisation != null ? realisation.isAfter(echeance) : echue) {
                horsDelai++;
            }
        }

        return new RespectDesEcheances(enRetard.size(),
                avecEcheance == 0 ? null : pourcentage(avecEcheance - horsDelai, avecEcheance));
    }

    /** Ce que les échéances des actions correctives valent pour un périmètre de dossiers. */
    private record RespectDesEcheances(long dossiersEnRetard, Double tauxSla) {
    }

    /** Un pourcentage arrondi au dixième, ou {@code null} quand il n'y a rien à rapporter. */
    private static Double pourcentage(long part, long tout) {
        if (tout <= 0) {
            return null;
        }
        return Math.round(part * 1000.0 / tout) / 10.0;
    }

    @Override
    public NcEvolutionDto getNcEvolutionStats(int annee, Integer mois, String structureId) {
        if (structureId != null && (structureId.trim().isEmpty() || "null".equalsIgnoreCase(structureId.trim()))) {
            structureId = null;
        }

        List<String> tousNiveaux = niveauNonConformiteRepository.findAllLibelles();
        if (tousNiveaux == null) {
            tousNiveaux = new ArrayList<>();
        }

        long totalEvolution;
        double pct = 0.0;
        List<String> labels;
        List<NcEvolutionDto.DatasetDto> datasets = new ArrayList<>();
        Map<String, Long> gravityCounts = new LinkedHashMap<>();

        for (String libelle : tousNiveaux) {
            gravityCounts.put(libelle, 0L);
        }

        if (mois == null) {
            totalEvolution = nonConformiteRepository.countTotalByYear(annee, structureId);
            long countPrev = nonConformiteRepository.countTotalByYear(annee - 1, structureId);

            if (countPrev > 0) {
                pct = ((double) (totalEvolution - countPrev) / countPrev) * 100.0;
            } else if (totalEvolution > 0) {
                pct = 100.0;
            }

            labels = List.of("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Jul", "Août", "Sep", "Oct", "Nov", "Déc");

            for (String libelle : tousNiveaux) {
                datasets.add(NcEvolutionDto.DatasetDto.builder()
                        .label(libelle)
                        .data(new ArrayList<>(Collections.nCopies(12, 0L)))
                        .build());
            }

            List<Object[]> results = nonConformiteRepository.getEvolutionStatsByYear(annee, structureId);
            for (Object[] row : results) {
                if (row[0] == null || row[1] == null || row[2] == null) {
                    continue;
                }
                int moisVal = ((Number) row[0]).intValue();
                String gravite = (String) row[1];
                long count = ((Number) row[2]).longValue();

                int moisIdx = moisVal - 1;
                if (moisIdx >= 0 && moisIdx < 12) {
                    for (NcEvolutionDto.DatasetDto dataset : datasets) {
                        if (dataset.getLabel().equals(gravite)) {
                            dataset.getData().set(moisIdx, count);
                            break;
                        }
                    }
                    if (gravityCounts.containsKey(gravite)) {
                        gravityCounts.put(gravite, gravityCounts.get(gravite) + count);
                    }
                }
            }
        } else {
            totalEvolution = nonConformiteRepository.countTotalByMonth(annee, mois, structureId);
            long countPrev;
            if (mois > 1) {
                countPrev = nonConformiteRepository.countTotalByMonth(annee, mois - 1, structureId);
            } else {
                countPrev = nonConformiteRepository.countTotalByMonth(annee - 1, 12, structureId);
            }

            if (countPrev > 0) {
                pct = ((double) (totalEvolution - countPrev) / countPrev) * 100.0;
            } else if (totalEvolution > 0) {
                pct = 100.0;
            }

            labels = List.of("Semaine 1", "Semaine 2", "Semaine 3", "Semaine 4");

            for (String libelle : tousNiveaux) {
                datasets.add(NcEvolutionDto.DatasetDto.builder()
                        .label(libelle)
                        .data(new ArrayList<>(Collections.nCopies(4, 0L)))
                        .build());
            }

            List<Object[]> results = nonConformiteRepository.getEvolutionStatsByMonth(annee, mois, structureId);
            for (Object[] row : results) {
                if (row[0] == null || row[1] == null || row[2] == null) {
                    continue;
                }
                int semaineVal = ((Number) row[0]).intValue();
                String gravite = (String) row[1];
                long count = ((Number) row[2]).longValue();

                int semaineIdx = Math.min(4, semaineVal) - 1;
                if (semaineIdx >= 0 && semaineIdx < 4) {
                    for (NcEvolutionDto.DatasetDto dataset : datasets) {
                        if (dataset.getLabel().equals(gravite)) {
                            long existing = dataset.getData().get(semaineIdx);
                            dataset.getData().set(semaineIdx, existing + count);
                            break;
                        }
                    }
                    if (gravityCounts.containsKey(gravite)) {
                        gravityCounts.put(gravite, gravityCounts.get(gravite) + count);
                    }
                }
            }
        }

        String pourcentageEvolution;
        if (pct > 0.0) {
            pourcentageEvolution = String.format(Locale.US, "+%.1f", pct);
        } else if (pct < 0.0) {
            pourcentageEvolution = String.format(Locale.US, "%.1f", pct);
        } else {
            pourcentageEvolution = "0.0";
        }

        List<NcEvolutionDto.GravityCountDto> gravitesBreakdown = new ArrayList<>();
        for (Map.Entry<String, Long> entry : gravityCounts.entrySet()) {
            gravitesBreakdown.add(NcEvolutionDto.GravityCountDto.builder()
                    .nom(entry.getKey())
                    .count(entry.getValue())
                    .build());
        }

        NcEvolutionDto.ChartDataDto chartData = NcEvolutionDto.ChartDataDto.builder()
                .labels(labels)
                .datasets(datasets)
                .build();

        return NcEvolutionDto.builder()
                .totalEvolution(totalEvolution)
                .pourcentageEvolution(pourcentageEvolution)
                .gravites(gravitesBreakdown)
                .chartData(chartData)
                .build();
    }

    @Override
    public Page<NonConformiteDto> getNonConformitesByNiveau(UUID niveauId, Pageable pageable) {
        // Même borne que la liste générale : le niveau n'est qu'un filtre, il n'ouvre aucun droit.
        Page<NonConformite> page = permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES)
                ? nonConformiteRepository.findAllByNiveauNonConformiteId(niveauId, pageable)
                : nonConformiteRepository.findVisiblesParNiveau(niveauId,
                        SecurityUtils.getCurrentUserStructureId(), SecurityUtils.getCurrentUserId(), pageable);
        return page.map(nc -> populateAttachments(nonConformiteMapper.toDto(nc)));
    }

    // ------------------------------------------------------------------ recherche générique

    @Override
    protected JpaSpecificationExecutor<NonConformite> depot() {
        return nonConformiteRepository;
    }

    /**
     * Ce que l'appelant reçoit : la fiche, ses pièces jointes et ses plans d'action.
     *
     * <p>La recherche rend exactement ce que rend la consultation. Sans les pièces, l'écran ne
     * pourrait afficher ni le nom des fichiers ni leur icône sur les lignes qu'il vient de
     * trouver.</p>
     */
    @Override
    protected Function<NonConformite, NonConformiteDto> versDto() {
        return nc -> populateAttachments(nonConformiteMapper.toDto(nc));
    }

    /** Colonnes confrontées au texte libre de la barre de recherche. */
    @Override
    protected List<String> champsRecherchables() {
        return List.of("numeroReference", "nomProcessus", "origineService",
                "typeNonConformiteLibelle", "niveauNonConformiteLibelle", "userImputFullName");
    }

    /**
     * Ce que l'appelant a le droit de voir, quels que soient les filtres qu'il pose.
     *
     * <p>La recherche doit être bornée comme la liste générale l'est : sans cela, il suffirait de
     * poser un filtre pour lire les dossiers de toutes les structures — la restriction ne
     * s'appliquant qu'au point d'entrée « toutes les non-conformités ». L'administration et la
     * responsabilité qualité en sont dispensées, leur fonction étant transverse.</p>
     */
    @Override
    protected Specification<NonConformite> bornesDeVisibilite() {
        if (permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            return (root, query, cb) -> cb.conjunction();
        }
        return NonConformiteSpecification.visiblesPar(
                SecurityUtils.getCurrentUserStructureId(), SecurityUtils.getCurrentUserId());
    }

    /**
     * Met à jour l'état de la non-conformité suite à un webhook du service de workflow.
     * Cette méthode est appelée par le contrôleur interne (RappelsDuCircuit).
     *
     * @param nonConformiteId Identifiant de la non conformité
     * @param newStateName    Le nom du nouvel état (ex: "Validation RS", "Clôture")
     * @param newEtatTraitement L'énumération Etat correspondante si définie (ex: "VALIDATION_RS", "CLOTURE")
     */
    @Override
    @Transactional
    public void updateWorkflowState(UUID nonConformiteId, String issue, String nomEtape, String etatCode,
                                    Map<String, String> champs, String conditionFranchie) {
        log.info("Non-conformité {} : issue={}, étape={}, état={}", nonConformiteId, issue, nomEtape, etatCode);
        NonConformite nc = nonConformiteRepository.findById(nonConformiteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Non conformité introuvable"));

        appliquerChampsSaisis(nc, champs);

        nc.setWorkflowStatus(nomEtape);
        Status ancienStatut = nc.getStatus();

        // L'état de traitement vient de l'étape, pas d'un rapprochement sur son nom : c'est le
        // champ que le circuit porte pour ça, et il suit l'étape quel que soit son libellé.
        Etat etat = etatDeTraitement(etatCode);
        if (etat != null) {
            nc.setEtatTraitement(etat);
        }

        nc.setStatus(statutDepuisLIssue(issue, etat, ancienStatut));
        confierLesPlansSiLaConditionLeVeut(nc, conditionFranchie);

        if (nc.getStatus() == Status.PUBLISHED
                && (ancienStatut == Status.DRAFT || ancienStatut == Status.REJECTED)) {
            nc.setPublicationDate(LocalDateTime.now());
        }

        if (etat == Etat.CLOTURE || (issue != null && "CLOSED".equalsIgnoreCase(issue.trim()))) {
            declarationRemonteeService.publierALaCloture(nc);
        }
        nonConformiteRepository.save(nc);
    }

    /**
     * Recopie sur la non-conformité les saisies faites à l'étape.
     *
     * <p>Aujourd'hui, le document justificatif du rejet. Le champ ne porte que la <b>référence</b>
     * de l'objet déposé — le moteur ne transporte que des chaînes — et la pièce jointe
     * correspondante a été créée lors du dépôt, avec son nom d'origine et son type. Le
     * rapprochement se fait donc sur cette référence, restreinte à la non-conformité concernée :
     * une référence est une chaîne qui circule côté client, elle ne vaut pas droit d'accrocher à ce
     * dossier le fichier d'un autre.</p>
     *
     * <p>Une référence inconnue n'interrompt pas la transition : la décision de l'utilisateur a
     * déjà été prise et enregistrée par le moteur, la refuser ici la ferait rejouer sans fin.</p>
     */
    private void appliquerChampsSaisis(NonConformite nc, Map<String, String> champs) {
        if (champs == null || champs.isEmpty()) {
            return;
        }

        appliquerDocumentDeRejet(nc, champs.get(CHAMP_DOC_REJET));
        appliquerStructureDestinataire(nc, champs);
        appliquerCircuitDeTraitement(nc, champs.get(CHAMP_CIRCUIT_TRAITEMENT));
        appliquerAgentImpute(nc, champs.get(CHAMP_AGENT_IMPUTE));
    }

    /**
     * Inscrit sur la non-conformité le circuit de traitement que le responsable qualité a retenu.
     *
     * <p>De ce choix dépend ce que le plan d'action devra porter : en <b>correction</b>, la cause
     * n'a pas à être recherchée et la colonne correspondante disparaît ; en <b>action
     * corrective</b>, le plan est complet. Sans cette reprise, la décision aurait été prise et
     * enregistrée par le moteur, et le module qui contrôle les plans d'action n'en aurait rien
     * su.</p>
     *
     * <p>Une valeur que l'énumération ne reconnaît pas laisse le dossier sur le circuit qu'il
     * portait : la décision est déjà jouée, la refuser ici la ferait rejouer sans fin.</p>
     */
    private void appliquerCircuitDeTraitement(NonConformite nc, String valeur) {
        String choix = valeurRenseignee(valeur);
        if (choix == null) {
            return;
        }

        Circuit circuit = Circuit.depuisValeur(choix);
        if (circuit == null) {
            log.warn("Non-conformité {} : circuit de traitement « {} » inconnu ; le dossier garde « {} ».",
                    nc.getId(), choix, nc.getCircuit());
            return;
        }
        if (circuit == nc.getCircuit()) {
            return;
        }

        nc.setCircuit(circuit);
        log.info("Non-conformité {} traitée au titre du circuit « {} »", nc.getId(), circuit.getLibelle());
    }

    /**
     * Inscrit sur la non-conformité l'agent que l'étape d'imputation a désigné.
     *
     * <p>C'est cette valeur — et non le titulaire porté par l'instance de circuit — que lisent les
     * listes du module : « mes non-conformités imputées », les tableaux de bord, les relances.</p>
     */
    private void appliquerAgentImpute(NonConformite nc, String agentId) {
        String agent = valeurRenseignee(agentId);
        if (agent == null || agent.equals(nc.getUserImputId())) {
            return;
        }
        nc.setUserImputId(agent);
        log.info("Non-conformité {} imputée à l'agent {}", nc.getId(), agent);
    }

    /**
     * Fait suivre au moteur un changement d'agent imputé décidé hors du circuit.
     *
     * <p><b>Les étapes réservées au titulaire s'ouvrent à la personne que le <i>moteur</i>
     * connaît</b>, pas à celle qu'affiche la fiche. Les deux se renseignent pourtant depuis la même
     * décision d'imputation — {@code champTitulaire} d'un côté, {@code userImputId} de l'autre — et
     * rien ne les rattachait ensuite : une réaffectation faite depuis la fiche changeait l'imputé
     * sans que le moteur en sache rien. L'étape restait alors ouverte à celui qui ne répondait plus
     * du dossier, cependant que les listes du module — qui lisent {@code userImputId} — le
     * montraient au nouveau. Un dossier compté chez l'un, affiché chez l'autre.</p>
     *
     * <p>Le plan d'action tenait déjà les deux ensemble ; la non-conformité, non. Le refus en cas
     * d'échec est repris de lui, et pour la même raison : un transfert de responsabilité à moitié
     * fait est pire que pas de transfert du tout — la transaction est annulée, la fiche garde son
     * imputé, et l'appelant sait que rien n'a bougé.</p>
     *
     * <p>Ne fait rien quand la saisie ne désigne personne : tous les écrans qui enregistrent une
     * fiche ne portent pas l'imputation, et prendre leur silence pour un retrait déferait
     * l'imputation du dossier <b>et</b> fermerait l'étape à tout le monde.</p>
     *
     * @param agentAvant l'imputé tel qu'il était avant la saisie
     */
    private void faireSuivreLImputation(NonConformite nc, String agentAvant) {
        String maintenant = valeurRenseignee(nc.getUserImputId());
        if (maintenant == null || maintenant.equals(agentAvant) || nc.getWorkflowId() == null) {
            return;
        }
        try {
            workflowClient.designerTitulaire(nc.getId(), maintenant);
            log.info("Non-conformité {} : imputation transférée à {}, titulaire du circuit mis à jour.",
                    nc.getId(), maintenant);
        } catch (Exception e) {
            log.error("Non-conformité {} : le transfert d'imputation à {} n'a pas pu être répercuté "
                    + "sur le circuit : {}", nc.getId(), maintenant, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le changement d'agent imputé n'a pas pu être répercuté sur le circuit : "
                            + "il est annulé plutôt que laissé à moitié fait.");
        }
    }

    private void appliquerDocumentDeRejet(NonConformite nc, String reference) {
        if (reference == null || reference.isBlank()) {
            return;
        }

        pieceJointeRepository.findByUrlAndEntityId(reference.trim(), nc.getId())
                .ifPresentOrElse(
                        nc::setDocRejet,
                        () -> log.warn("Non-conformité {} : le document de rejet « {} » est introuvable "
                                + "parmi ses pièces jointes ; il n'est pas rattaché.", nc.getId(), reference));
    }

    /**
     * Confie la non-conformité à la structure désignée à l'étape.
     *
     * <p>Le libellé et le sigle accompagnent l'identifiant, et ne sont écrits que s'ils sont
     * fournis : une étape qui ne désigne que l'identifiant ne doit pas effacer le nom déjà affiché
     * dans les listes, qui deviendraient illisibles.</p>
     *
     * <p>Un champ vide n'est pas un transfert vers nulle part : c'est une décision qui ne réoriente
     * rien. Le dossier reste alors où il est.</p>
     */
    private void appliquerStructureDestinataire(NonConformite nc, Map<String, String> champs) {
        String structureId = valeurRenseignee(champs.get(CHAMP_STRUCTURE_DESTINATAIRE_ID));
        if (structureId == null) {
            return;
        }

        String precedente = nc.getOrigineId();
        if (structureId.equals(precedente)) {
            return;
        }

        nc.setOrigineId(structureId);
        nommerLaStructure(nc, structureId);

        log.info("Non-conformité {} confiée à la structure {} (précédemment {})",
                nc.getId(), structureId, precedente == null ? "aucune" : precedente);
    }

    /**
     * Inscrit sur la non-conformité le nom de la structure désignée, lu au référentiel.
     *
     * <p>Le circuit ne transporte que l'identifiant : le libellé et le sigle étaient auparavant
     * deux champs de saisie supplémentaires, c'est-à-dire qu'on demandait à l'utilisateur de
     * ressaisir ce que le référentiel sait — en lui laissant la possibilité de le contredire.</p>
     *
     * <p>Ils sont conservés sur le dossier, et non relus à chaque affichage : les listes de
     * non-conformités montrent le nom de la structure sans interroger le référentiel à chaque
     * ligne. Un référentiel injoignable laisse le dossier changer de structure sans son nom —
     * l'affectation est la décision, la nommer n'en est que la présentation.</p>
     */
    private void nommerLaStructure(NonConformite nc, String structureId) {
        try {
            StructureDto structure = referentielClient.getStructureById(UUID.fromString(structureId));
            if (structure == null) {
                return;
            }
            if (structure.getLibelleLong() != null) {
                nc.setOrigineService(structure.getLibelleLong());
            }
            if (structure.getLibelleCourt() != null) {
                nc.setOrigineServiceLibelleCourt(structure.getLibelleCourt());
            }
        } catch (IllegalArgumentException e) {
            log.warn("La structure désignée « {} » n'est pas un identifiant exploitable.", structureId);
        } catch (Exception e) {
            log.warn("Nom de la structure {} indisponible auprès du référentiel : {}",
                    structureId, e.getMessage());
        }
    }

    private String valeurRenseignee(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }

    /**
     * Confie les plans d'action à leurs responsables quand le point de contrôle qui vérifie leur
     * affectation vient d'être franchi.
     *
     * <p>C'est là que le dossier passe de la proposition à l'exécution : les actions proposées par
     * l'agent, validées par le pilote, deviennent des engagements nominatifs suivis par leur propre
     * circuit. Le faire plus tôt les aurait engagés avant validation ; plus tard, la clôture les
     * aurait attendus sans qu'ils aient jamais commencé.</p>
     *
     * <p><b>Accroché à la condition, non à une étape nommée.</b> Le déclenchement se lisait sur
     * l'arrivée à {@code Etat.VALIDATION_RS}, écrit en dur. Or le circuit est paramétrable et rien
     * ne le rappelait à l'administrateur : supprimer cette étape de l'éditeur, ou seulement changer
     * son état de traitement, suffisait à ce que plus aucun plan ne soit jamais confié — les
     * responsables n'étaient pas prévenus, aucun circuit de plan ne s'ouvrait, et la
     * non-conformité, dont la clôture exige que tous ses plans soient soldés, ne pouvait plus
     * jamais être close. Une panne sans message, découverte des semaines plus tard, et sans issue
     * depuis l'interface.</p>
     *
     * <p>{@link PlansActionDeLaNonConformiteService#FAIT_PLANS_ACTION_AFFECTES} est précisément le
     * fait qui garantit que chaque action porte un responsable — c'est-à-dire la seule chose dont
     * l'affectation a besoin. Le franchissement qui le vérifie est donc le moment juste, où que
     * l'administrateur place cette condition dans son circuit. Déplacer l'étape, la renommer, la
     * supprimer au profit d'une autre : l'affectation suit.</p>
     */
    private void confierLesPlansSiLaConditionLeVeut(NonConformite nc, String conditionFranchie) {
        if (!PlansActionDeLaNonConformiteService.FAIT_PLANS_ACTION_AFFECTES.equalsIgnoreCase(
                conditionFranchie != null ? conditionFranchie.trim() : null)) {
            return;
        }
        plansActionService.confierLesPlans(nc.getId());
    }

    /** État de traitement porté par l'étape atteinte, ou {@code null} sur une fin de circuit. */
    private Etat etatDeTraitement(String etatCode) {
        if (etatCode == null || etatCode.isBlank()) {
            return null;
        }
        try {
            return Etat.valueOf(etatCode.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            // Une étape peut porter un état que l'énumération ne connaît pas : le circuit est
            // paramétrable, l'énumération ne l'est pas. La NC garde alors son état précédent
            // plutôt que d'en prendre un faux.
            log.warn("L'étape atteinte porte un état de traitement inconnu : {}", etatCode);
            return null;
        }
    }

    /**
     * Statut de la non-conformité, déduit de l'issue que le moteur a établie.
     *
     * <p>Une seule règle métier s'y ajoute : atteindre l'étape de clôture publie la
     * non-conformité. Elle porte sur l'état de traitement — une valeur du circuit — et non sur le
     * libellé de l'étape, qui n'engage personne. L'issue {@code CLOSED} — une décision de nature
     * {@code CLOTURE} qui termine le circuit — emprunte la même règle : clore par une décision ou
     * en atteignant l'étape de clôture, c'est le même geste.</p>
     */
    private Status statutDepuisLIssue(String issue, Etat etat, Status ancienStatut) {
        if (etat == Etat.CLOTURE) {
            return Status.PUBLISHED;
        }
        if (issue == null || issue.isBlank()) {
            return ancienStatut;
        }
        return switch (issue.trim().toUpperCase()) {
            case "APPROVED" -> Status.APPROVED;
            case "REJECTED" -> Status.REJECTED;
            case "CLOSED" -> Status.PUBLISHED;
            case "EN_COURS" -> Status.IN_PROGRESS;
            default -> ancienStatut;
        };
    }
}
