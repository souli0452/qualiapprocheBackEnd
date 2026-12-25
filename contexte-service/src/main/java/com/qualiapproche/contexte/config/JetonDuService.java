package com.qualiapproche.contexte.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class JetonDuService {

    private final com.qualiapproche.common.feign.JetonDuService commun;

    public JetonDuService(
            @Value("${spring.security.oauth2.client.registration.keycloak.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.keycloak.client-secret}") String clientSecret,
            @Value("${spring.security.oauth2.client.provider.keycloak.token-uri}") String tokenUri) {
        this.commun = new com.qualiapproche.common.feign.JetonDuService(clientId, clientSecret, tokenUri);
    }

    public String obtenir() {
        return commun.obtenir();
    }
}
