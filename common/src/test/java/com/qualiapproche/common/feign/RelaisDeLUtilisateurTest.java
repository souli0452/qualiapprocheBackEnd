package com.qualiapproche.common.feign;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** L'identité d'un appel Feign : celle de l'utilisateur, ou celle du service sur demande. */
class RelaisDeLUtilisateurTest {

    private final JetonDuService jetonDuService = mock(JetonDuService.class);
    private final RelaisDeLUtilisateur relais = new RelaisDeLUtilisateur(jetonDuService);

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static String autorisation(RequestTemplate gabarit) {
        return gabarit.headers().get("Authorization").iterator().next();
    }

    @Test
    @DisplayName("Dans une requête utilisateur, son jeton part ; au nom du service, celui du service")
    void utilisateur_puis_service() {
        Jwt jwt = Jwt.withTokenValue("jeton-utilisateur").header("alg", "none").subject("u").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        when(jetonDuService.obtenir()).thenReturn("jeton-service");

        RequestTemplate normal = new RequestTemplate();
        relais.apply(normal);
        assertThat(autorisation(normal)).isEqualTo("Bearer jeton-utilisateur");

        RequestTemplate auNomDuService = RelaisDeLUtilisateur.auNomDuService(() -> {
            RequestTemplate gabarit = new RequestTemplate();
            relais.apply(gabarit);
            return gabarit;
        });
        assertThat(autorisation(auNomDuService)).isEqualTo("Bearer jeton-service");

        RequestTemplate apres = new RequestTemplate();
        relais.apply(apres);
        assertThat(autorisation(apres)).isEqualTo("Bearer jeton-utilisateur");
    }
}
