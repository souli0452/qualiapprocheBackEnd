package com.qualiapproche.common.feign;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Le jeton {@code client_credentials} d'un service, pour ses appels faits sans utilisateur : une
 * tâche planifiée, un message reçu du courtier.
 *
 * <p>Sans secret ou sans adresse configurés, aucun jeton : le service démarre, et ces appels
 * échouent en le disant.</p>
 *
 * <p>Le jeton est gardé jusqu'à peu avant son expiration ({@code expires_in}) : il était redemandé
 * à Keycloak à chaque appel. Le client HTTP est borné ({@link #CONNEXION}, {@link #LECTURE}) : un
 * {@code new RestTemplate()} attendait sans limite, et un Keycloak lent bloquait les tâches
 * planifiées et les écouteurs du courtier, connexion à la base ouverte.</p>
 *
 * <p>Pas un composant : chaque service le déclare dans sa configuration, avec ses propres
 * réglages ({@code qualisira.jeton-de-service.*}). Voir {@link RelaisDeLUtilisateur}.</p>
 */
@Slf4j
public class JetonDuService {

    static final Duration CONNEXION = Duration.ofSeconds(3);
    static final Duration LECTURE = Duration.ofSeconds(5);
    /** Le jeton est renouvelé avant son expiration, pour qu'il ne périme pas en chemin. */
    static final Duration MARGE = Duration.ofSeconds(30);
    /** Durée retenue quand Keycloak ne dit pas {@code expires_in}. */
    static final Duration DUREE_PAR_DEFAUT = Duration.ofSeconds(60);

    private final String clientId;
    private final String clientSecret;
    private final String tokenUri;
    private final RestTemplate http;
    private final Clock horloge;

    private String jeton;
    private Instant renouvelerA = Instant.MIN;

    public JetonDuService(String clientId, String clientSecret, String tokenUri) {
        this(clientId, clientSecret, tokenUri, clientBorne(), Clock.systemUTC());
    }

    JetonDuService(String clientId, String clientSecret, String tokenUri, RestTemplate http, Clock horloge) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.tokenUri = tokenUri;
        this.http = http;
        this.horloge = horloge;
    }

    /** Un client HTTP aux délais bornés, pour l'appel du point de jeton. */
    public static RestTemplate clientBorne() {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout((int) CONNEXION.toMillis());
        fabrique.setReadTimeout((int) LECTURE.toMillis());
        return new RestTemplate(fabrique);
    }

    /** Le jeton, ou {@code null} s'il n'a pas pu être obtenu ; la raison est journalisée. */
    public synchronized String obtenir() {
        if (clientSecret == null || clientSecret.isBlank() || tokenUri == null || tokenUri.isBlank()) {
            log.warn("Jeton de service indisponible : KC_CLIENT_SECRET ou KC_TOKEN_URI n'est pas configuré.");
            return null;
        }
        Instant maintenant = horloge.instant();
        if (jeton != null && maintenant.isBefore(renouvelerA)) {
            return jeton;
        }
        try {
            HttpHeaders entetes = new HttpHeaders();
            entetes.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            MultiValueMap<String, String> corps = new LinkedMultiValueMap<>();
            corps.add("grant_type", "client_credentials");
            corps.add("client_id", clientId);
            corps.add("client_secret", clientSecret);
            ResponseEntity<Map> reponse = http.postForEntity(tokenUri, new HttpEntity<>(corps, entetes), Map.class);
            if (reponse.getStatusCode().is2xxSuccessful() && reponse.getBody() != null
                    && reponse.getBody().get("access_token") instanceof String nouveau) {
                jeton = nouveau;
                renouvelerA = maintenant.plus(dureeDeGarde(reponse.getBody().get("expires_in")));
                return jeton;
            }
            log.error("Keycloak a refusé le jeton de service : {}", reponse.getStatusCode());
        } catch (Exception e) {
            log.error("Jeton de service impossible à obtenir : {}", e.getMessage());
        }
        jeton = null;
        return null;
    }

    /** Oublie le jeton gardé : à appeler quand un service l'a refusé (401). */
    public synchronized void oublier() {
        jeton = null;
        renouvelerA = Instant.MIN;
    }

    /** Combien de temps garder le jeton : sa durée de vie moins la marge ; rien s'il vit moins que la marge. */
    private static Duration dureeDeGarde(Object expiresIn) {
        if (!(expiresIn instanceof Number secondes)) {
            return DUREE_PAR_DEFAUT;
        }
        Duration garde = Duration.ofSeconds(secondes.longValue()).minus(MARGE);
        return garde.isNegative() ? Duration.ZERO : garde;
    }
}
