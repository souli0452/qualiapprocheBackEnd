package com.qualiapproche.common.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Le jeton {@code client_credentials} d'un service, pour ses appels faits sans utilisateur : une
 * tâche planifiée, un message reçu du courtier.
 *
 * <p>Sans secret ou sans adresse configurés, aucun jeton : le service démarre, et ces appels
 * échouent en le disant.</p>
 *
 * <p>Pas un composant : chaque service le déclare dans sa configuration, avec ses propres
 * réglages ({@code qualisira.jeton-de-service.*}). Voir {@link RelaisDeLUtilisateur}.</p>
 */
@Slf4j
public class JetonDuService {

    private final String clientId;
    private final String clientSecret;
    private final String tokenUri;

    public JetonDuService(String clientId, String clientSecret, String tokenUri) {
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
