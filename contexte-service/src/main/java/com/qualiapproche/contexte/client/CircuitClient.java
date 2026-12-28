package com.qualiapproche.contexte.client;

import com.qualiapproche.common.dto.ValidationHistoryDto;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.dto.WorkflowStateDto;
import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.contexte.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Le moteur de circuits (workflow-service). */
@FeignClient(name = "workflow-service", configuration = FeignConfig.class)
public interface CircuitClient {

    /** Le circuit à ouvrir pour une famille ; 404 s'il n'y en a aucun. */
    @GetMapping("/api/v1/workflows/actif")
    WorkflowSummaryDto circuitAOuvrir(@RequestParam("famille") String famille);

    /**
     * Le circuit réservé à une cible de la famille ; à défaut, le moteur rend celui par défaut : à
     * l'appelant de vérifier la cible rendue.
     */
    @GetMapping("/api/v1/workflows/actif")
    WorkflowSummaryDto circuitReserve(@RequestParam("famille") String famille, @RequestParam("cible") String cible);

    @PostMapping("/api/v1/workflows/initiate")
    WorkflowInstanceDto ouvrir(@RequestParam("resourceId") UUID resourceId,
                               @RequestParam("resourceType") String resourceType,
                               @RequestParam("workflowId") UUID workflowId,
                               @RequestParam("reference") String reference,
                               @RequestParam(value = "structureId", required = false) String structureId,
                               @RequestParam(value = "titulaireId", required = false) String titulaireId);

    /** Ouvre un circuit au nom d'une personne, qui en devient le créateur. Réservé aux services. */
    @PostMapping("/api/v1/workflows/initiate")
    Map<String, Object> ouvrirAuNomDe(@RequestParam("resourceId") UUID resourceId,
                                      @RequestParam("resourceType") String resourceType,
                                      @RequestParam("workflowId") UUID workflowId,
                                      @RequestParam("reference") String reference,
                                      @RequestParam("structureId") String structureId,
                                      @RequestParam("titulaireId") String titulaireId,
                                      @RequestParam("auNomDe") String auNomDe);

    /** Change le titulaire d'un dossier ouvert. Réservé aux services : à appeler au nom du service. */
    @PutMapping("/api/v1/workflows/instances/{resourceId}/titulaire")
    void designerTitulaire(@PathVariable("resourceId") UUID resourceId,
                           @RequestParam(value = "titulaireId", required = false) String titulaireId);

    @GetMapping("/api/v1/workflows/instances/{resourceId}/state")
    WorkflowStateDto etat(@PathVariable("resourceId") UUID resourceId);

    @PostMapping("/api/v1/workflows/instances/states")
    Map<UUID, WorkflowStateDto> etats(@RequestBody List<UUID> resourceIds);

    @GetMapping("/api/v1/workflows/instances/{resourceId}/history")
    List<ValidationHistoryDto> historique(@PathVariable("resourceId") UUID resourceId);

    /** Les dossiers de la famille que l'appelant peut décider. */
    @GetMapping("/api/v1/workflows/instances/mine")
    List<UUID> aDecider(@RequestParam("resourceType") String resourceType);

    @PostMapping("/api/v1/workflows/validate/{resourceId}")
    void valider(@PathVariable("resourceId") UUID resourceId, @RequestBody(required = false) WorkflowValidationRequestDto demande);

    @PostMapping("/api/v1/workflows/reject/{resourceId}")
    void rejeter(@PathVariable("resourceId") UUID resourceId, @RequestBody(required = false) WorkflowValidationRequestDto demande);
}
