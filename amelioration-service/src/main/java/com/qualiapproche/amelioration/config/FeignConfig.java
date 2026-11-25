package com.qualiapproche.amelioration.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.RequestInterceptor;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import feign.codec.Decoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;


@Slf4j
@Configuration
public class FeignConfig {

    private final JetonDuService jetonDuService;

    public FeignConfig(JetonDuService jetonDuService) {
        this.jetonDuService = jetonDuService;
    }




    /**
     * En-tête des permissions applicatives, propagé aux appels entre services.
     *
     * <p>La gateway résout ces permissions une fois par requête entrante et les transmet dans
     * {@code X-User-Permissions} ; le jeton Keycloak, lui, ne porte que des rôles techniques. Un
     * appel de service à service ne passant pas par la gateway, l'en-tête se perdait en chemin :
     * le moteur ne voyait aucune permission applicative sur les appels venus d'ici.</p>
     *
     * <p>Ce que cela a coûté, et qui ne se voyait pas : depuis que l'habilitation d'étape lit
     * {@code portee-toutes-structures} et non plus le nom du rôle, le responsable qualité — dont
     * le rôle porte bien la permission — était rabattu sur sa seule structure pour les
     * non-conformités, alors que support-service, qui propage l'en-tête, la lui gardait pour les
     * documents. Sa liste « à traiter » se vidait de tout ce qui venait d'ailleurs, sans un mot.
     * Même sort pour {@code circuit-decider-partout}, dont dépend le déblocage d'un dossier
     * sans titulaire.</p>
     *
     * <p>Propager la valeur reçue ne l'expose pas : la gateway écrase systématiquement tout
     * {@code X-User-Permissions} venu du client. Ce qui circule ici est ce qu'elle a établi.</p>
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
     * Chemins du moteur de workflow réservés aux services : redésigner un titulaire. Ils sont
     * appelés depuis des requêtes utilisateur, mais l'acte est celui du <b>module</b>, pas de la
     * personne : le jeton du service part donc toujours, sans quoi le moteur refuserait l'appel.
     * (Les faits passent désormais par le courtier : voir {@code MessagesAuMoteur}.)
     *
     * <p>La lecture de l'historique en fait partie : le module la fait pour composer la fiche de
     * clôture, dont le droit d'accès est celui de la non-conformité elle-même. Propager le jeton
     * de l'utilisateur exigerait de lui, en plus, une habilitation de lecture du moteur — et la
     * fiche s'éditerait ou non selon qui la demande.</p>
     */
    private boolean estUnAppelTechnique(String url) {
        if (!url.contains("/instances/")) {
            return false;
        }
        return url.contains("/titulaire") || url.contains("/history");
    }

    @Bean
    public RequestInterceptor requestInterceptor() {
        return requestTemplate -> {
            if (requestTemplate.url().contains("/protocol/openid-connect/token")) {
                return;
            }
            propagerLesPermissions(requestTemplate);

            // Propager le token de l'utilisateur actuel s'il existe — sauf sur les chemins
            // techniques, où c'est l'identité du service qui est attendue.
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (!estUnAppelTechnique(requestTemplate.url())
                    && authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
                log.info("Interception Feign : Propagation du token utilisateur pour {}", requestTemplate.url());
                requestTemplate.header("Authorization", "Bearer " + jwtAuthenticationToken.getToken().getTokenValue());
                return;
            }

            log.info("Interception Feign : Tentative de récupération du token client_credentials pour {}", requestTemplate.url());
            String token = jetonDuService.obtenir();
            if (token != null) {
                requestTemplate.header("Authorization", "Bearer " + token);
            } else {
                log.error("Échec de la récupération du token pour l'appel Feign.");
            }
        };
    }

    @Bean
    public Decoder feignDecoder(@Autowired ObjectMapper objectMapper) {
        return new ApiResponseFeignDecoder(objectMapper);
    }

}
