package com.qualiapproche.workflow.service;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.common.utils.FormatsDesReglages;
import com.qualiapproche.workflow.config.LienVersLeDossier;
import com.qualiapproche.workflow.event.DestinatairesDeLEtape;
import com.qualiapproche.workflow.event.NotificateurEtapeParEmail;
import com.qualiapproche.workflow.event.TransitionFranchieEvent;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les relances d'une étape à délai : R1 avant l'échéance, R2 à l'échéance, puis l'escalade.
 *
 * <p>L'escalade suit R2 dans le même passage quand son décalage est atteint. Un dossier dont
 * l'échéance est déjà passée ne reçoit pas R1, qui annoncerait une échéance à venir.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RelancesWorkflowService {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final WorkflowValidationInstanceRepository instanceRepository;
    private final WorkflowStepRepository stepRepository;
    private final DestinatairesDeLEtape destinatairesDeLEtape;
    private final DestinatairesEtapeService destinatairesEtapeService;
    private final NotificationsUtilisateurService notifications;
    private final NotificateurEtapeParEmail notificateurParEmail;
    private final LienVersLeDossier lienVersLeDossier;
    private final ReglagesOrganisation reglages;

    @Value("${workflow.relances.r1-avance-jours:2}")
    private int avanceR1;

    @Value("${workflow.relances.r2-decalage-jours:0}")
    private int decalageR2;

    @Value("${workflow.relances.escalade-decalage-jours:0}")
    private int decalageEscalade;

    /** Les décalages d'un passage, lus une fois : un réglage modifié en cours de route vaut au suivant. */
    private record Decalages(int avanceR1, int r2, int escalade) { }

    public void executer(LocalDate jour) {
        Map<Long, WorkflowStep> etapes = stepRepository.findByDelaiJoursIsNotNull().stream()
                .filter(etape -> etape.getId() != null && etape.getDelaiJours() != null
                        && etape.getDelaiJours() > 0)
                .collect(Collectors.toMap(WorkflowStep::getId, Function.identity()));
        if (etapes.isEmpty()) {
            return;
        }

        Decalages decalages = new Decalages(
                jours(ClesReglages.WORKFLOW_RELANCE_R1_JOURS, avanceR1),
                jours(ClesReglages.WORKFLOW_RELANCE_R2_JOURS, decalageR2),
                jours(ClesReglages.WORKFLOW_ESCALADE_JOURS, decalageEscalade));
        for (WorkflowValidationInstance instance : instanceRepository.findByStatus(ValidationStatus.EN_COURS)) {
            Long etapeId = identifiantEtape(instance.getEtatCode());
            WorkflowStep etape = etapeId == null ? null : etapes.get(etapeId);
            if (etape == null || instance.getEtapeEntreeLe() == null) {
                continue;
            }
            try {
                relancer(instance, etape, jour, decalages);
            } catch (Exception e) {
                log.error("Relance impossible pour le dossier {} à l'étape {} : {}",
                        instance.getResourceId(), etape.getCode(), e.getMessage());
            }
        }
    }

    /** Le réglage de l'organisation, ou la configuration du service s'il est vide ou illisible. */
    private int jours(String cle, int parDefaut) {
        return FormatsDesReglages.jours(reglages.valeur(cle)).orElse(parDefaut);
    }

    private void relancer(WorkflowValidationInstance instance, WorkflowStep etape, LocalDate jour,
                          Decalages decalages) {
        LocalDate echeance = EcheanceDEtape.de(etape, instance.getEtapeEntreeLe().toLocalDate());
        String echeanceLisible = echeance.format(JOUR);
        TransitionFranchieEvent evenement = evenement(instance, etape);
        boolean ouvres = etape.isDelaiOuvre();
        boolean r2Atteinte = !jour.isBefore(EcheanceDEtape.decaler(echeance, decalages.r2(), ouvres));

        if (instance.getR2EnvoyeeLe() == null && r2Atteinte) {
            List<DestinataireDto> destinataires = destinatairesDeLEtape.resoudre(etape, evenement);
            if (notifier(instance, etape, evenement, destinataires, "R2",
                    "Échéance atteinte : décision attendue",
                    "L'étape « " + etape.getNomEtape() + " » était à décider pour le " + echeanceLisible + ".")) {
                instance.setR2EnvoyeeLe(LocalDateTime.now());
                instanceRepository.save(instance);
            }
        } else if (instance.getR1EnvoyeeLe() == null && instance.getR2EnvoyeeLe() == null
                && !jour.isBefore(EcheanceDEtape.decaler(echeance, -decalages.avanceR1(), ouvres))) {
            List<DestinataireDto> destinataires = destinatairesDeLEtape.resoudre(etape, evenement);
            if (notifier(instance, etape, evenement, destinataires, "R1",
                    "Rappel : décision attendue",
                    "L'étape « " + etape.getNomEtape() + " » est à décider avant le " + echeanceLisible + ".")) {
                instance.setR1EnvoyeeLe(LocalDateTime.now());
                instanceRepository.save(instance);
            }
        }

        if (instance.getR2EnvoyeeLe() != null && instance.getEscaladeEnvoyeeLe() == null
                && etape.getRoleEscalade() != null && !etape.getRoleEscalade().isBlank()
                && !jour.isBefore(EcheanceDEtape.decaler(echeance, decalages.escalade(), ouvres))) {
            List<DestinataireDto> destinataires = destinatairesEtapeService.destinatairesDuRole(
                    etape.getRoleEscalade(), instance.getStructureId());
            if (notifier(instance, etape, evenement, destinataires, "R3",
                    "Escalade : étape en retard",
                    "L'étape « " + etape.getNomEtape() + " » était à décider pour le " + echeanceLisible
                            + " et reste sans décision.")) {
                instance.setEscaladeEnvoyeeLe(LocalDateTime.now());
                instanceRepository.save(instance);
            }
        }
    }

    private boolean notifier(WorkflowValidationInstance instance, WorkflowStep etape,
                             TransitionFranchieEvent evenement, List<DestinataireDto> destinataires,
                             String code, String titre, String message) {
        if (destinataires.isEmpty()) {
            log.warn("Relance {} non émise pour le dossier {} : aucun destinataire résolu.",
                    code, instance.getResourceId());
            return false;
        }
        String reference = instance.getReferenceLisible() == null ? instance.getResourceId()
                : instance.getReferenceLisible();
        for (DestinataireDto destinataire : destinataires) {
            notifications.deposer(DepotNotificationDto.builder()
                    .destinataireId(destinataire.getUserId())
                    .cleUnicite(code + ":" + instance.getId() + ":" + etape.getId()
                            + ":" + instance.getEtapeEntreeLe())
                    .code(code)
                    .source(instance.getResourceType())
                    .titre(titre + " – " + reference)
                    .message(message)
                    .resourceId(instance.getResourceId())
                    .resourceType(instance.getResourceType())
                    .lien(lienVersLeDossier.pour(instance.getResourceType(), instance.getResourceId()))
                    .gravite(GraviteNotification.URGENT)
                    .reveiller(true)
                    .build());
        }
        notificateurParEmail.notifier(etape, code, evenement, destinataires);
        return true;
    }

    private TransitionFranchieEvent evenement(WorkflowValidationInstance instance, WorkflowStep etape) {
        TransitionFranchieEvent evenement = new TransitionFranchieEvent(
                WorkflowValidationInstance.class.getName(), instance.getId().toString(),
                instance.getWorkflowCode(), null, instance.getEtatCode(), instance.getEtatCode(),
                "SYSTEM", "Relance automatique de l'étape « " + etape.getNomEtape() + " ».");
        evenement.setResourceId(instance.getResourceId());
        evenement.setResourceType(instance.getResourceType());
        return evenement;
    }

    private static Long identifiantEtape(String code) {
        try {
            return code == null ? null : Long.valueOf(code);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
