package com.qualiapproche.planification.client;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;
import java.util.UUID;

/** Le moteur de circuit (workflow-service), pour la validation des résultats par le pilote. */
@FeignClient(name = "workflow-service", configuration = FeignConfig.class)
public interface CircuitClient {

    /** Le circuit à ouvrir pour une famille ; 404 s'il n'y en a aucun. */
    @GetMapping("/api/v1/workflows/actif")
    WorkflowSummaryDto circuitAOuvrir(@RequestParam("famille") String famille);

    /**
     * Le circuit réservé à une cible de la famille ; à défaut, le moteur rend le circuit par défaut
     * de la famille — à l'appelant de vérifier la cible rendue.
     */
    @GetMapping("/api/v1/workflows/actif")
    WorkflowSummaryDto circuitReserve(@RequestParam("famille") String famille, @RequestParam("cible") String cible);

    /**
     * Ouvre le circuit dans la structure du processus, avec pour titulaire le pilote nommé : une étape
     * réservée au titulaire ({@code @TITULAIRE}) n'admet que lui. Sans titulaire (transition), le
     * circuit s'en tient à l'habilitation par rôle de l'étape.
     */
    @PostMapping("/api/v1/workflows/initiate")
    Map<String, Object> ouvrir(@RequestParam("resourceId") UUID resourceId,
                               @RequestParam("resourceType") String resourceType,
                               @RequestParam("workflowId") UUID workflowId,
                               @RequestParam("reference") String reference,
                               @RequestParam("structureId") String structureId,
                               @RequestParam(value = "titulaireId", required = false) String titulaireId);

    /** Ouvre un circuit au nom d'une personne, qui en devient le créateur. Réservé aux services. */
    @PostMapping("/api/v1/workflows/initiate")
    Map<String, Object> ouvrirAuNomDe(@RequestParam("resourceId") UUID resourceId,
                                      @RequestParam("resourceType") String resourceType,
                                      @RequestParam("workflowId") UUID workflowId,
                                      @RequestParam("reference") String reference,
                                      @RequestParam("structureId") String structureId,
                                      @RequestParam("titulaireId") String titulaireId,
                                      @RequestParam(value = "auNomDe", required = false) String auNomDe);

    /** Change le titulaire d'un dossier ouvert. Réservé aux services : à appeler au nom du service. */
    @PutMapping("/api/v1/workflows/instances/{resourceId}/titulaire")
    void designerTitulaire(@PathVariable("resourceId") UUID resourceId,
                           @RequestParam(value = "titulaireId", required = false) String titulaireId);

    @PostMapping("/api/v1/workflows/validate/{resourceId}")
    void valider(@PathVariable("resourceId") UUID resourceId, @RequestBody WorkflowValidationRequestDto decision);

    @PostMapping("/api/v1/workflows/reject/{resourceId}")
    void rejeter(@PathVariable("resourceId") UUID resourceId, @RequestBody WorkflowValidationRequestDto decision);
}
