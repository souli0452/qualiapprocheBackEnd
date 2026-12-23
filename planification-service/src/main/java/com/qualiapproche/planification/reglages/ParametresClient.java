package com.qualiapproche.planification.reglages;

import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Map;

import static com.qualiapproche.common.utils.ApiUrls.PARAMETRE_ROOT_URL;

/** Les réglages de l'organisation lisibles sans habilitation, tenus par referentiel-service. */
@FeignClient(name = "referentiel-service", contextId = "parametres", configuration = FeignConfig.class)
public interface ParametresClient {

    /** Les seuls réglages renseignés, indexés par clé. */
    @GetMapping(PARAMETRE_ROOT_URL + "/publics")
    Map<String, String> valeursPubliques();
}
