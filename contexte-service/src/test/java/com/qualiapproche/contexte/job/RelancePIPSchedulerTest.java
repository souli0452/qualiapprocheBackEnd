package com.qualiapproche.contexte.job;

import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutExigence;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.repository.ExigencePIRepository;
import com.qualiapproche.contexte.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.service.NotificationPIService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Scheduler PIP : verrou, cron externalisé, dateEcheance.
 */
@ExtendWith(MockitoExtension.class)
class RelancePIPSchedulerTest {

    @Mock
    PartieInteresseeRepository piRepo;

    @Mock
    ExigencePIRepository exiRepo;

    @Mock
    NotificationPIService notificationService;

    RelancePIPScheduler scheduler;

    @BeforeEach
    void setup() {
        TransactionTemplate tx = mock(TransactionTemplate.class);
        lenient().doAnswer(inv -> {
            inv.<java.util.function.Consumer<org.springframework.transaction.TransactionStatus>>getArgument(0)
                    .accept(null);
            return null;
        }).when(tx).executeWithoutResult(any());
        scheduler = new RelancePIPScheduler(piRepo, exiRepo, notificationService, tx);
    }

    // -------------------------------------------------------------------------
    // Revues périodiques
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("PI PERTINENTE avec revue echue → notification envoyee")
    void revueEchuePertinente_notifiee() {
        LocalDate hier = LocalDate.now().minusDays(1);
        PartieInteressee pi = piAvecStatut(StatutPI.PERTINENTE);
        pi.setDateProchainerRevue(hier);
        when(piRepo.findByStatutAndArchiveFalseAndDateProchainerRevueLessThanEqual(StatutPI.PERTINENTE, LocalDate.now()))
                .thenReturn(List.of(pi));
        when(piRepo.findByStatutAndArchiveFalse(StatutPI.A_REEXAMINER)).thenReturn(List.of());

        scheduler.relancerRevuesPeriodiques(LocalDate.now());

        verify(notificationService).notifierRevueEchue(pi);
    }

    @Test
    @DisplayName("PI A_REEXAMINER → rappel envoye")
    void piAReexaminer_rappelEnvoye() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_REEXAMINER);
        when(piRepo.findByStatutAndArchiveFalseAndDateProchainerRevueLessThanEqual(any(), any())).thenReturn(List.of());
        when(piRepo.findByStatutAndArchiveFalse(StatutPI.A_REEXAMINER)).thenReturn(List.of(pi));

        scheduler.relancerRevuesPeriodiques(LocalDate.now());

        verify(notificationService).notifierRevueEchue(pi);
    }

    // -------------------------------------------------------------------------
    // Echéances exigences via dateEcheance (non dateApplication)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("Exigence RETENUE dans l'horizon → notifiee via dateEcheance")
    void exigenceRetenueDansHorizon_notifiee() {
        LocalDate aujourd_hui = LocalDate.now();
        LocalDate horizon = aujourd_hui.plusDays(7);
        ExigencePI e = exigenceAvecStatut(StatutExigence.RETENUE);
        e.setDateEcheance(aujourd_hui.plusDays(3));
        when(exiRepo.aRelancer(StatutExigence.RETENUE, horizon))
                .thenReturn(List.of(e));

        scheduler.relancerEcheancesExigences(aujourd_hui);

        verify(notificationService).notifierEcheanceExigence(e);
    }

    @Test
    @DisplayName("Aucune exigence dans l'horizon → aucune notification")
    void aucuneExigenceDansHorizon_aucuneNotification() {
        scheduler.relancerEcheancesExigences(LocalDate.now());
        verify(notificationService, never()).notifierEcheanceExigence(any());
    }

    // -------------------------------------------------------------------------
    // helpers
    // -------------------------------------------------------------------------

    private static PartieInteressee piAvecStatut(StatutPI statut) {
        PartieInteressee pi = new PartieInteressee();
        pi.setId(UUID.randomUUID());
        pi.setStatut(statut);
        return pi;
    }

    private static ExigencePI exigenceAvecStatut(StatutExigence statut) {
        ExigencePI e = new ExigencePI();
        e.setId(UUID.randomUUID());
        e.setStatut(statut);
        return e;
    }
}
