package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.dto.ValidationHistoryDto;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.dto.WorkflowStateDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.contexte.pip.client.WorkflowPIPClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class WorkflowPIFacade {

    static final String TYPE_PI = "PARTIE_INTERESSEE";
    static final String TYPE_PI_REVUE = "PARTIE_INTERESSEE_REVUE";
    static final String TYPE_PI_CONFLIT = "PARTIE_INTERESSEE_CONFLIT";

    private final WorkflowPIPClient workflowClient;

    public WorkflowPIFacade(WorkflowPIPClient workflowClient) {
        this.workflowClient = workflowClient;
    }

    @Transactional
    public WorkflowInstanceDto demarrerCircuitQualification(UUID piId, String reference) {
        var workflow = workflowClient.getActiveWorkflowByType(TYPE_PI);
        return workflowClient.initiateWorkflow(piId, TYPE_PI, workflow.getId(), reference);
    }

    @Transactional
    public WorkflowInstanceDto demarrerCircuitRevue(UUID piId, String reference) {
        var workflow = workflowClient.getActiveWorkflowByType(TYPE_PI_REVUE);
        return workflowClient.initiateWorkflow(piId, TYPE_PI_REVUE, workflow.getId(), reference);
    }

    @Transactional
    public WorkflowInstanceDto demarrerCircuitConflit(UUID piId, String reference) {
        var workflow = workflowClient.getActiveWorkflowByType(TYPE_PI_CONFLIT);
        return workflowClient.initiateWorkflow(piId, TYPE_PI_CONFLIT, workflow.getId(), reference);
    }

    public void validerEtape(UUID piId, String commentaire) {
        WorkflowValidationRequestDto req = commentaire != null
                ? WorkflowValidationRequestDto.builder().comments(commentaire).build()
                : null;
        workflowClient.validateStep(piId, null, req);
    }

    public void rejeterEtape(UUID piId, String motif) {
        WorkflowValidationRequestDto req = WorkflowValidationRequestDto.builder()
                .comments(motif).build();
        workflowClient.rejectStep(piId, null, req);
    }

    public WorkflowStateDto obtenirEtatCircuit(UUID piId) {
        return workflowClient.getWorkflowState(piId);
    }

    public List<ValidationHistoryDto> obtenirHistorique(UUID piId) {
        return workflowClient.historiqueDesDecisions(piId);
    }

    public List<UUID> piADecider() {
        return workflowClient.ressourcesADecider(TYPE_PI);
    }

    public Map<UUID, WorkflowStateDto> obtenirEtatsCircuits(List<UUID> piIds) {
        return workflowClient.getWorkflowStates(piIds);
    }
}
