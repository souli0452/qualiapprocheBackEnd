package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.repository.PartieInteresseeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Les mêmes règles que pour les enjeux ({@link AccesAuxEnjeuxTest}), aux statuts des parties intéressées près. */
class AccesAuxPartiesInteresseesTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID CREATEUR = UUID.randomUUID();
    private static final UUID RESPONSABLE = UUID.randomUUID();
    private static final UUID AUTRE = UUID.randomUUID();

    private final PartieInteresseeRepository depot = mock(PartieInteresseeRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final AccesAuxPartiesInteressees acces = new AccesAuxPartiesInteressees(depot, perm);

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Une fiche confidentielle est introuvable, sauf pour son créateur, son responsable et les habilités")
    void confidentielle() {
        PartieInteressee pi = fiche(StatutPI.PERTINENTE);
        pi.setConfidentiel(true);

        connecter(CREATEUR);
        assertThat(acces.exiger(pi.getId())).isSameAs(pi);
        connecter(RESPONSABLE);
        assertThat(acces.exiger(pi.getId())).isSameAs(pi);
        connecter(AUTRE);
        assertThatThrownBy(() -> acces.exiger(pi.getId())).satisfies(AccesAuxPartiesInteresseesTest::introuvable);
        assertThat(acces.voit(pi.getId())).isFalse();
        when(perm.detient("PI_CONFIDENTIAL")).thenReturn(true);
        assertThat(acces.exiger(pi.getId())).isSameAs(pi);
    }

    @Test
    @DisplayName("La fiche d'une autre direction est introuvable")
    void autreDirection() {
        PartieInteressee pi = fiche(StatutPI.PERTINENTE);
        pi.setDirectionId(UUID.randomUUID());
        connecter(RESPONSABLE);

        assertThatThrownBy(() -> acces.exiger(pi.getId())).satisfies(AccesAuxPartiesInteresseesTest::introuvable);
    }

    @Test
    @DisplayName("Le brouillon est à son créateur, l'analyse au responsable, la suite à la gestion")
    void modification() {
        connecter(CREATEUR);
        assertThat(acces.modifiable(fiche(StatutPI.BROUILLON))).isTrue();
        assertThat(acces.modifiable(fiche(StatutPI.EN_ANALYSE))).isFalse();
        connecter(RESPONSABLE);
        assertThat(acces.modifiable(fiche(StatutPI.BROUILLON))).isFalse();
        assertThat(acces.modifiable(fiche(StatutPI.EN_ANALYSE))).isTrue();
        assertThat(acces.modifiable(fiche(StatutPI.A_REEXAMINER))).isTrue();
        assertThat(acces.modifiable(fiche(StatutPI.PERTINENTE))).isFalse();
        connecter(AUTRE);
        when(perm.detient("PI_MANAGE")).thenReturn(true);
        assertThat(acces.modifiable(fiche(StatutPI.BROUILLON))).isTrue();
        assertThat(acces.modifiable(fiche(StatutPI.PERTINENTE))).isTrue();
        assertThat(acces.modifiable(fiche(StatutPI.REJETEE))).isFalse();
    }

    @Test
    @DisplayName("Seul le responsable évalue, ou la gestion à sa place, et seulement pendant l'analyse")
    void evaluation() {
        connecter(AUTRE);
        assertThatThrownBy(() -> acces.exigerEvaluable(fiche(StatutPI.EN_ANALYSE))).hasMessageContaining("responsable");
        connecter(RESPONSABLE);
        acces.exigerEvaluable(fiche(StatutPI.EN_ANALYSE));
        assertThatThrownBy(() -> acces.exigerEvaluable(fiche(StatutPI.PERTINENTE))).hasMessageContaining("en cours d'analyse");
    }

    private static void introuvable(Throwable e) {
        assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static void connecter(UUID utilisateur) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(Jwt.withTokenValue("jeton")
                .header("alg", "none").subject(utilisateur.toString()).claim("direction_id", DIRECTION.toString()).build()));
    }

    private PartieInteressee fiche(StatutPI statut) {
        PartieInteressee pi = new PartieInteressee();
        pi.setId(UUID.randomUUID());
        pi.setDirectionId(DIRECTION);
        pi.setCreatedById(CREATEUR.toString());
        pi.setResponsableId(RESPONSABLE);
        pi.setStatut(statut);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));
        return pi;
    }
}
