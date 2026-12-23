package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowStepField;
import com.qualiapproche.workflow.model.WorkflowTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CircuitOpportuniteParDefautTest {

    @Test
    @DisplayName("Le réexamen s'ouvre à la décision, sans identification, et garde toutes les issues")
    void reexamen() {
        Workflow reexamen = WorkflowDataInitializer.circuitReexamenOpportunite();

        assertThat(reexamen.getCibleId()).isEqualTo("REEXAMEN");
        assertThat(reexamen.getSteps()).extracting(com.qualiapproche.workflow.model.WorkflowStep::getCode)
                .containsExactly("OPPORTUNITE_DECISION", "OPPORTUNITE_EVALUATION", "OPPORTUNITE_CONCRETISATION",
                        "OPPORTUNITE_BILAN");
        assertThat(reexamen.getSteps()).extracting(com.qualiapproche.workflow.model.WorkflowStep::getStepOrder)
                .containsExactly(1, 2, 3, 4);
        assertThat(reexamen.getSteps()).flatExtracting(com.qualiapproche.workflow.model.WorkflowStep::getTransitions)
                .allSatisfy(t -> assertThat(t.isTerminal() || reexamen.getSteps().contains(t.getToStep())).isTrue());
    }

    private final Workflow circuit = WorkflowDataInitializer.circuitOpportuniteParDefaut();

    private WorkflowStep etape(String code) {
        return circuit.getSteps().stream().filter(e -> code.equals(e.getCode())).findFirst().orElseThrow();
    }

    private WorkflowTransition action(String etape, String code) {
        return etape(etape).getTransitions().stream().filter(t -> code.equals(t.getCode()))
                .findFirst().orElseThrow();
    }

    @Test
    void typeEtCircuitSontSemesAuDemarrage() throws Exception {
        com.qualiapproche.workflow.repository.WorkflowRepository depot =
                org.mockito.Mockito.mock(com.qualiapproche.workflow.repository.WorkflowRepository.class);
        org.mockito.Mockito.when(depot.findByResourceType(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(List.of());

        new WorkflowDataInitializer(depot).run();

        org.mockito.ArgumentCaptor<Workflow> enregistres = org.mockito.ArgumentCaptor.forClass(Workflow.class);
        org.mockito.Mockito.verify(depot, org.mockito.Mockito.atLeastOnce()).save(enregistres.capture());
        assertThat(enregistres.getAllValues()).anyMatch(w -> "OPPORTUNITE".equals(w.getResourceType())
                && "Workflow Défaut Opportunité".equals(w.getNom()));
        assertThat(com.qualiapproche.workflow.model.TypeRessource.normaliser(" opportunite "))
                .isEqualTo("OPPORTUNITE");
    }

    @Test
    void cinqEtapesEtStatutsDeLAnnexeA3() {
        assertThat(circuit.getResourceType()).isEqualTo("OPPORTUNITE");
        assertThat(circuit.getSteps()).extracting(WorkflowStep::getEtatTraitement)
                .containsExactly("BROUILLON", "IDENTIFIEE", "EVALUEE", "EN_CONCRETISATION", "EN_CONCRETISATION");
        assertThat(circuit.getSteps()).extracting(WorkflowStep::getResponsableRole)
                .containsExactly("@CREATEUR", "@TITULAIRE", "DIRECTION", "@TITULAIRE", "RISK_MANAGER");
    }

    @Test
    void cotationsPlansEtBeneficesSontDesFaitsExplicites() {
        assertThat(action("OPPORTUNITE_EVALUATION", "EVALUER").getConditionRequise())
                .isEqualTo("OPPORTUNITE_COTATION_COMPLETE");
        assertThat(action("OPPORTUNITE_CONCRETISATION", "CONCRETISATION_TERMINEE").getConditionRequise())
                .isEqualTo("OPPORTUNITE_PLANS_ACTION_SOLDES");
        assertThat(action("OPPORTUNITE_BILAN", "DECLARER_REALISEE").getConditionRequise())
                .isEqualTo("OPPORTUNITE_BENEFICES_MESURES");
        assertThat(action("OPPORTUNITE_IDENTIFICATION", "SOUMETTRE").getConditionRequise())
                .isEqualTo("OPPORTUNITE_FICHE_COMPLETE");
    }

    @Test
    void decisionsEtLeursSaisiesSontExigeesParAction() {
        assertThat(action("OPPORTUNITE_DECISION", "RETENIR").getToStep().getCode())
                .isEqualTo("OPPORTUNITE_CONCRETISATION");
        assertThat(action("OPPORTUNITE_DECISION", "DEMANDER_COMPLEMENT").getToStep().getCode())
                .isEqualTo("OPPORTUNITE_EVALUATION");
        assertThat(action("OPPORTUNITE_DECISION", "REPORTER").isTerminal()).isTrue();
        assertThat(action("OPPORTUNITE_DECISION", "ABANDONNER").getDecision())
                .isEqualTo(StepDecision.REJETE);
        assertThat(action("OPPORTUNITE_BILAN", "DECLARER_REALISEE").getDecision())
                .isEqualTo(StepDecision.CLOTURE);

        List<WorkflowStepField> champs = etape("OPPORTUNITE_DECISION").getFields();
        assertThat(champs).allSatisfy(champ -> assertThat(champ.isRequired()).isTrue());
        assertThat(champs).extracting(WorkflowStepField::getActionCode)
                .containsExactly("RETENIR", "REPORTER", "ABANDONNER");
        assertThat(champs.get(0).getOptions()).contains("EXPLOITER", "PARTAGER", "AMELIORER");
        assertThat(etape("OPPORTUNITE_BILAN").getFields()).singleElement()
                .satisfies(champ -> assertThat(champ.getActionCode()).isEqualTo("ABANDONNER"));
    }

    @Test
    void permissionsMetierCumulativesAvecLeRoleDeChaqueEtape() {
        assertThat(action("OPPORTUNITE_IDENTIFICATION", "SOUMETTRE").getRequiredPermission())
                .isEqualTo("RSK_SUBMIT");
        assertThat(action("OPPORTUNITE_EVALUATION", "EVALUER").getRequiredPermission())
                .isEqualTo("RSK_ASSESS");
        assertThat(action("OPPORTUNITE_DECISION", "RETENIR").getRequiredPermission())
                .isEqualTo("RSK_ACCEPT_HIGH");
        assertThat(action("OPPORTUNITE_DECISION", "REPORTER").getRequiredPermission())
                .isEqualTo("RSK_ACCEPT_HIGH");
        assertThat(action("OPPORTUNITE_DECISION", "DEMANDER_COMPLEMENT").getRequiredPermission())
                .isEqualTo("RSK_ACCEPT_HIGH");
        assertThat(action("OPPORTUNITE_DECISION", "ABANDONNER").getRequiredPermission())
                .isEqualTo("RSK_ACCEPT_HIGH");
        assertThat(action("OPPORTUNITE_CONCRETISATION", "CONCRETISATION_TERMINEE")
                .getRequiredPermission()).isEqualTo("RSK_TREAT");
        assertThat(action("OPPORTUNITE_BILAN", "DECLARER_REALISEE").getRequiredPermission())
                .isEqualTo("RSK_MANAGE");
        assertThat(action("OPPORTUNITE_BILAN", "ABANDONNER").getRequiredPermission())
                .isEqualTo("RSK_MANAGE");

        assertThat(circuit.getSteps()).allSatisfy(etape -> etape.getTransitions().forEach(transition -> {
            assertThat(transition.getRequiredRole()).isEqualTo(etape.getResponsableRole());
            assertThat(transition.getRequiredPermission()).isNotBlank();
        }));
    }

    @Test
    void decisionsTerminalesPortentLeurPropreModele() {
        assertThat(action("OPPORTUNITE_DECISION", "REPORTER").getEmailTemplateCode())
                .isEqualTo("opportuniteReportee");
        assertThat(action("OPPORTUNITE_BILAN", "DECLARER_REALISEE").getEmailTemplateCode())
                .isEqualTo("opportuniteRealisee");
    }
}
