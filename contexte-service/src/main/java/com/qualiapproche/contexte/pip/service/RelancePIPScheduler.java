package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

/**
 * Rappels périodiques des revues PI et des échéances d'exigences.
 * Modèle : {@link com.qualiapproche.contexte.job.RondeDesActions} (C7).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RelancePIPScheduler {

    private static final int JOURS_AVANT_ECHEANCE = 7;

    private final PartieInteresseeRepository piRepo;
    private final ExigencePIRepository exiRepo;
    private final NotificationPIService notificationService;
    private final TransactionTemplate transactions;

    @Scheduled(cron = "${qualisira.pip.revues-cron:0 0 7 * * MON-FRI}")
    @SchedulerLock(name = "pip-rappels-revues", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void relancerRevuesPeriodiques() {
        relancerRevuesPeriodiques(LocalDate.now());
    }

    void relancerRevuesPeriodiques(LocalDate jour) {
        for (PartieInteressee pi : piRepo.findByStatutAndDateProchainerRevueLessThanEqual(StatutPI.PERTINENTE, jour)) {
            try {
                transactions.executeWithoutResult(t -> notificationService.notifierRevueEchue(pi));
            } catch (RuntimeException e) {
                log.error("Rappel de revue PI {} impossible : {}", pi.getId(), e.getMessage());
            }
        }
        for (PartieInteressee pi : piRepo.findByStatut(StatutPI.A_REEXAMINER)) {
            try {
                transactions.executeWithoutResult(t -> notificationService.notifierRevueEchue(pi));
            } catch (RuntimeException e) {
                log.error("Rappel reexamen PI {} impossible : {}", pi.getId(), e.getMessage());
            }
        }
    }

    @Scheduled(cron = "${qualisira.pip.exigences-cron:0 0 8 * * MON-FRI}")
    @SchedulerLock(name = "pip-rappels-exigences", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void relancerEcheancesExigences() {
        relancerEcheancesExigences(LocalDate.now());
    }

    void relancerEcheancesExigences(LocalDate jour) {
        LocalDate horizon = jour.plusDays(JOURS_AVANT_ECHEANCE);
        List<ExigencePI> exigences = exiRepo.findByStatutAndDateEcheanceLessThanEqual(StatutExigence.RETENUE, horizon);
        for (ExigencePI exigence : exigences) {
            try {
                transactions.executeWithoutResult(t -> notificationService.notifierEcheanceExigence(exigence));
            } catch (RuntimeException e) {
                log.error("Rappel echeance exigence {} impossible : {}", exigence.getId(), e.getMessage());
            }
        }
    }
}
