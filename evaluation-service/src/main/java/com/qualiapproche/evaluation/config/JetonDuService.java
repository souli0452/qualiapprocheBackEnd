package com.qualiapproche.evaluation.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Le jeton {@code client_credentials} d'evaluation-service, pour les appels faits sans utilisateur
 * — la ronde de nuit, qui doit trouver dans l'annuaire l'adresse des destinataires d'un rappel.
 *
 * <p>Sans secret configuré ({@code KC_CLIENT_SECRET}), aucun jeton : le service démarre, et ces
 * appels échouent en le disant, comme pour le serveur de fichiers.</p>
 */
@Slf4j
@Component
public class JetonDuService {

    private final String clientId;
    private final String clientSecret;
    private final String tokenUri;

    public JetonDuService(@Value("${qualisira.jeton-de-service.client-id:quali-sira}") String clientId,
                          @Value("${qualisira.jeton-de-service.client-secret:}") String clientSecret,
                          @Value("${qualisira.jeton-de-service.token-uri:}") String tokenUri) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.tokenUri = tokenUri;
    }

    /** Le jeton, ou {@code null} s'il n'a pas pu être obtenu ; la raison est journalisée. */
    public String obtenir() {
        if (clientSecret == null || clientSecret.isBlank() || tokenUri == null || tokenUri.isBlank()) {
            log.warn("Jeton de service indisponible : KC_CLIENT_SECRET ou KC_TOKEN_URI n'est pas configuré.");
            return null;
        }
        try {
            HttpHeaders entetes = new HttpHeaders();
            entetes.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            MultiValueMap<String, String> corps = new LinkedMultiValueMap<>();
            corps.add("grant_type", "client_credentials");
            corps.add("client_id", clientId);
            corps.add("client_secret", clientSecret);
            ResponseEntity<Map> reponse = new RestTemplate().postForEntity(tokenUri, new HttpEntity<>(corps, entetes), Map.class);
            if (reponse.getStatusCode().is2xxSuccessful() && reponse.getBody() != null) {
                return (String) reponse.getBody().get("access_token");
            }
            log.error("Keycloak a refusé le jeton de service : {}", reponse.getStatusCode());
        } catch (Exception e) {
            log.error("Jeton de service impossible à obtenir : {}", e.getMessage());
        }
        return null;
    }
}
