package com.qualiapproche.common.base;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La direction d'une entité créée : celle du jeton, jamais la saisie ; sans jeton, celle que le service a posée. */
class AuditEntityTest {

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static void connecter(UUID direction) {
        Jwt.Builder jeton = Jwt.withTokenValue("jeton").header("alg", "none").subject("u");
        if (direction != null) {
            jeton.claim("direction_id", direction.toString());
        }
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton.build()));
    }

    @Test
    @DisplayName("Avec un jeton, sa direction l'emporte sur celle posée sur l'entité")
    void le_jeton_l_emporte() {
        UUID duJeton = UUID.randomUUID();
        connecter(duJeton);
        AuditEntity entite = new AuditEntity();
        entite.setDirectionId(UUID.randomUUID());

        entite.onCreate();

        assertThat(entite.getDirectionId()).isEqualTo(duJeton);
    }

    @Test
    @DisplayName("Un jeton sans direction n'en laisse aucune : la saisie ne la fournit pas")
    void jeton_sans_direction() {
        connecter(null);
        AuditEntity entite = new AuditEntity();
        entite.setDirectionId(UUID.randomUUID());

        entite.onCreate();

        assertThat(entite.getDirectionId()).isNull();
    }

    @Test
    @DisplayName("Sans jeton — message du courtier, tâche planifiée —, la direction posée par le service reste")
    void sans_jeton_la_direction_posee_reste() {
        UUID posee = UUID.randomUUID();
        AuditEntity entite = new AuditEntity();
        entite.setDirectionId(posee);

        entite.onCreate();

        assertThat(entite.getDirectionId()).isEqualTo(posee);
    }
}
