package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Slf4j
@Component
public class RelancePIPScheduler {

    private static final int JOURS_AVANT_ECHEANCE = 7;

    private final PartieInteresseeRepository piRepo;
    private final ExigencePIRepository exiRepo;
    private final NotificationPIService notificationService;

    public RelancePIPScheduler(PartieInteresseeRepository piRepo,
                               ExigencePIRepository exiRepo,
                               NotificationPIService notificationService) {
        this.piRepo = piRepo;
        this.exiRepo = exiRepo;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "0 0 7 * * MON-FRI")
    @Transactional(readOnly = true)
    public void relancerRevuesPeriodiques() {
        LocalDate today = LocalDate.now();
        log.info("[PIP] Relance revues périodiques — {}", today);

        // PI PERTINENTE dont la revue est dépassée
        piRepo.findAll().stream()
                .filter(pi -> pi.getStatut() == StatutPI.PERTINENTE
                        && pi.getDateProchainerRevue() != null
                        && !pi.getDateProchainerRevue().isAfter(today))
                .forEach(pi -> {
                    log.debug("[PIP] Revue échue: {} ({})", pi.getDenomination(), pi.getId());
                    notificationService.notifierRevueEchue(pi);
                });

        // PI déjà marquées A_REEXAMINER
        piRepo.findAll().stream()
                .filter(pi -> pi.getStatut() == StatutPI.A_REEXAMINER)
                .forEach(pi -> {
                    log.debug("[PIP] Rappel réexamen: {} ({})", pi.getDenomination(), pi.getId());
                    notificationService.notifierRevueEchue(pi);
                });

        log.info("[PIP] Relance revues terminée");
    }

    @Scheduled(cron = "0 0 8 * * MON-FRI")
    @Transactional(readOnly = true)
    public void relancerEcheancesExigences() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(JOURS_AVANT_ECHEANCE);
        log.info("[PIP] Relance échéances exigences — {} (horizon: {})", today, horizon);

        exiRepo.findAll().stream()
                .filter(e -> e.getStatut() == StatutExigence.RETENUE
                        && e.getDateApplication() != null
                        && !e.getDateApplication().isAfter(horizon))
                .forEach(e -> {
                    log.debug("[PIP] Échéance exigence: {} ({})", e.getReference(), e.getId());
                    notificationService.notifierEcheanceExigence(e);
                });

        log.info("[PIP] Relance échéances exigences terminée");
    }
}
