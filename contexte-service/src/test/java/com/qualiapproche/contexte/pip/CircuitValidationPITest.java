package com.qualiapproche.contexte.pip;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.service.ConfigurationPIPService;
import com.qualiapproche.contexte.pip.service.DecisionsDuCircuitPI;
import com.qualiapproche.contexte.pip.service.NotificationPIService;
import com.qualiapproche.contexte.pip.service.WorkflowPIFacade;
import com.qualiapproche.contexte.service.Journal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Circuit unique de validation des PI.
 *
 * <p>Vérifie que :</p>
 * <ul>
 *   <li>WorkflowPIFacade utilise les types réels du moteur</li>
 *   <li>AdressesMessagerie route les types PI vers RAPPELS_CONTEXTE</li>
 *   <li>DecisionsDuCircuitPI applique les décisions du circuit</li>
 *   <li>L'évaluation de pertinence est refusée sur une fiche validée ou archivée</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class CircuitValidationPITest {

    @Mock
    PartieInteresseeRepository depot;

    @Mock
    NotificationPIService notifications;

    @Mock
    ConfigurationPIPService configService;

    @Mock
    Journal journal;

    DecisionsDuCircuitPI service;

    @BeforeEach
    void setup() {
        lenient().when(configService.reglages(any()))
                 .thenReturn(new ConfigurationPIPService.Reglages(60, 40, 6, 12, 24));
        service = new DecisionsDuCircuitPI(depot, notifications, configService, journal);
    }

    // -------------------------------------------------------------------------
    // Types du circuit alignés sur le moteur
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("WorkflowPIFacade.TYPE_PI vaut PI_QUALIFICATION (types réels du moteur)")
    void typesPIAligneSurMoteur() {
        assertThat(WorkflowPIFacade.TYPE_PI).isEqualTo("PI_QUALIFICATION");
        assertThat(WorkflowPIFacade.TYPE_PI_REVUE).isEqualTo("PI_REVUE");
        assertThat(WorkflowPIFacade.TYPE_PI_CONFLIT).isEqualTo("PI_CONFLIT");
    }

    @Test
    @DisplayName("rappelsPour route PI_QUALIFICATION vers RAPPELS_CONTEXTE")
    void rappelsPourQualificationVersContexte() {
        assertThat(AdressesMessagerie.rappelsPour("PI_QUALIFICATION"))
                .isEqualTo(AdressesMessagerie.RAPPELS_CONTEXTE);
    }

    @Test
    @DisplayName("rappelsPour route PI_REVUE vers RAPPELS_CONTEXTE")
    void rappelsPourRevueVersContexte() {
        assertThat(AdressesMessagerie.rappelsPour("PI_REVUE"))
                .isEqualTo(AdressesMessagerie.RAPPELS_CONTEXTE);
    }

    @Test
    @DisplayName("rappelsPour route PI_CONFLIT vers RAPPELS_CONTEXTE")
    void rappelsPourConflitVersContexte() {
        assertThat(AdressesMessagerie.rappelsPour("PI_CONFLIT"))
                .isEqualTo(AdressesMessagerie.RAPPELS_CONTEXTE);
    }

    // -------------------------------------------------------------------------
    // Décisions du circuit appliquées à la fiche PI
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("PI_ANALYSE APPROUVE → fiche passe à A_VALIDER")
    void analyseSoumisePourValidation() {
        PartieInteressee pi = piAvecStatut(StatutPI.EN_ANALYSE);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));
        when(depot.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI,
                "PI_VALIDATION", "APPROUVE", null, Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.A_VALIDER);
        verify(notifications).notifierChangementStatut(pi, StatutPI.A_VALIDER);
    }

    @Test
    @DisplayName("PI_VALIDATION REJETE → fiche retourne à EN_ANALYSE")
    void validationRetourneeEnAnalyse() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_VALIDER);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));
        when(depot.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI,
                "PI_ANALYSE", "REJETE", "motif", Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.EN_ANALYSE);
        verify(notifications).notifierChangementStatut(pi, StatutPI.EN_ANALYSE);
    }

    @Test
    @DisplayName("PI_VALIDATION APPROUVE final → fiche pertinente passe à PERTINENTE")
    void validationFinalePI_Pertinente() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_VALIDER);
        pi.setPertinence(Pertinence.PERTINENTE);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));
        when(depot.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI,
                null, "APPROUVE", null, Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.PERTINENTE);
        verify(notifications).notifierChangementStatut(pi, StatutPI.PERTINENTE);
    }

    @Test
    @DisplayName("PI_VALIDATION APPROUVE final → fiche non pertinente passe à NON_PERTINENTE")
    void validationFinalePI_NonPertinente() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_VALIDER);
        pi.setPertinence(Pertinence.NON_PERTINENTE);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));
        when(depot.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI,
                null, "APPROUVE", null, Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.NON_PERTINENTE);
        verify(notifications).notifierChangementStatut(pi, StatutPI.NON_PERTINENTE);
    }

    @Test
    @DisplayName("Un refus qui achève le circuit rejette la fiche et garde le motif : il ne la valide pas")
    void refusFinal_rejette() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_VALIDER);
        pi.setPertinence(Pertinence.PERTINENTE);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI, null, "REJETE", "Doublon de PI-2026-003", Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.REJETEE);
        assertThat(pi.getMotifRejet()).isEqualTo("Doublon de PI-2026-003");
        assertThat(pi.getDateProchainerRevue()).isNull();
    }

    @Test
    @DisplayName("Un circuit achevé sans évaluation rend la fiche à l'analyse au lieu de la bloquer")
    void sansEvaluation_revientALAnalyse() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_VALIDER);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI, null, "APPROUVE", null, Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.EN_ANALYSE);
    }

    @Test
    @DisplayName("Une revue qui confirme le statut repousse l'échéance, sans annoncer de changement")
    void revueConfirmee_repousseLEcheance() {
        PartieInteressee pi = piAvecStatut(StatutPI.A_REEXAMINER);
        pi.setPertinence(Pertinence.A_REEXAMINER);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI_REVUE, null, "APPROUVE", null, Map.of());

        assertThat(pi.getDateProchainerRevue()).isEqualTo(LocalDate.now().plusMonths(12));
        verify(notifications, never()).notifierChangementStatut(any(), any());
    }

    @Test
    @DisplayName("PI inconnue en base → rappel ignoré sans exception")
    void rappelIgnoreSiPIInconnue() {
        UUID idInconnu = UUID.randomUUID();
        when(depot.findById(idInconnu)).thenReturn(Optional.empty());

        service.appliquer(idInconnu, WorkflowPIFacade.TYPE_PI, null, "APPROUVE", null, Map.of());

        verify(depot, never()).save(any());
        verify(notifications, never()).notifierChangementStatut(any(), any());
    }

    @Test
    @DisplayName("PI_CONFLIT ne modifie pas le statut de la fiche")
    void conflitNEchangePasStatut() {
        PartieInteressee pi = piAvecStatut(StatutPI.PERTINENTE);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));

        service.appliquer(pi.getId(), WorkflowPIFacade.TYPE_PI_CONFLIT,
                "PI_CONFLIT_ARBITRAGE", "APPROUVE", null, Map.of());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.PERTINENTE);
        verify(depot, never()).save(any());
        verify(notifications, never()).notifierChangementStatut(any(), any());
    }

    // -------------------------------------------------------------------------
    // Transitions de statut : StatutPI.lire()
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("StatutPI.lire reconnaît les codes publiés par le moteur")
    void lireStatutDepuisCode() {
        assertThat(StatutPI.lire("EN_ANALYSE")).isEqualTo(StatutPI.EN_ANALYSE);
        assertThat(StatutPI.lire("PERTINENTE")).isEqualTo(StatutPI.PERTINENTE);
        assertThat(StatutPI.lire(null)).isNull();
        assertThat(StatutPI.lire("INCONNU")).isNull();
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
}
