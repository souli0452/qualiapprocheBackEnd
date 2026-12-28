package com.qualiapproche.evaluation.client;

import com.qualiapproche.evaluation.config.FeignConfig;
import com.qualiapproche.evaluation.dto.CircuitDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;
import java.util.UUID;

/** Le moteur de circuit (workflow-service) : programmes d'audit, leurs modifications et rapports. */
@FeignClient(name = "workflow-service", configuration = FeignConfig.class)
public interface CircuitClient {

    /** Le circuit en vigueur d'une famille, étapes comprises ; 404 s'il n'y en a aucun. */
    @GetMapping("/api/v1/workflows/actif")
    CircuitDto circuitAOuvrir(@RequestParam("famille") String famille);

    /** Ouvre le circuit : l'appelant en devient le créateur, que le moteur préviendra des décisions. */
    @PostMapping("/api/v1/workflows/initiate")
    Map<String, Object> ouvrir(@RequestParam("resourceId") UUID resourceId,
                               @RequestParam("resourceType") String resourceType,
                               @RequestParam("workflowId") UUID workflowId,
                               @RequestParam("reference") String reference,
                               @RequestParam("structureId") String structureId);
}
