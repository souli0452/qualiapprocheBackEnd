package com.qualiapproche.contexte.pip.client;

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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@FeignClient(name = "workflow-service", contextId = "workflowPIPClient", configuration = FeignConfig.class)
public interface WorkflowPIPClient {

    @GetMapping("/api/v1/workflows/type/{resourceType}/active")
    WorkflowSummaryDto getActiveWorkflowByType(@PathVariable("resourceType") String resourceType);

    @PostMapping("/api/v1/workflows/initiate")
    WorkflowInstanceDto initiateWorkflow(
            @RequestParam("resourceId") UUID resourceId,
            @RequestParam("resourceType") String resourceType,
            @RequestParam("workflowId") UUID workflowId,
            @RequestParam(value = "reference", required = false) String reference);

    @GetMapping("/api/v1/workflows/instances/{resourceId}")
    WorkflowInstanceDto getLastValidationInstance(@PathVariable("resourceId") UUID resourceId);

    @GetMapping("/api/v1/workflows/instances/{resourceId}/state")
    WorkflowStateDto getWorkflowState(@PathVariable("resourceId") UUID resourceId);

    @GetMapping("/api/v1/workflows/instances/{resourceId}/history")
    List<ValidationHistoryDto> historiqueDesDecisions(@PathVariable("resourceId") UUID resourceId);

    @GetMapping("/api/v1/workflows/instances/mine")
    List<UUID> ressourcesADecider(@RequestParam("resourceType") String resourceType);

    @PostMapping("/api/v1/workflows/instances/states")
    Map<UUID, WorkflowStateDto> getWorkflowStates(@RequestBody List<UUID> resourceIds);

    @PostMapping("/api/v1/workflows/validate/{resourceId}")
    void validateStep(@PathVariable("resourceId") UUID resourceId,
                      @RequestHeader(value = "X-User-Id", required = false) String userId,
                      @RequestBody(required = false) WorkflowValidationRequestDto request);

    @PostMapping("/api/v1/workflows/reject/{resourceId}")
    void rejectStep(@PathVariable("resourceId") UUID resourceId,
                    @RequestHeader(value = "X-User-Id", required = false) String userId,
                    @RequestBody(required = false) WorkflowValidationRequestDto request);
}
