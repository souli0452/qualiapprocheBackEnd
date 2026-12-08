package com.qualiapproche.amelioration.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;


/**
 * Le jeton {@code client_credentials} de ce service, auprès de Keycloak.
 *
 * <p>Sorti de {@link FeignConfig}, qui s'en sert pour les appels hors requête ou techniques, pour
 * que la réception des écarts d'audit puisse aussi agir sous l'identité du service.</p>
 */
@Slf4j
@Component
public class JetonDuService {

    private final com.qualiapproche.common.feign.JetonDuService commun;

    public JetonDuService(@Value("${spring.security.oauth2.client.registration.keycloak.client-id}") String clientId,
                          @Value("${spring.security.oauth2.client.registration.keycloak.client-secret}") String clientSecret,
                          @Value("${spring.security.oauth2.client.provider.keycloak.token-uri}") String tokenUri) {
        this.commun = new com.qualiapproche.common.feign.JetonDuService(clientId, clientSecret, tokenUri);
    }

    /** Le jeton, ou {@code null} si Keycloak ne l'a pas délivré ; gardé jusqu'à son expiration, sous délais bornés (common). */
    public String obtenir() {
        return commun.obtenir();
    }
}
