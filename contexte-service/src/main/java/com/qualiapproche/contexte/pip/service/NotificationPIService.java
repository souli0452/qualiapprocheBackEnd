package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.event.ExigenceEcheanceEvent;
import com.qualiapproche.contexte.pip.event.PIRevueEvent;
import com.qualiapproche.contexte.pip.event.PIStatutChangeEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
public class NotificationPIService {

    private final ApplicationEventPublisher eventPublisher;

    public NotificationPIService(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void notifierChangementStatut(PartieInteressee pi, StatutPI nouveauStatut) {
        eventPublisher.publishEvent(new PIStatutChangeEvent(
                pi.getId(),
                pi.getReference(),
                pi.getDenomination(),
                nouveauStatut,
                pi.getResponsableId(),
                null
        ));
    }

    public void notifierRevueEchue(PartieInteressee pi) {
        eventPublisher.publishEvent(new PIRevueEvent(
                pi.getId(),
                pi.getReference(),
                pi.getDenomination(),
                pi.getDateProchainerRevue(),
                pi.getResponsableId(),
                null
        ));
    }

    public void notifierEcheanceExigence(ExigencePI exigence) {
        LocalDate today = LocalDate.now();
        LocalDate echeance = exigence.getDateEcheance() != null
                ? exigence.getDateEcheance()
                : exigence.getDateApplication();
        long joursRestants = echeance != null ? ChronoUnit.DAYS.between(today, echeance) : 0L;
        eventPublisher.publishEvent(new ExigenceEcheanceEvent(
                exigence.getId(),
                exigence.getReference(),
                exigence.getLibelle(),
                exigence.getPartieInteresseeDenomination(),
                echeance,
                exigence.getResponsableExigenceId(),
                joursRestants,
                null
        ));
    }
}
