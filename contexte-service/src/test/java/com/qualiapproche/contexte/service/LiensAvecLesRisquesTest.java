package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.client.RisquesClient;
import com.qualiapproche.contexte.dto.ElementLieDto;
import com.qualiapproche.contexte.dto.LienRisqueSaisie;
import com.qualiapproche.contexte.dto.LiensRisquesDto;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.NatureDuLien;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.repository.CategorieRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LiensAvecLesRisquesTest {

    private final RisquesClient risques = mock(RisquesClient.class);
    private final AccesAuxEnjeux acces = mock(AccesAuxEnjeux.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final LiensAvecLesRisques service = new LiensAvecLesRisques(risques, acces, mock(CategorieRepository.class), perm,
            mock(Journal.class));
    private final Enjeu enjeu = Fiches.evalue(Priorite.MOYENNE);

    @BeforeEach
    void preparer() {
        enjeu.setStatut(StatutEnjeu.PERTINENT);
        enjeu.setDateDerniereRevue(LocalDate.now());
        when(acces.exiger(enjeu.getId())).thenReturn(enjeu);
    }

    @Test
    @DisplayName("Le module Risques en panne : l'enjeu se consulte, l'onglet le dit")
    void indisponible() {
        when(risques.liens(any())).thenThrow(new IllegalStateException("panne"));

        LiensRisquesDto liens = service.liste(enjeu.getId());

        assertThat(liens.disponible()).isFalse();
        assertThat(liens.message()).contains("temporairement indisponible");
    }

    @Test
    @DisplayName("Un lien porte par défaut « découle de », dans les mots du module Risques")
    void lien() {
        UUID element = UUID.randomUUID();
        when(risques.liens(any())).thenReturn(new RisquesClient.LiensPublies(List.of(new RisquesClient.LienPublie(enjeu.getId(), "RISQUE",
                element, "RSQ-2026-004", "Rejet de factures", "En analyse", "Élevé", false, false, "Finance", "A_L_ORIGINE"))));

        LiensRisquesDto liens = service.lier(enjeu.getId(), new LienRisqueSaisie(TypeElementLie.RISQUE, element, null, null));

        ArgumentCaptor<RisquesClient.LienDemande> demande = ArgumentCaptor.forClass(RisquesClient.LienDemande.class);
        verify(risques).lier(demande.capture());
        assertThat(demande.getValue().nature()).isEqualTo("A_L_ORIGINE");
        assertThat(demande.getValue().justification()).contains(enjeu.getReference());
        assertThat(liens.elements()).extracting(ElementLieDto::nature).containsExactly(NatureDuLien.DECOULE_DE);
    }

    @Test
    @DisplayName("Un enjeu jamais validé ne se lie pas ; proposer un risque suit le sens de l'influence")
    void proposition() {
        when(perm.detient(any(String[].class))).thenReturn(true);
        enjeu.setSens(SensInfluence.FAVORABLE);
        assertThat(service.proposer(enjeu.getId(), null).type()).isEqualTo(TypeElementLie.OPPORTUNITE);

        enjeu.setDateDerniereRevue(null);
        assertThatThrownBy(() -> service.lier(enjeu.getId(), new LienRisqueSaisie(TypeElementLie.RISQUE, UUID.randomUUID(), null, null)))
                .hasMessageContaining("une fois validé");
    }
}
