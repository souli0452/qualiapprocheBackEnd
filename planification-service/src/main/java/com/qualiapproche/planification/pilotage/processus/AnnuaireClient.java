package com.qualiapproche.planification.pilotage.processus;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/** Les personnes, telles que user-service les connaît depuis Keycloak. */
@FeignClient(name = "user-service", configuration = FeignConfig.class)
public interface AnnuaireClient {

    /** Les porteurs d'un rôle parmi les membres d'une structure : les pilotes, les copilotes d'un processus. */
    @GetMapping("/api/v1/roles/{role}/users")
    List<DestinataireDto> porteursDuRole(@PathVariable("role") String role,
                                         @RequestParam("structureId") String structureId);

    /**
     * Une personne : son identité, ses rôles et sa structure. La réponse est lue en {@code Map},
     * comme dans les autres modules : user-service l'enveloppe à sa façon.
     */
    @GetMapping("/api/v1/user-by-id")
    Map<String, Object> utilisateur(@RequestParam("userId") String userId);
}
