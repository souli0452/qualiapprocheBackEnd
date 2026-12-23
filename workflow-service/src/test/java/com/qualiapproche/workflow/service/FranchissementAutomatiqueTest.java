package com.qualiapproche.workflow.service;

import com.qualiapproche.workflow.adapter.WorkflowConditionAdapter;
import com.qualiapproche.workflow.adapter.WorkflowEngineDAOAdapter;
import com.qualiapproche.workflow.adapter.action.WorkflowStepAction;
import com.qualiapproche.workflow.config.WorkflowDataInitializerAcces;
import com.qualiapproche.workflow.core.engine.WorkflowEngine;
import com.qualiapproche.workflow.core.port.output.IWorkflowEngine;
import com.qualiapproche.workflow.event.TransitionFranchieEvent;
import com.qualiapproche.workflow.model.ValidationHistory;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowStepField;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le passage de Traitement à Suivi quand la dernière action est soldée (WF-05), avec le vrai moteur. */
class FranchissementAutomatiqueTest {

    private static final String SOLDES = "RISQUE_PLANS_SOLDES";
    private static final Instant T1 = Instant.parse("2026-12-23T10:00:00Z");

    private final WorkflowRepository circuits = mock(WorkflowRepository.class);
    private final WorkflowTransitionRepository transitions = mock(WorkflowTransitionRepository.class);
    private final WorkflowValidationInstanceRepository instances = mock(WorkflowValidationInstanceRepository.class);
    private final WorkflowStepFieldRepository champs = mock(WorkflowStepFieldRepository.class);
    private final ValidationHistoryRepository historique = mock(ValidationHistoryRepository.class);
    private final ApplicationEventPublisher evenements = mock(ApplicationEventPublisher.class);
    private final UUID risque = UUID.randomUUID();
    private Workflow circuit;
    private WorkflowService service;

    private WorkflowValidationInstance dossierA(Workflow modele, String codeEtape) throws Exception {
        circuit = modele;
        circuit.setId(UUID.randomUUID());
        List<WorkflowTransition> toutes = new ArrayList<>();
        long id = 1;
        for (WorkflowStep etape : circuit.getSteps()) {
            etape.setId(id++);
            for (WorkflowTransition t : etape.getTransitions()) {
                t.setId(100L + toutes.size());
                toutes.add(t);
            }
        }
        when(circuits.findAllAvecEtapes()).thenReturn(List.of(circuit));
        when(circuits.signatureCatalogue()).thenReturn("v1");
        when(transitions.findAll()).thenReturn(toutes);
        when(transitions.existsByFromStepId(anyLong())).thenReturn(true);
        when(transitions.findByFromStepIdAndAutomatiqueTrueAndConditionRequise(anyLong(), anyString()))
                .thenAnswer(i -> toutes.stream().filter(t -> t.getFromStep().getId().equals(i.getArgument(0))
                        && t.isAutomatique() && i.getArgument(1).equals(t.getConditionRequise())).toList());
        BeanFactory beans = mock(BeanFactory.class);
        when(beans.getBean(anyString(), any(Class.class))).thenReturn(new WorkflowStepAction(transitions));
        IWorkflowEngine<IWorkflowData, TransitionPersistante, WorkflowPersistant> source =
                new WorkflowEngineDAOAdapter(circuits, transitions, mock(WorkflowConditionAdapter.class), beans);
        WorkflowEngine<IWorkflowData, TransitionPersistante, WorkflowPersistant> moteur = new WorkflowEngine<>(source);
        moteur.init();
        service = new WorkflowService(moteur, historique, evenements, circuits, instances, champs,
                mock(WorkflowFieldValueRepository.class), transitions, mock(WorkflowStepRepository.class),
                mock(StructureUtilisateurService.class), null);

        WorkflowValidationInstance instance = WorkflowValidationInstance.builder().id(UUID.randomUUID())
                .resourceId(risque.toString()).resourceType("RISQUE").workflowCode(circuit.getId().toString())
                .etatCode(etape(codeEtape).getId().toString()).status(ValidationStatus.EN_COURS).build();
        when(instances.findTopByResourceIdAndStatusOrderByStartedAtDesc(any(), any())).thenReturn(Optional.of(instance));
        when(instances.findById(instance.getId())).thenReturn(Optional.of(instance));
        when(instances.save(any())).thenAnswer(i -> i.getArgument(0));
        return instance;
    }

