package com.qualiapproche.planification.surveillance;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.UUID;

public final class ConnexionTest {

    private ConnexionTest() {
    }

    public static void en(UUID directionId) {
        Jwt jeton = Jwt.withTokenValue("jeton").header("alg", "none").subject("utilisateur")
                .claim("direction_id", directionId.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton,
                List.of(new SimpleGrantedAuthority("RSK_MANAGE"))));
    }

    public static void fermer() {
        SecurityContextHolder.clearContext();
    }
}
