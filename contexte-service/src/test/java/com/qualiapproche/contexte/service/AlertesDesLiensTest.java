package com.qualiapproche.contexte.service;

import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlertesDesLiensTest {

    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final CircuitDesEnjeux circuit = mock(CircuitDesEnjeux.class);
    private final AlertesDesLiens alertes = new AlertesDesLiens(enjeux, circuit);
    private final Enjeu enjeu = Fiches.evalue(Priorite.MOYENNE);

    private void survient(RisqueLieModifie.Evenement evenement) {
        when(enjeux.findAllByDirectionIdAndIdIn(any(), any())).thenReturn(List.of(enjeu));
        alertes.prevenir(new RisqueLieModifie(Fiches.DIRECTION, List.of(enjeu.getId()), "RSQ-2026-004", "Rejet de factures", evenement));
    }

    @Test
    @DisplayName("Un risque lié devient critique : le responsable est prévenu, aucune revue ne s'ouvre")
    void critique() {
        survient(RisqueLieModifie.Evenement.CRITIQUE);

        verify(circuit).demanderUnCourriel(eq(enjeu.getId()), eq("enjeuEvenementLie"), any(), any(), any());
        verify(circuit, never()).ouvrirLaRevue(any());
    }

    @Test
    @DisplayName("Lié à un enjeu non pertinent, il se signale ; à un enjeu pertinent, non (RG-ENJ-076)")
    void incoherence() {
        survient(RisqueLieModifie.Evenement.LIE);
        verify(circuit, never()).demanderUnCourriel(any(), any(), any(), any(), any());

        enjeu.setNiveauPertinence(NiveauPertinence.NON_PERTINENT);
        survient(RisqueLieModifie.Evenement.LIE);

        verify(circuit).demanderUnCourriel(eq(enjeu.getId()), eq("enjeuLienIncoherent"), any(), any(), any());
    }
}