    private WorkflowStep etape(String code) {
        return circuit.getSteps().stream().filter(e -> code.equals(e.getCode())).findFirst().orElseThrow();
    }

    @ParameterizedTest(name = "circuit de revue : {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("Dernière action soldée : le risque passe en suivi, sans décideur, et l'historique le dit")
    void passe_en_suivi(boolean revue) throws Exception {
        WorkflowValidationInstance dossier = dossierA(revue ? WorkflowDataInitializerAcces.circuitRevueRisque()
                : WorkflowDataInitializerAcces.circuitRisque(), "RISQUE_TRAITEMENT");

        service.declarerFait(risque, SOLDES, true, T1);

        assertThat(dossier.getEtatCode()).isEqualTo(etape("RISQUE_SUIVI").getId().toString());
        assertThat(dossier.getStatus()).isEqualTo(ValidationStatus.EN_COURS);
        assertThat(dossier.getEtapeEntreeLe()).isNotNull();
        ArgumentCaptor<ValidationHistory> ligne = ArgumentCaptor.forClass(ValidationHistory.class);
        verify(historique).save(ligne.capture());
        assertThat(ligne.getValue().getValidatorUserId()).isEqualTo("SYSTEM");
        assertThat(ligne.getValue().getValidatorFullName()).isEqualTo("Système");
        assertThat(ligne.getValue().getComments()).contains("toutes les actions du risque sont soldées");
        ArgumentCaptor<TransitionFranchieEvent> evenement = ArgumentCaptor.forClass(TransitionFranchieEvent.class);
        verify(evenements).publishEvent(evenement.capture());
        assertThat(evenement.getValue().getAuteurId()).isNull();
    }

    @Test
    @DisplayName("Traitement relancé : les anciennes actions soldées ne le referment pas, la nouvelle si")
    void traitement_relance() throws Exception {
        WorkflowValidationInstance dossier = dossierA(WorkflowDataInitializerAcces.circuitRisque(), "RISQUE_TRAITEMENT");
        dossier.setFaits(SOLDES);
        String traitement = dossier.getEtatCode();

        service.declarerFait(risque, SOLDES, true, T1);
        assertThat(dossier.getEtatCode()).isEqualTo(traitement);

        service.declarerFait(risque, SOLDES, false, T1.plusSeconds(1));
        assertThat(dossier.getEtatCode()).isEqualTo(traitement);

        service.declarerFait(risque, SOLDES, true, T1.plusSeconds(2));
        assertThat(dossier.getEtatCode()).isEqualTo(etape("RISQUE_SUIVI").getId().toString());
    }

    @Test
    @DisplayName("Ailleurs dans le circuit, ou pour un fait ordinaire, rien ne bouge")
    void ailleurs() throws Exception {
        WorkflowValidationInstance dossier = dossierA(WorkflowDataInitializerAcces.circuitRisque(), "RISQUE_ANALYSE");
        String analyse = dossier.getEtatCode();

        service.declarerFait(risque, SOLDES, true, T1);
        service.declarerFait(risque, "RISQUE_ANALYSE_COMPLETE", true, T1);

        assertThat(dossier.getEtatCode()).isEqualTo(analyse);
        assertThat(dossier.getFaits()).contains(SOLDES, "RISQUE_ANALYSE_COMPLETE");
        verify(historique, never()).save(any());
    }

    @Test
    @DisplayName("Une saisie obligatoire sur l'étape laisse la décision à une personne ; le fait est gardé")
    void saisie_obligatoire() throws Exception {
        WorkflowValidationInstance dossier = dossierA(WorkflowDataInitializerAcces.circuitRisque(), "RISQUE_TRAITEMENT");
        String traitement = dossier.getEtatCode();
        when(champs.findByStepIdAndIsRequiredTrue(etape("RISQUE_TRAITEMENT").getId()))
                .thenReturn(List.of(WorkflowStepField.builder().id(7L).fieldLabel("Bilan").isRequired(true).build()));

        service.declarerFait(risque, SOLDES, true, T1);

        assertThat(dossier.getEtatCode()).isEqualTo(traitement);
        assertThat(dossier.getFaits()).isEqualTo(SOLDES);
    }
}
