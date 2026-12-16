package com.qualiapproche.amelioration.client;

import com.qualiapproche.amelioration.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

/**
 * Le registre des risques, tenu par planification-service.
 *
 * <p>Lu au nom de l'appelant, dont le jeton est relayé : le registre applique sa propre borne
 * (permission de lecture, direction). Un risque que l'appelant ne peut pas lire n'existe pas pour
 * lui, et il ne peut pas davantage y rattacher une action.</p>
 */
@FeignClient(name = "planification-service", contextId = "risques", configuration = FeignConfig.class)
public interface RisquesClient {

    @GetMapping("/api/v1/risques/{id}")
    RisqueLu lire(@PathVariable("id") UUID id);

    /** Ce dont le module Plans d'action a besoin d'une fiche de risque ; le reste est ignoré. */
    record RisqueLu(UUID id, String reference, String intitule, String processusLibelle,
                    Valeur statut, Valeur optionTraitement) {

        public String codeDuStatut() {
            return statut == null ? null : statut.code();
        }

        public String codeDeLOption() {
            return optionTraitement == null ? null : optionTraitement.code();
        }
    }

    record Valeur(String code, String libelle) {
    }
}
