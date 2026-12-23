package com.qualiapproche.planification.client;

import com.qualiapproche.planification.config.FeignConfig;
import com.qualiapproche.planification.enumeration.TypeEnjeu;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

/** Le module Enjeux (contexte-service), lu au nom du service. */
@FeignClient(name = "contexte-service", configuration = FeignConfig.class)
public interface ContexteClient {

    @GetMapping("/api/v1/enjeux-publies")
    EnjeuxPublies publies(@RequestParam("directionId") UUID directionId);

    record EnjeuxPublies(List<EnjeuPublie> enjeux) {
    }

    /**
     * Un enjeu validé.
     *
     * @param sens     FAVORABLE, DEFAVORABLE ou MIXTE
     * @param priorite HAUTE, MOYENNE ou BASSE ; absente d'un enjeu non pertinent
     */
    record EnjeuPublie(UUID id, String libelle, TypeEnjeu type, String sens, String priorite, boolean pertinent,
                       boolean archive) {
    }
}
