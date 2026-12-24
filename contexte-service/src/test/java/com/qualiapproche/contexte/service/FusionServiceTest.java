package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Facteur;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.FacteurRepository;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FusionServiceTest {

    private final EnjeuRepository depot = mock(EnjeuRepository.class);
    private final FacteurRepository facteurs = mock(FacteurRepository.class);
    private final ActionEnjeuRepository actions = mock(ActionEnjeuRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final CircuitDesEnjeux circuit = mock(CircuitDesEnjeux.class);
    private final LiensAvecLesRisques liens = mock(LiensAvecLesRisques.class);
    private final ActionsContributivesService contributives = mock(ActionsContributivesService.class);
    private final FusionService service = new FusionService(depot, mock(EnjeuService.class), facteurs, actions,
            new AccesAuxEnjeux(depot, perm), circuit, liens, contributives, mock(Journal.class));
    private final Enjeu absorbe = valide("ENJ-2026-001");
    private final Enjeu cible = valide("ENJ-2026-002");

    private Enjeu valide(String reference) {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        e.setReference(reference);
        e.setStatut(StatutEnjeu.PERTINENT);
        when(depot.findByIdAndDirectionId(eq(e.getId()), any())).thenReturn(Optional.of(e));
        return e;
    }

    @BeforeEach
    void preparer() {
        Connexion.en(Fiches.DIRECTION, null);
        when(perm.detient(PermissionsEnjeux.GESTION)).thenReturn(true);
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(depot.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("L'enjeu absorbé est archivé en disant où ; l'autre reçoit facteurs, processus et liens (RG-ENJ-061)")
    void fusion() {
        Facteur facteur = new Facteur();
        when(facteurs.findAllByEnjeuId(absorbe.getId())).thenReturn(List.of(facteur));

        service.fusionner(absorbe.getId(), cible.getId());

        assertThat(absorbe.isArchive()).isTrue();
        assertThat(absorbe.getMotifArchivage()).isEqualTo("Fusionné dans ENJ-2026-002");
        assertThat(cible.getProcessus()).hasSize(2);
        assertThat(facteur.getEnjeuId()).isEqualTo(cible.getId());
        verify(liens).transferer(absorbe, cible);
        verify(contributives).transferer(absorbe.getId(), cible.getId());
    }

    @Test
    @DisplayName("Ni dans lui-même, ni avec des actions en cours, ni d'un confidentiel vers un enjeu ouvert à tous")
    void refus() {
        assertThatThrownBy(() -> service.fusionner(cible.getId(), cible.getId())).hasMessageContaining("l'autre enjeu");
        absorbe.setConfidentiel(true);
        when(perm.detient(PermissionsEnjeux.CONFIDENTIEL)).thenReturn(true);
        assertThatThrownBy(() -> service.fusionner(absorbe.getId(), cible.getId())).hasMessageContaining("confidentiel");
        absorbe.setConfidentiel(false);
        when(actions.existsByEnjeuIdAndStatutIn(eq(absorbe.getId()), any())).thenReturn(true);
        assertThatThrownBy(() -> service.fusionner(absorbe.getId(), cible.getId())).hasMessageContaining("actions en cours");
        assertThat(absorbe.isArchive()).isFalse();
    }
}
