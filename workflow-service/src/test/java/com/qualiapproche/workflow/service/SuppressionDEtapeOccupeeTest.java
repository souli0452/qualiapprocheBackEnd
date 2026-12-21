package com.qualiapproche.workflow.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.workflow.core.port.input.IWorkflowEnginePort;
import com.qualiapproche.workflow.dto.WorkflowDto;
import com.qualiapproche.workflow.dto.WorkflowStepDto;
import com.qualiapproche.workflow.model.ValidationHistory;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.persistence.model.IWorkflowData;
import com.qualiapproche.workflow.persistence.model.TransitionPersistante;
import com.qualiapproche.workflow.persistence.model.WorkflowPersistant;
import com.qualiapproche.workflow.repository.ValidationHistoryRepository;
import com.qualiapproche.workflow.repository.WorkflowFieldValueRepository;
import com.qualiapproche.workflow.repository.WorkflowRepository;
import com.qualiapproche.workflow.repository.WorkflowStepFieldRepository;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowTransitionRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** C11 : un circuit occupé est figé ; un circuit sans instance en cours reste modifiable. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SuppressionDEtapeOccupeeTest {

    @Mock private IWorkflowEnginePort<IWorkflowData, TransitionPersistante, WorkflowPersistant> moteur;
    @Mock private ValidationHistoryRepository historyRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private WorkflowRepository workflowRepository;
    @Mock private WorkflowValidationInstanceRepository validationInstanceRepository;
    @Mock private WorkflowStepFieldRepository stepFieldRepository;
    @Mock private WorkflowFieldValueRepository fieldValueRepository;
    @Mock private WorkflowTransitionRepository transitionRepository;
    @Mock private WorkflowStepRepository stepRepository;

    private WorkflowService service;
    private final UUID circuitId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new WorkflowService(moteur, historyRepository, eventPublisher, workflowRepository,
                validationInstanceRepository, stepFieldRepository, fieldValueRepository,
                transitionRepository, stepRepository,
                org.mockito.Mockito.mock(StructureUtilisateurService.class), null);
    }

    private Workflow circuit() {
        Workflow circuit = Workflow.builder().nom("Circuit NC").resourceType("NON_CONFORMITE")
                .actif(true).build();
        circuit.setId(circuitId);
        List<WorkflowStep> etapes = new ArrayList<>();
        etapes.add(etape(1L, "RECEPTION", "Réception", 1, circuit));
        etapes.add(etape(2L, "TRAITEMENT", "Traitement", 2, circuit));
        etapes.add(etape(3L, "VALIDATION", "Validation", 3, circuit));
        circuit.setSteps(etapes);
        when(workflowRepository.findById(circuitId)).thenReturn(Optional.of(circuit));
        when(workflowRepository.findByResourceType("NON_CONFORMITE")).thenReturn(List.of(circuit));
        return circuit;
    }

    private WorkflowStep etape(Long id, String code, String nom, int ordre, Workflow circuit) {
        WorkflowStep etape = new WorkflowStep();
        etape.setId(id);
        etape.setCode(code);
        etape.setNomEtape(nom);
        etape.setStepOrder(ordre);
        etape.setWorkflow(circuit);
        return etape;
    }

    private WorkflowDto dto(Workflow circuit, Long etapeRetiree) {
        List<WorkflowStepDto> etapes = circuit.getSteps().stream()
                .filter(etape -> !etape.getId().equals(etapeRetiree))
                .map(etape -> WorkflowStepDto.builder()
                        .id(etape.getId()).code(etape.getCode()).nomEtape(etape.getNomEtape())
                        .stepOrder(etape.getStepOrder()).transitions(List.of()).fields(List.of())
                        .build())
                .toList();
        return WorkflowDto.builder().id(circuitId).nom(circuit.getNom())
                .resourceType(circuit.getResourceType()).actif(true).steps(etapes).build();
    }

    private void circuitOccupe(boolean occupe) {
        when(validationInstanceRepository.existsByWorkflowCodeAndStatus(
                circuitId.toString(), ValidationStatus.EN_COURS)).thenReturn(occupe);
    }

    @Test
    @DisplayName("Une modification, même sans retrait d'étape, est refusée sur un circuit occupé")
    void modificationCircuitOccupe_refusee() {
        Workflow circuit = circuit();
        circuitOccupe(true);

        assertThatThrownBy(() -> service.updateWorkflow(circuitId, dto(circuit, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Dupliquez-le")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);

        verify(workflowRepository, never()).save(any());
        verify(historyRepository, never()).save(any(ValidationHistory.class));
    }

    @Test
    @DisplayName("Le retrait d'une étape est refusé tant qu'une instance du circuit est en cours")
    void retraitEtapeCircuitOccupe_refuse() {
        Workflow circuit = circuit();
        circuitOccupe(true);

        assertThatThrownBy(() -> service.updateWorkflow(circuitId, dto(circuit, 2L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("des dossiers y sont actuellement en cours");

        assertThat(circuit.getSteps()).hasSize(3);
        verify(workflowRepository, never()).save(any());
    }

    @Test
    @DisplayName("Le retrait d'une étape reste possible sur un circuit sans instance en cours")
    void retraitEtapeCircuitLibre_accepte() {
        Workflow circuit = circuit();
        circuitOccupe(false);
        when(validationInstanceRepository.findByEtatCodeInAndStatus(anyList(), any()))
                .thenReturn(List.of());

        service.updateWorkflow(circuitId, dto(circuit, 2L));

        assertThat(circuit.getSteps()).extracting(WorkflowStep::getCode)
                .containsExactly("RECEPTION", "VALIDATION");
        verify(workflowRepository).save(circuit);
    }

    @Test
    @DisplayName("Une modification de circuit libre qui ne retire aucune étape ne touche aucun dossier")
    void modificationCircuitLibre_aucunDossierTouche() {
        Workflow circuit = circuit();
        circuitOccupe(false);

        service.updateWorkflow(circuitId, dto(circuit, null));

        verify(validationInstanceRepository, never()).findByEtatCodeInAndStatus(anyList(), any());
        verify(historyRepository, never()).save(any(ValidationHistory.class));
    }
}
