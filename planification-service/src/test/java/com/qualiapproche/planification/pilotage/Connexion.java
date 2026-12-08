package com.qualiapproche.planification.pilotage;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Arrays;
import java.util.UUID;

/** Un utilisateur connecté, pour les tests : sa direction, sa structure, ses rôles et permissions. */
public final class Connexion {

    private Connexion() {
    }

    public static void en(UUID direction, UUID structure, String... autorites) {
        Jwt.Builder jeton = Jwt.withTokenValue("jeton").header("alg", "none").subject("utilisateur")
                .claim("direction_id", direction.toString());
        if (structure != null) {
            jeton.claim("structure_id", structure.toString());
        }
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton.build(),
                Arrays.stream(autorites).map(SimpleGrantedAuthority::new).toList()));
    }

    /** Un jeton sans {@code direction_id} : la direction courante retombe alors sur la structure. */
    public static void sansDirection(UUID structure, String... autorites) {
        Jwt jeton = Jwt.withTokenValue("jeton").header("alg", "none").subject("utilisateur")
                .claim("structure_id", structure.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton,
                Arrays.stream(autorites).map(SimpleGrantedAuthority::new).toList()));
    }

    /** Un jeton sans {@code direction_id} ni {@code structure_id} : un compte rattaché à rien, le super admin par exemple. */
    public static void sansRattachement(String... autorites) {
        Jwt jeton = Jwt.withTokenValue("jeton").header("alg", "none").subject("utilisateur")
                .claim("preferred_username", "superadmin").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jeton,
                Arrays.stream(autorites).map(SimpleGrantedAuthority::new).toList()));
    }

    public static void fermer() {
        SecurityContextHolder.clearContext();
    }
}
