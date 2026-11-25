package com.qualiapproche.workflow.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.repository.WorkflowTransitionRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * La soumission au nom du créateur reste étroite : le créateur inscrit, à son étape, et rien d'autre.
 * Le chemin heureux traverse le moteur, que ce test ne monte pas ; il est couvert par la délégation
 * (IdentiteDelegueeTest) et par l'habilitation @CREATEUR déjà en place.
 */
class SoumissionPourLeCreateurTest {

    private final WorkflowValidationInstanceRepository instances = Mockito.mock(WorkflowValidationInstanceRepository.class);
    private final WorkflowTransitionRepository transitions = Mockito.mock(WorkflowTransitionRepository.class);
    private WorkflowService service;
    private final UUID ressource = UUID.randomUUID();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparer() {
        service = new WorkflowService(Mockito.mock(com.qualiapproche.workflow.core.port.input.IWorkflowEnginePort.class),
                Mockito.mock(com.qualiapproche.workflow.repository.ValidationHistoryRepository.class),
                Mockito.mock(org.springframework.context.ApplicationEventPublisher.class),
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowRepository.class), instances,
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowStepFieldRepository.class),
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowFieldValueRepository.class), transitions,
                Mockito.mock(com.qualiapproche.workflow.repository.WorkflowStepRepository.class),
                Mockito.mock(StructureUtilisateurService.class), null);
        WorkflowValidationInstance instance = WorkflowValidationInstance.builder()
                .resourceId(ressource.toString()).createurId("auditeur-1").etatCode("12").build();
        when(instances.findTopByResourceIdAndStatusOrderByStartedAtDesc(eq(ressource.toString()), any()))
                .thenReturn(Optional.of(instance));
    }

    private void etapeReserveeA(String role) {
        WorkflowStep etape = WorkflowStep.builder().responsableRole(role).build();
        WorkflowTransition soumettre = WorkflowTransition.builder().code("SOUMETTRE").fromStep(etape)
                .decision(StepDecision.APPROUVE).build();
        when(transitions.findByFromStepIdAndDecision(12L, StepDecision.APPROUVE)).thenReturn(List.of(soumettre));
    }

    @Test
    @DisplayName("Une autre personne que le créateur inscrit est refusée")
    void une_autre_personne_est_refusee() {
        etapeReserveeA("@CREATEUR");

        assertThatThrownBy(() -> service.soumettrePourLeCreateur(ressource, "auditeur-2", null))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("Hors de l'étape du créateur, aucune décision ne se prend en son nom")
    void hors_de_l_etape_du_createur_refuse() {
        etapeReserveeA("PILOTE_PROCESSUS");

        assertThatThrownBy(() -> service.soumettrePourLeCreateur(ressource, "auditeur-1", null))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
