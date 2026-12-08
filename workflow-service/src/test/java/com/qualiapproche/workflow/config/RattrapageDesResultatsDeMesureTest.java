package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.repository.WorkflowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * La décision sur un résultat de mesure revient au titulaire désigné par le pilotage, y compris sur
 * les installations où le circuit était déjà en base avec l'habilitation par rôle {@code PILOTE}.
 */
class RattrapageDesResultatsDeMesureTest {

    private WorkflowRepository workflowRepository;
    private RattrapageDesResultatsDeMesure rattrapage;

    @BeforeEach
    void setUp() {
        workflowRepository = mock(WorkflowRepository.class);
        rattrapage = new RattrapageDesResultatsDeMesure(workflowRepository);
        when(workflowRepository.findByResourceType(any())).thenReturn(List.of());
    }

    private static WorkflowStep etape(Workflow circuit) {
        return circuit.getSteps().stream()
                .filter(s -> "RESULTAT_A_VALIDER".equals(s.getCode()))
                .findFirst().orElseThrow();
    }

    /** Le circuit tel qu'il a été livré avant la correction : décision ouverte au rôle PILOTE. */
    private static Workflow circuitDAvant() {
        Workflow circuit = WorkflowDataInitializer.circuitResultatMesureParDefaut();
        etape(circuit).getTransitions().forEach(t -> t.setRequiredRole("PILOTE"));
        return circuit;
    }

    @Test
    @DisplayName("Le circuit livré réserve la décision au titulaire : ses deux transitions l'exigent")
    void circuitLivre_reserveAuTitulaire() {
        WorkflowStep aValider = etape(WorkflowDataInitializer.circuitResultatMesureParDefaut());

        assertThat(aValider.getTransitions()).hasSize(2)
                .extracting(WorkflowTransition::getRequiredRole)
                .containsOnly("@TITULAIRE");
    }

    @Test
    @DisplayName("Un circuit en base resté au rôle PILOTE est rendu au titulaire")
    void circuitEnBase_auRolePilote_renduAuTitulaire() {
        Workflow circuit = circuitDAvant();
        when(workflowRepository.findByResourceType("RESULTAT_MESURE")).thenReturn(List.of(circuit));

        rattrapage.run();

        WorkflowStep aValider = etape(circuit);
        assertThat(aValider.getTransitions())
                .extracting(WorkflowTransition::getRequiredRole)
                .containsOnly("@TITULAIRE");
        assertThat(aValider.getResponsableRole())
                .as("le rôle de l'étape n'adresse que le courriel, et concorde avec le catalogue")
                .isEqualTo("PILOTE");
        assertThat(circuit.getUpdateAt()).as("le catalogue doit voir le circuit changé").isNotNull();
        verify(workflowRepository).save(circuit);
    }

    @Test
    @DisplayName("Une habilitation choisie par l'administrateur n'est pas touchée")
    void habilitationChoisieParLAdministrateur_preservee() {
        Workflow circuit = circuitDAvant();
        WorkflowStep aValider = etape(circuit);
        aValider.getTransitions().forEach(t -> t.setRequiredRole("RESPONSABLE_QUALITE"));
        when(workflowRepository.findByResourceType("RESULTAT_MESURE")).thenReturn(List.of(circuit));

        rattrapage.run();

        assertThat(aValider.getTransitions())
                .extracting(WorkflowTransition::getRequiredRole)
                .containsOnly("RESPONSABLE_QUALITE");
        verify(workflowRepository, never()).save(any());
    }

    @Test
    @DisplayName("Idempotent : un circuit déjà corrigé n'est pas réécrit")
    void circuitDejaCorrige_nonReecrit() {
        Workflow circuit = WorkflowDataInitializer.circuitResultatMesureParDefaut();
        when(workflowRepository.findByResourceType("RESULTAT_MESURE")).thenReturn(List.of(circuit));

        rattrapage.run();

        verify(workflowRepository, never()).save(any());
    }

    @Test
    @DisplayName("Seule l'étape livrée des résultats est visée : une autre étape au rôle PILOTE reste au rôle")
    void autreEtape_nonTouchee() {
        Workflow circuit = circuitDAvant();
        WorkflowStep autre = WorkflowStep.builder().code("ETAPE_AJOUTEE").nomEtape("Ajoutée")
                .stepOrder(2).responsableRole("PILOTE").build();
        WorkflowTransition aTransitionAutre = WorkflowTransition.builder().fromStep(autre).terminal(true)
                .decision(com.qualiapproche.workflow.model.StepDecision.APPROUVE).label("Valider")
                .requiredRole("PILOTE").build();
        autre.getTransitions().add(aTransitionAutre);
        circuit.addStep(autre);
        when(workflowRepository.findByResourceType("RESULTAT_MESURE")).thenReturn(List.of(circuit));

        rattrapage.run();

        assertThat(aTransitionAutre.getRequiredRole()).isEqualTo("PILOTE");
        assertThat(etape(circuit).getTransitions())
                .extracting(WorkflowTransition::getRequiredRole)
                .containsOnly("@TITULAIRE");
    }
}
