package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    /** Ouvre le circuit dans la structure du processus : c'est elle qui désigne le pilote qui décide. */
    @PostMapping("/api/v1/workflows/initiate")
    Map<String, Object> ouvrir(@RequestParam("resourceId") UUID resourceId,
                               @RequestParam("resourceType") String resourceType,
                               @RequestParam("workflowId") UUID workflowId,
                               @RequestParam("reference") String reference,
                               @RequestParam("structureId") String structureId);

    @PostMapping("/api/v1/workflows/validate/{resourceId}")
    void valider(@PathVariable("resourceId") UUID resourceId, @RequestBody WorkflowValidationRequestDto decision);

    @PostMapping("/api/v1/workflows/reject/{resourceId}")
    void rejeter(@PathVariable("resourceId") UUID resourceId, @RequestBody WorkflowValidationRequestDto decision);
}
