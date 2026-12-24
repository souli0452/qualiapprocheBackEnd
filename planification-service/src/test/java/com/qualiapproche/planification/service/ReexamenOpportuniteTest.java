package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.planification.client.CircuitClient;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.numerotation.NumerotationDesOpportunites;
import com.qualiapproche.planification.repository.CotationOpportuniteRepository;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.repository.MesureBeneficeRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Une opportunité reportée revient à la décision à sa date de réexamen, et la direction en est prévenue. */
class ReexamenOpportuniteTest {

    private static final LocalDate JOUR = LocalDate.of(2026, 12, 23);

    private final OpportuniteRepository depot = mock(OpportuniteRepository.class);
    private final CircuitClient moteur = mock(CircuitClient.class);
    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<MessageSortant> boite = mock(BoiteDEnvoi.class);
    private final OpportuniteService service = new OpportuniteService(depot, mock(CotationOpportuniteRepository.class),
            mock(MesureBeneficeRepository.class), mock(ProcessusService.class), mock(NumerotationDesOpportunites.class),
            mock(RisqueRepository.class), mock(Journal.class), mock(JournalPilotageRepository.class),
            mock(PermissionChecker.class), new CircuitDesOpportunites(moteur, boite), mock(CategorieService.class),
            mock(EngagementDesActions.class), mock(AnnonceAuxEnjeux.class));
    private final Opportunite reportee = new Opportunite();
    private final UUID circuitId = UUID.randomUUID();

    @BeforeEach
    void preparer() {
        reportee.setId(UUID.randomUUID());
        reportee.setReference("O-2026-001");
        reportee.setIntitule("Nouveau marché");
        reportee.setProcessusId(UUID.randomUUID());
        reportee.setPorteurId("porteur");
        reportee.setStatut(StatutOpportunite.EN_ATTENTE);
        reportee.setDateReexamen(JOUR);
        when(depot.findById(reportee.getId())).thenReturn(Optional.of(reportee));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private void circuitRendu(String cible) {
        WorkflowSummaryDto circuit = new WorkflowSummaryDto();
        circuit.setId(circuitId);
        circuit.setCibleId(cible);
        when(moteur.circuitReserve("OPPORTUNITE", "REEXAMEN")).thenReturn(circuit);
    }

    @Test
    @DisplayName("Le circuit s'ouvre directement à la décision ; un seul courriel, à la direction, porteur en copie")
    void retour_a_la_decision() {
        circuitRendu("REEXAMEN");

        assertThat(service.rouvrirSiReexamenEchu(reportee.getId(), JOUR)).isTrue();

        assertThat(reportee.getStatut()).isEqualTo(StatutOpportunite.EVALUEE);
        assertThat(reportee.getDateReexamen()).isNull();
        verify(moteur).ouvrir(eq(reportee.getId()), eq("OPPORTUNITE"), eq(circuitId), eq("O-2026-001"), any(), eq("porteur"));
        // Aucune étape n'est rejouée : c'est ce qui échouait, et ce qui écrivait à tort au porteur.
        verify(moteur, never()).valider(any(), any());
        ArgumentCaptor<Object> demande = ArgumentCaptor.forClass(Object.class);
        verify(boite).deposer(eq(AdressesMessagerie.DEMANDES_DE_COURRIEL), any(), demande.capture());
        assertThat((DemandeDeCourriel) demande.getValue()).satisfies(d -> {
            assertThat(d.getModele()).isEqualTo("opportuniteAReexaminer");
            assertThat(d.getDestinataires()).isEqualTo("DIRECTION");
            assertThat(d.getCopies()).isEqualTo("@PORTEUR");
        });
    }

    @Test
    @DisplayName("Sans circuit de réexamen, rien n'est ouvert et l'opportunité reste en attente")
    void sans_circuit_de_reexamen() {
        circuitRendu(null);

        assertThatThrownBy(() -> service.rouvrirSiReexamenEchu(reportee.getId(), JOUR))
                .isInstanceOf(BusinessException.class).hasMessageContaining("réexamen");
        verify(moteur, never()).ouvrir(any(), any(), any(), any(), any(), any());
        assertThat(reportee.getStatut()).isEqualTo(StatutOpportunite.EN_ATTENTE);
    }
}
