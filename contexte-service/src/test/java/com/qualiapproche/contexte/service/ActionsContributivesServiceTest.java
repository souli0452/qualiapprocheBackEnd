package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.ActionContributive;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.ActionContributiveRepository;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.PreuveRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ActionsContributivesServiceTest {

    private final ActionContributiveRepository depot = mock(ActionContributiveRepository.class);
    private final ActionEnjeuRepository actions = mock(ActionEnjeuRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final AccesAuxEnjeux acces = new AccesAuxEnjeux(enjeux, perm);
    private final ActionsContributivesService service = new ActionsContributivesService(depot, actions, enjeux, acces,
            new PresentationDesActions(mock(PreuveRepository.class), acces), mock(Journal.class));
    private final Enjeu enjeu = connu(Fiches.complete(StatutEnjeu.EN_EVALUATION));
    private final Enjeu source = connu(Fiches.complete(StatutEnjeu.EN_TRAITEMENT));
    private final ActionEnjeu action = Fiches.action(source);

    private Enjeu connu(Enjeu e) {
        when(enjeux.findByIdAndDirectionId(eq(e.getId()), any())).thenReturn(Optional.of(e));
        when(enjeux.findById(e.getId())).thenReturn(Optional.of(e));
        return e;
    }

    @BeforeEach
    void preparer() {
        Connexion.en(Fiches.DIRECTION, null);
        enjeu.setResponsableId("utilisateur");
        action.setNumero("A-2027-004");
        action.setStatut(StatutAction.A_REALISER);
        when(actions.findById(action.getId())).thenReturn(Optional.of(action));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Un enjeu cite l'action d'un autre : l'action garde son origine (RG-ENJ-163)")
    void citer() {
        service.citer(enjeu.getId(), action.getId());

        ArgumentCaptor<ActionContributive> lien = ArgumentCaptor.forClass(ActionContributive.class);
        verify(depot).saveAndFlush(lien.capture());
        assertThat(lien.getValue().getEnjeuId()).isEqualTo(enjeu.getId());
        assertThat(action.getEnjeuId()).isEqualTo(source.getId());
        verify(actions, never()).save(any());
    }

    @Test
    @DisplayName("Ni sa propre action, ni un brouillon, ni deux fois la même, ni celle d'un enjeu confidentiel qu'on ne voit pas")
    void refus() {
        assertThatThrownBy(() -> service.citer(enjeu.getId(), null)).hasMessageContaining("Choisissez");
        action.setStatut(StatutAction.BROUILLON);
        assertThatThrownBy(() -> service.citer(enjeu.getId(), action.getId())).hasMessageContaining("engagée");
        action.setStatut(StatutAction.SOLDEE);
        when(depot.existsByEnjeuIdAndActionId(enjeu.getId(), action.getId())).thenReturn(true);
        assertThatThrownBy(() -> service.citer(enjeu.getId(), action.getId())).hasMessageContaining("déjà citée");
        source.setConfidentiel(true);
        assertThatThrownBy(() -> service.citer(enjeu.getId(), action.getId())).hasMessageContaining("Aucune action");
        action.setEnjeuId(enjeu.getId());
        assertThatThrownBy(() -> service.citer(enjeu.getId(), action.getId())).hasMessageContaining("déjà dans le plan");
    }

    @Test
    @DisplayName("Une action citée d'un enjeu devenu confidentiel ne se montre plus à qui ne le voit pas")
    void confidentielle() {
        ActionContributive lien = new ActionContributive();
        lien.setActionId(action.getId());
        when(depot.findAllByEnjeuIdOrderByCreatedAtAsc(enjeu.getId())).thenReturn(List.of(lien));
        when(actions.findAllById(any())).thenReturn(List.of(action));
        when(enjeux.findAllById(any())).thenReturn(List.of(source));
        assertThat(service.liste(enjeu.getId())).hasSize(1);

        source.setConfidentiel(true);

        assertThat(service.liste(enjeu.getId())).isEmpty();
    }
}
