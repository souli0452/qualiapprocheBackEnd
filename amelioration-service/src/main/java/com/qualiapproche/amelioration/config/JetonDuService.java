package com.qualiapproche.amelioration.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Le jeton {@code client_credentials} de ce service, auprès de Keycloak.
 *
 * <p>Sorti de {@link FeignConfig}, qui s'en sert pour les appels hors requête ou techniques, pour
 * que la réception des écarts d'audit puisse aussi agir sous l'identité du service.</p>
 */
@Slf4j
@Component
public class JetonDuService {

    private final String clientId;
    private final String clientSecret;
    private final String tokenUri;

    public JetonDuService(@Value("${spring.security.oauth2.client.registration.keycloak.client-id}") String clientId,
                          @Value("${spring.security.oauth2.client.registration.keycloak.client-secret}") String clientSecret,
                          @Value("${spring.security.oauth2.client.provider.keycloak.token-uri}") String tokenUri) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.tokenUri = tokenUri;
    }

    /** Le jeton, ou {@code null} si Keycloak ne l'a pas délivré ; la raison est journalisée. */
    public String obtenir() {
        try {
            RestTemplate restTemplate = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
            map.add("grant_type", "client_credentials");
            map.add("client_id", clientId);
            map.add("client_secret", clientSecret);

            HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(map, headers);
            ResponseEntity<Map> response = restTemplate.postForEntity(tokenUri, request, Map.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                return (String) response.getBody().get("access_token");
            } else {
                log.error("Erreur Keycloak lors de la récupération du token : Status {}", response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("Exception lors de la récupération du token : {}", e.getMessage());
        }
        return null;
    }
}
