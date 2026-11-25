package com.qualiapproche.common.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentiteDelegueeTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static void connecter(String nom, String... roles) {
        Jwt jwt = Jwt.withTokenValue("jeton-du-service").header("alg", "none")
                .subject("sub-" + nom).claim("preferred_username", nom).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,
                java.util.Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()));
    }

    @Test
    @DisplayName("Un service agit au nom d'une personne : son identité, son nom, sa direction, aucun droit")
    void un_service_agit_au_nom_d_une_personne() {
        connecter("service-account-quali-sira", "SERVICE_TECHNIQUE");

        IdentiteDeleguee.pour("auditeur-1", "Awa Traoré", DIRECTION, () -> {
            assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("auditeur-1");
            assertThat(SecurityUtils.getAuteurId()).isEqualTo("auditeur-1");
            assertThat(SecurityUtils.getCurrentUserFullName()).isEqualTo("Awa Traoré");
            assertThat(SecurityUtils.getCurrentDirectionId()).isEqualTo(DIRECTION);
            assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities()).isEmpty();
            // Les appels sortants restent ceux du service : la valeur du jeton ne change pas.
            assertThat(SecurityUtils.getJwt().getTokenValue()).isEqualTo("jeton-du-service");
            assertThat(SecurityUtils.getJwt().getClaimAsString(IdentiteDeleguee.CLAIM_SERVICE))
                    .isEqualTo("service-account-quali-sira");
            assertThat(IdentiteDeleguee.auNomDe()).contains("auditeur-1");
            return null;
        });

        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("sub-service-account-quali-sira");
        assertThat(IdentiteDeleguee.auNomDe()).isEmpty();
    }

    @Test
    @DisplayName("Un utilisateur n'emprunte pas l'identité d'un autre")
    void un_utilisateur_ne_delegue_pas() {
        connecter("awa.traore", "AUDIT-CONDUCT");

        assertThatThrownBy(() -> IdentiteDeleguee.pour("auditeur-2", null, DIRECTION, () -> null))
                .isInstanceOf(IllegalStateException.class);
        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("sub-awa.traore");
    }

    @Test
    @DisplayName("Sans jeton, ou depuis un jeton déjà délégué, pas de délégation")
    void sans_jeton_ou_deja_delegue_pas_de_delegation() {
        assertThatThrownBy(() -> IdentiteDeleguee.pour("auditeur-1", null, null, () -> null))
                .isInstanceOf(IllegalStateException.class);

        connecter("service-account-quali-sira");
        IdentiteDeleguee.pour("auditeur-1", null, null, () -> {
            assertThatThrownBy(() -> IdentiteDeleguee.pour("auditeur-2", null, null, () -> null))
                    .isInstanceOf(IllegalStateException.class);
            return null;
        });
    }

    @Test
    @DisplayName("Le contexte est rendu même si le geste échoue")
    void le_contexte_est_rendu_apres_un_echec() {
        connecter("service-account-quali-sira");

        assertThatThrownBy(() -> IdentiteDeleguee.pour("auditeur-1", null, null, () -> {
            throw new IllegalArgumentException("échec");
        })).isInstanceOf(IllegalArgumentException.class);

        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("sub-service-account-quali-sira");
        assertThat(IdentiteDeleguee.auNomDe()).isEmpty();
    }

    @Test
    @DisplayName("À la réception d'un message, le service agit au nom de l'auteur sous son propre jeton")
    void un_message_se_traite_au_nom_de_son_auteur() {
        IdentiteDeleguee.pourUnMessage("jeton-client-credentials", "auditeur-1", "Awa Traoré", DIRECTION, () -> {
            assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("auditeur-1");
            assertThat(SecurityUtils.getCurrentDirectionId()).isEqualTo(DIRECTION);
            assertThat(SecurityUtils.getJwt().getTokenValue()).isEqualTo("jeton-client-credentials");
            assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities()).isEmpty();
            return null;
        });

        assertThat(SecurityUtils.getJwt()).isNull();
        assertThat(IdentiteDeleguee.auNomDe()).isEmpty();
    }

    @Test
    @DisplayName("Ni sans jeton de service, ni depuis une requête authentifiée")
    void un_message_exige_un_jeton_et_aucune_requete() {
        assertThatThrownBy(() -> IdentiteDeleguee.pourUnMessage(" ", "auditeur-1", null, DIRECTION, () -> null))
                .isInstanceOf(IllegalStateException.class);

        connecter("awa.traore");
        assertThatThrownBy(() -> IdentiteDeleguee.pourUnMessage("jeton", "auditeur-2", null, DIRECTION, () -> null))
                .isInstanceOf(IllegalStateException.class);
        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo("sub-awa.traore");
    }
}
