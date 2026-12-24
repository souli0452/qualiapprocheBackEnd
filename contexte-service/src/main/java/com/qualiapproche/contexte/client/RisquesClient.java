package com.qualiapproche.contexte.client;

import com.qualiapproche.contexte.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

/** Le registre des risques et opportunités (planification-service). */
@FeignClient(name = "planification-service", configuration = FeignConfig.class)
public interface RisquesClient {

    /** Les risques et opportunités liés aux enjeux d'une direction. Réservé aux services. */
    @GetMapping("/api/v1/enjeux-lies")
    LiensPublies liens(@RequestParam("directionId") UUID directionId);

    /** Un risque ou une opportunité ; 404 s'il n'est pas de cette direction. Réservé aux services. */
    @GetMapping("/api/v1/enjeux-lies/elements/{type}/{id}")
    LienPublie element(@PathVariable("type") String type, @PathVariable("id") UUID id,
                       @RequestParam("directionId") UUID directionId);

    /** Lie un élément existant, au nom de l'utilisateur : il lui faut lire les risques. */
    @PostMapping("/api/v1/enjeux-lies")
    void lier(@RequestBody LienDemande demande);

    /** Reporte sur un enjeu les liens d'un autre, qu'il absorbe. Réservé aux services. */
    @PostMapping("/api/v1/enjeux-lies/transfert")
    void transferer(@RequestParam("directionId") UUID directionId, @RequestParam("de") UUID de, @RequestParam("vers") UUID vers);

    record LiensPublies(List<LienPublie> liens) {
    }

    /** @param enjeuId et nature sont absents d'un élément lu seul */
    record LienPublie(UUID enjeuId, String type, UUID elementId, String reference, String intitule, String statut,
                      String niveau, boolean critique, boolean termine, String processus, String nature) {
    }

    record LienDemande(UUID enjeuId, String type, UUID elementId, String nature, String justification) {
    }
}
