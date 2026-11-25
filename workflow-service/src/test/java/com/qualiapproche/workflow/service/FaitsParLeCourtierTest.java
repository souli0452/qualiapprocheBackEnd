package com.qualiapproche.workflow.service;

import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/** Des faits livrés dans le désordre par le courtier : la dernière déclaration l'emporte, pas la dernière arrivée. */
class FaitsParLeCourtierTest {

    private final WorkflowValidationInstanceRepository instances = Mockito.mock(WorkflowValidationInstanceRepository.class);
    private WorkflowService service;
    private final UUID ressource = UUID.randomUUID();
    private WorkflowValidationInstance instance;
    private final Instant t1 = Instant.parse("2026-11-25T10:00:00Z");
    private final Instant t2 = t1.plusSeconds(5);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparer() {
        service = new WorkflowService(Mockito.mock(com.qualiapproche.workflow.core.port.input.IWorkflowEnginePort.class),
                Mockito.mock(com.qualiapproche.workflow.repository.ValidationHistoryRepository.class),
                Mockito.mock(org.springframework.context.ApplicationEventPublisher.class),
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowRepository.class), instances,
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowStepFieldRepository.class),
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowFieldValueRepository.class),
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowTransitionRepository.class),
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowStepRepository.class),
                Mockito.mock(StructureUtilisateurService.class), null);
        instance = WorkflowValidationInstance.builder().resourceId(ressource.toString()).etatCode("12").build();
        when(instances.findTopByResourceIdAndStatusOrderByStartedAtDesc(eq(ressource.toString()), any()))
                .thenReturn(Optional.of(instance));
    }

    @Test
    @DisplayName("Un « établi » attardé n'efface pas un « retiré » plus récent")
    void un_etabli_attarde_n_efface_pas_un_retire_recent() {
        service.declarerFait(ressource, "plans_soldes", false, t2);
        service.declarerFait(ressource, "PLANS_SOLDES", true, t1);

        assertThat(instance.getFaits()).isNull();
    }

    @Test
    @DisplayName("Dans l'ordre, chaque déclaration s'applique")
    void dans_l_ordre_chaque_declaration_s_applique() {
        service.declarerFait(ressource, "PLANS_SOLDES", true, t1);
        assertThat(instance.getFaits()).isEqualTo("PLANS_SOLDES");

        service.declarerFait(ressource, "PLANS_SOLDES", false, t2);
        assertThat(instance.getFaits()).isNull();
    }

    @Test
    @DisplayName("Chaque fait a sa propre date : un fait récent n'écarte pas un autre fait plus ancien")
    void chaque_fait_a_sa_date() {
        service.declarerFait(ressource, "CAUSES_ANALYSEES", true, t2);
        service.declarerFait(ressource, "PLANS_SOLDES", true, t1);

        assertThat(instance.getFaits()).contains("CAUSES_ANALYSEES", "PLANS_SOLDES");
    }
}
