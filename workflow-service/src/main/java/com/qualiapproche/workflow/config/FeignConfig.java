package com.qualiapproche.workflow.config;

import feign.RequestInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Propagation de l'identité sur les appels sortants du service de workflow.
 *
 * <p>Les webhooks émis vers {@code support-service} et {@code amelioration-service} partaient
 * jusqu'ici sans en-tête {@code Authorization}, alors que leurs points de rappel
 * ({@code /api/v1/internal/callbacks/**}) sont protégés par {@code anyRequest().authenticated()} :
 * chaque notification se terminait par un 401 avalé par le {@code catch} appelant, et le statut
 * du document ou de la non-conformité n'était jamais mis à jour.</p>
 *
 * <p>Le jeton de l'utilisateur courant est propagé quand il existe ; les notifications émises
 * hors requête HTTP entrante retombent sur un jeton {@code client_credentials}, comme le font
 * déjà support-service, amelioration-service et referentiel-service.</p>
 */
@Slf4j
@Configuration
public class FeignConfig {

    @Value("${spring.security.oauth2.client.registration.keycloak.client-id}")
    private String clientId;

    @Value("${spring.security.oauth2.client.registration.keycloak.client-secret}")
    private String clientSecret;

    @Value("${spring.security.oauth2.client.provider.keycloak.token-uri}")
    private String tokenUri;

    /**
     * En-tête des permissions applicatives, propagé aux appels entre services.
     *
     * <p>La gateway résout ces permissions une fois par requête entrante et les transmet dans
     * {@code X-User-Permissions} ; le jeton Keycloak, lui, ne porte que des rôles techniques.
     * Un appel de service à service ne passant pas par la gateway, l'en-tête se perdait en
     * chemin : le service appelé ne voyait plus aucune permission applicative et refusait tout
     * point d'entrée protégé par {@code @perm}.</p>
     *
     * <p>Propager la valeur reçue ne l'expose pas : la gateway écrase systématiquement tout
     * {@code X-User-Permissions} venu du client. Ce qui circule ici est donc ce qu'elle a
     * elle-même établi.</p>
     */
    private static final String PERMISSIONS_HEADER = "X-User-Permissions";

    private void propagerLesPermissions(feign.RequestTemplate requestTemplate) {
        var attributs = RequestContextHolder.getRequestAttributes();
        if (!(attributs instanceof ServletRequestAttributes servlet)) {
            return;
        }
        String permissions = servlet.getRequest().getHeader(PERMISSIONS_HEADER);
        if (permissions != null && !permissions.isBlank()) {
            requestTemplate.header(PERMISSIONS_HEADER, permissions);
            // La signature de la passerelle voyage avec : sans elle, le service appelé ignore l'en-tête.
            String signature = servlet.getRequest().getHeader("X-User-Permissions-Signature");
            if (signature != null) {
                requestTemplate.header("X-User-Permissions-Signature", signature);
            }
        }
    }

    /**
     * Chemins qui ne se franchissent qu'avec le jeton du <b>service</b>, jamais celui de
     * l'utilisateur.
     *
     * <p>Les points de rappel {@code /internal/callbacks/**} sont désormais réservés aux comptes de
     * service. Or la première remise d'une notification part parfois sur le fil de la requête,
     * où le jeton de l'utilisateur est présent : le propager ferait refuser la remise, qui ne
     * réussirait qu'à la reprise de l'ordonnanceur — chaque avancement de dossier prendrait une
     * minute de retard. Une remise d'outbox est un acte du système, elle en porte l'identité.</p>
     *
     * <p>Même chose pour les porteurs d'un rôle ({@code /api/v1/roles/{role}/users}) : user-service
     * ne les livre plus qu'aux gestionnaires et aux services quand le rôle est d'administration.
     * Trouver le responsable d'une étape est un acte du circuit, non de l'utilisateur qui la fait
     * avancer : sous son jeton, la notification d'une étape confiée à un tel rôle serait refusée.</p>
     */
    private static final String[] CHEMINS_TECHNIQUES = {"/internal/callbacks/", "/api/v1/roles/"};

    private boolean estUnAppelTechnique(String url) {
        for (String chemin : CHEMINS_TECHNIQUES) {
            if (url.contains(chemin)) {
                return true;
            }
        }
        return false;
    }

    @Bean
    public RequestInterceptor requestInterceptor() {
        return requestTemplate -> {
            propagerLesPermissions(requestTemplate);

            if (requestTemplate.url().contains("/protocol/openid-connect/token")) {
                return;
            }

            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (!estUnAppelTechnique(requestTemplate.url())
                    && authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
                requestTemplate.header("Authorization", "Bearer " + jwtAuthenticationToken.getToken().getTokenValue());
                return;
            }

            String token = getAccessToken();
            if (token != null) {
                requestTemplate.header("Authorization", "Bearer " + token);
            } else {
                log.error("Échec de la récupération du jeton de service pour l'appel Feign {}", requestTemplate.url());
            }
        };
    }

    /** Le jeton du service, gardé jusqu'à son expiration et obtenu sous délais bornés : voir le JetonDuService de common. */
    private volatile com.qualiapproche.common.feign.JetonDuService jetonDuService;

    private String getAccessToken() {
        if (jetonDuService == null) {
            jetonDuService = new com.qualiapproche.common.feign.JetonDuService(clientId, clientSecret, tokenUri);
        }
        return jetonDuService.obtenir();
    }
}
