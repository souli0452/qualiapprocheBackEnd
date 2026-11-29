package com.qualiapproche.common.utils;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Qui lit un processus depuis le pilotage : un service, la portée globale, ou un membre de sa structure. */
class AccesAuProcessusTest {

    private static final UUID PROCESSUS = UUID.randomUUID();
    private final PermissionChecker perm = mock(PermissionChecker.class);

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static void membreDe(UUID structure) {
        Jwt jwt = Jwt.withTokenValue("j").header("alg", "none").subject("u").claim("structure_id", structure.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    @DisplayName("Le service de pilotage et la portée « toutes structures » lisent tout processus")
    void service_et_portee_globale() {
        when(perm.appelDeService()).thenReturn(true);
        assertThatCode(() -> AccesAuProcessus.exiger(PROCESSUS, perm)).doesNotThrowAnyException();

        when(perm.appelDeService()).thenReturn(false);
        when(perm.detient(PermissionsPortee.TOUTES_STRUCTURES)).thenReturn(true);
        assertThatCode(() -> AccesAuProcessus.exiger(PROCESSUS, perm)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Un membre lit le processus de sa structure, et nul autre")
    void membre_de_la_structure() {
        membreDe(PROCESSUS);
        assertThatCode(() -> AccesAuProcessus.exiger(PROCESSUS, perm)).doesNotThrowAnyException();

        membreDe(UUID.randomUUID());
        assertThatThrownBy(() -> AccesAuProcessus.exiger(PROCESSUS, perm)).isInstanceOf(BusinessException.class);
    }
}
