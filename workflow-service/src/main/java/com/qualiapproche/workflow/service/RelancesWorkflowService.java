package com.qualiapproche.workflow.service;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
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
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RelancesWorkflowService {

    private final WorkflowValidationInstanceRepository instanceRepository;
    private final WorkflowStepRepository stepRepository;
    private final DestinatairesDeLEtape destinatairesDeLEtape;
    private final DestinatairesEtapeService destinatairesEtapeService;
    private final NotificationsUtilisateurService notifications;
    private final NotificateurEtapeParEmail notificateurParEmail;
    private final LienVersLeDossier lienVersLeDossier;

    @Value("${workflow.relances.r1-decalage-jours:0}")
    private int decalageR1;

    @Value("${workflow.relances.r2-decalage-jours:1}")
    private int decalageR2;

    @Value("${workflow.relances.escalade-decalage-jours:2}")
    private int decalageEscalade;

    public void executer(LocalDate jour) {
        Map<Long, WorkflowStep> etapes = stepRepository.findByDelaiJoursIsNotNull().stream()
                .filter(etape -> etape.getId() != null && etape.getDelaiJours() != null
                        && etape.getDelaiJours() > 0)
                .collect(Collectors.toMap(WorkflowStep::getId, Function.identity()));
        if (etapes.isEmpty()) {
            return;
        }

        for (WorkflowValidationInstance instance : instanceRepository.findByStatus(ValidationStatus.EN_COURS)) {
            Long etapeId = identifiantEtape(instance.getEtatCode());
            WorkflowStep etape = etapeId == null ? null : etapes.get(etapeId);
            if (etape == null || instance.getEtapeEntreeLe() == null) {
                continue;
            }
            try {
                relancer(instance, etape, jour);
            } catch (Exception e) {
                log.error("Relance impossible pour le dossier {} à l'étape {} : {}",
                        instance.getResourceId(), etape.getCode(), e.getMessage());
            }
        }
    }

    private void relancer(WorkflowValidationInstance instance, WorkflowStep etape, LocalDate jour) {
        LocalDate echeance = instance.getEtapeEntreeLe().toLocalDate().plusDays(etape.getDelaiJours());
        TransitionFranchieEvent evenement = evenement(instance, etape);

        if (instance.getR1EnvoyeeLe() == null && atteint(jour, echeance, decalageR1)) {
            List<DestinataireDto> destinataires = destinatairesDeLEtape.resoudre(etape, evenement);
            if (notifier(instance, etape, evenement, destinataires, "R1",
                    "Première relance : décision en retard",
                    "Le délai de l'étape « " + etape.getNomEtape() + " » est dépassé. Merci de décider.")) {
                instance.setR1EnvoyeeLe(LocalDateTime.now());
                instanceRepository.save(instance);
            }
        } else if (instance.getR1EnvoyeeLe() != null && instance.getR2EnvoyeeLe() == null
                && atteint(jour, echeance, decalageR2)) {
            List<DestinataireDto> destinataires = destinatairesDeLEtape.resoudre(etape, evenement);
            if (notifier(instance, etape, evenement, destinataires, "R2",
                    "Deuxième relance : décision toujours attendue",
                    "L'étape « " + etape.getNomEtape() + " » reste en retard malgré la première relance.")) {
                instance.setR2EnvoyeeLe(LocalDateTime.now());
                instanceRepository.save(instance);
            }
        } else if (instance.getR2EnvoyeeLe() != null && instance.getEscaladeEnvoyeeLe() == null
                && etape.getRoleEscalade() != null && !etape.getRoleEscalade().isBlank()
                && atteint(jour, echeance, decalageEscalade)) {
            List<DestinataireDto> destinataires = destinatairesEtapeService.destinatairesDuRole(
                    etape.getRoleEscalade(), instance.getStructureId());
            if (notifier(instance, etape, evenement, destinataires, "R3",
                    "Escalade : étape en retard",
                    "L'étape « " + etape.getNomEtape() + " » vous est escaladée après deux relances.")) {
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

    private static boolean atteint(LocalDate jour, LocalDate echeance, int decalage) {
        return !jour.isBefore(echeance.plusDays(decalage));
    }

    private static Long identifiantEtape(String code) {
        try {
            return code == null ? null : Long.valueOf(code);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
