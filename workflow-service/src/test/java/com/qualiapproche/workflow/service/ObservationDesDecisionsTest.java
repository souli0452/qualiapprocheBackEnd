package com.qualiapproche.workflow.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.workflow.core.model.Etat;
import com.qualiapproche.workflow.core.model.ExecutionContext;
import com.qualiapproche.workflow.core.port.input.IWorkflowEnginePort;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.persistence.model.IWorkflowData;
import com.qualiapproche.workflow.persistence.model.TransitionPersistante;
import com.qualiapproche.workflow.persistence.model.WorkflowPersistant;
import com.qualiapproche.workflow.repository.ValidationHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ObservationDesDecisionsTest {

    private ServicePourTest service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new ServicePourTest(mock(IWorkflowEnginePort.class), mock(ValidationHistoryRepository.class),
                mock(ApplicationEventPublisher.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RISQUE", "OPPORTUNITE"})
    void observationObligatoirePourRisqueEtOpportunite(String type) {
        WorkflowValidationInstance instance = instance(type, "   ");

        assertThatThrownBy(() -> service.decider(instance))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("observation non vide")
                .hasMessageContaining("risque ou une opportunité");
    }

    @Test
    void observationAbsenteEstRefuseePourLesDeuxFamilles() {
        for (String type : List.of("RISQUE", "OPPORTUNITE")) {
            assertThatThrownBy(() -> service.decider(instance(type, null)))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("observation non vide");
        }
    }

    @Test
    void autreFamilleConserveCommentaireFacultatif() {
        assertThat(service.decider(instance("DOCUMENT", null))).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RISQUE", "OPPORTUNITE"})
    void observationNonVideAcceptee(String type) {
        assertThat(service.decider(instance(type, "Décision motivée"))).isNotNull();
    }

    @Test
    void unEnjeuSeValideSansCommentaireMaisNeSeRefusePasSansMotif() {
        assertThat(service.decider(instance("ENJEU", null))).isNotNull();

        service.refus = true;
        assertThatThrownBy(() -> service.decider(instance("ENJEU", " ")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("motif est obligatoire");
        assertThat(service.decider(instance("ENJEU", "Hors de mon périmètre"))).isNotNull();
        assertThat(service.decider(instance("DOCUMENT", null))).isNotNull();
    }

    private WorkflowValidationInstance instance(String type, String observation) {
        Etat etat = new Etat("1");
        return WorkflowValidationInstance.builder()
                .id(UUID.randomUUID()).resourceId(UUID.randomUUID().toString()).resourceType(type)
                .workflowCode("circuit").etatCode("1").status(ValidationStatus.EN_COURS)
                .observation(observation).build();
    }

    private static class ServicePourTest extends AbstractWorkflowService<WorkflowValidationInstance> {
        private final JpaRepository<WorkflowValidationInstance, UUID> repository;
        private boolean refus;

        @SuppressWarnings("unchecked")
        ServicePourTest(IWorkflowEnginePort<IWorkflowData, TransitionPersistante, WorkflowPersistant> moteur,
                        ValidationHistoryRepository historique, ApplicationEventPublisher evenements) {
            super(moteur, historique, evenements);
            this.repository = mock(JpaRepository.class);
        }

        WorkflowValidationInstance decider(WorkflowValidationInstance instance) {
            instance.setEtat(new Etat("1"));
            return transitionDossier(instance, "10");
        }

        @Override
        protected TransitionPersistante resoudreTransition(WorkflowValidationInstance data, String code) {
            TransitionPersistante transition = new TransitionPersistante(code, data.getEtat(), new Etat("2"));
            transition.setRefus(refus);
            return transition;
        }

        @Override
        protected void verifierHabilitation(ExecutionContext<IWorkflowData> contexte,
                                            TransitionPersistante transition) {
        }

        @Override
        protected WorkflowValidationInstance updateHistorique(
                WorkflowValidationInstance data, TransitionPersistante transition,
                ExecutionContext<IWorkflowData> contexte) {
            return data;
        }

        @Override
        protected JpaRepository<WorkflowValidationInstance, UUID> getRepository() {
            return repository;
        }

        @Override
        protected String getWorkflowCode() {
            return "circuit";
        }

        @Override
        protected String getCurrentUserId() {
            return "agent";
        }
    }
}
