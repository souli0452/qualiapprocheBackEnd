package com.qualiapproche.evaluation.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;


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

    private final com.qualiapproche.common.feign.JetonDuService commun;

    public JetonDuService(@Value("${qualisira.jeton-de-service.client-id:quali-sira}") String clientId,
                          @Value("${qualisira.jeton-de-service.client-secret:}") String clientSecret,
                          @Value("${qualisira.jeton-de-service.token-uri:}") String tokenUri) {
        this.commun = new com.qualiapproche.common.feign.JetonDuService(clientId, clientSecret, tokenUri);
    }

    /** Le jeton, ou {@code null} si Keycloak ne l'a pas délivré ; gardé jusqu'à son expiration, sous délais bornés (common). */
    public String obtenir() {
        return commun.obtenir();
    }
}
