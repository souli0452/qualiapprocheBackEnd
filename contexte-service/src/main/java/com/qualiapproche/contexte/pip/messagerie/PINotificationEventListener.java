package com.qualiapproche.contexte.pip.messagerie;

import com.qualiapproche.contexte.pip.event.ExigenceEcheanceEvent;
import com.qualiapproche.contexte.pip.event.PIRevueEvent;
import com.qualiapproche.contexte.pip.event.PIStatutChangeEvent;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Dépose les courriels du module dans la transaction du geste qui les motive : un geste annulé
 * n'annonce rien, et la boîte d'envoi se charge du reste. Déposés après la validation, ils
 * n'étaient jamais écrits en base.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PINotificationEventListener {

    private final NotificationsPIPParCourriel notifications;
    private final PartieInteresseeRepository piRepo;
    private final ExigencePIRepository exiRepo;

    @EventListener
    public void surChangementStatut(PIStatutChangeEvent event) {
        piRepo.findById(event.piId()).ifPresentOrElse(pi -> {
            if (event.statut() == StatutPI.EN_ANALYSE) {
                notifications.notifierSoumission(pi, event.lien());
            } else if (event.statut() == StatutPI.PERTINENTE
                    || event.statut() == StatutPI.NON_PERTINENTE
                    || event.statut() == StatutPI.A_REEXAMINER) {
                notifications.notifierValidation(pi, event.lien());
            } else if (event.statut() == StatutPI.REJETEE) {
                notifications.notifierRejet(pi, pi.getMotifRejet(), event.lien());
            }
        }, () -> log.warn("PI {} introuvable lors de la notification de statut.", event.piId()));
    }

    @EventListener
    public void surEcheanceExigence(ExigenceEcheanceEvent event) {
        exiRepo.findById(event.exigenceId()).ifPresent(exi ->
                notifications.notifierEcheanceExigence(exi, event.joursRestants(), event.lien()));
    }

    @EventListener
    public void surRevue(PIRevueEvent event) {
        piRepo.findById(event.piId()).ifPresent(pi ->
                notifications.notifierRevue(pi, event.dateRevuePrevue(), event.lien()));
    }
}
