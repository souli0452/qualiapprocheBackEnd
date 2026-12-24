package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccesAuxEnjeuxTest {

    private final EnjeuRepository depot = mock(EnjeuRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final AccesAuxEnjeux acces = new AccesAuxEnjeux(depot, perm);

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    /** Le compte connecté porte l'identifiant « utilisateur ». */
    private Enjeu enjeu(StatutEnjeu statut) {
        Connexion.sansDirection(Fiches.DIRECTION);
        Enjeu e = Fiches.complete(statut);
        when(depot.findByIdAndDirectionId(e.getId(), Fiches.DIRECTION)).thenReturn(Optional.of(e));
        return e;
    }

    @Test
    @DisplayName("Un enjeu confidentiel est introuvable pour qui ne peut pas le voir, sauf son créateur et son responsable")
    void confidentiel() {
        Enjeu e = enjeu(StatutEnjeu.EN_EVALUATION);
        e.setConfidentiel(true);
        assertThatThrownBy(() -> acces.exiger(e.getId())).isInstanceOf(BusinessException.class)
                .satisfies(x -> assertThat(((BusinessException) x).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        e.setResponsableId("utilisateur");
        assertThat(acces.exiger(e.getId())).isSameAs(e);
        e.setResponsableId("autre");
        when(perm.detient("ENJ_CONFIDENTIAL")).thenReturn(true);
        assertThat(acces.exiger(e.getId())).isSameAs(e);
    }

    @Test
    @DisplayName("Un enjeu d'une autre direction est introuvable, et non interdit (TST-ENJ-60)")
    void autreDirection() {
        Connexion.sansDirection(UUID.randomUUID());
        assertThatThrownBy(() -> acces.exiger(UUID.randomUUID()))
                .satisfies(x -> assertThat(((BusinessException) x).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("Le brouillon est à son créateur, l'évaluation au responsable, et la fiche se fige ensuite")
    void modification() {
        Enjeu brouillon = enjeu(StatutEnjeu.BROUILLON);
        assertThat(acces.modifiable(brouillon)).isFalse();
        brouillon.setCreatedById("utilisateur");
        assertThat(acces.modifiable(brouillon)).isTrue();

        brouillon.setStatut(StatutEnjeu.EN_EVALUATION);
        assertThat(acces.modifiable(brouillon)).isFalse();
        brouillon.setResponsableId("utilisateur");
        assertThat(acces.modifiable(brouillon)).isTrue();

        brouillon.setStatut(StatutEnjeu.PERTINENT);
        when(perm.detient("ENJ_MANAGE")).thenReturn(true);
        assertThatThrownBy(() -> acces.exigerModifiable(brouillon)).hasMessageContaining("Pertinent");
    }

    @Test
    @DisplayName("Le valideur est averti quand il a créé l'enjeu ou en répond, et seulement à la validation (RG-ENJ-045)")
    void jugeEtPartie() {
        Enjeu e = enjeu(StatutEnjeu.A_VALIDER);
        e.setCreatedById("utilisateur");
        assertThat(acces.jugeEtPartie(e)).isFalse();
        when(perm.detient("ENJ_VALIDATE")).thenReturn(true);
        assertThat(acces.jugeEtPartie(e)).isTrue();
        e.setCreatedById("autre");
        assertThat(acces.jugeEtPartie(e)).isFalse();
        e.setResponsableId("utilisateur");
        assertThat(acces.jugeEtPartie(e)).isTrue();
        e.setStatut(StatutEnjeu.EN_EVALUATION);
        assertThat(acces.jugeEtPartie(e)).isFalse();
    }
}
