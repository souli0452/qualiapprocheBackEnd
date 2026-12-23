package com.qualiapproche.contexte.client;

import com.qualiapproche.contexte.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/** Les personnes, telles que user-service les connaît depuis Keycloak. */
@FeignClient(name = "user-service", configuration = FeignConfig.class)
public interface AnnuaireClient {

    /** Une personne ; la réponse est lue en {@code Map}, user-service l'enveloppe à sa façon. */
    @GetMapping("/api/v1/user-by-id")
    Map<String, Object> utilisateur(@RequestParam("userId") String userId);
}
