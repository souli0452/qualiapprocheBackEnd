package com.qualiapproche.workflow.config;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.TypeRessource;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CircuitActionParDefautTest {

    private static final List<Workflow> CIRCUITS = List.of(WorkflowDataInitializer.circuitActionEnjeuParDefaut(),
            WorkflowDataInitializer.circuitActionRisqueParDefaut(), WorkflowDataInitializer.circuitActionOpportuniteParDefaut());

    private static WorkflowTransition action(Workflow circuit, String code) {
        return circuit.getSteps().stream().flatMap(e -> e.getTransitions().stream())
                .filter(t -> code.equals(t.getCode())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Chaque famille a son circuit, sa file de rappels et des états que les modules savent lire")
    void familles() {
        for (Workflow circuit : CIRCUITS) {
            assertThat(TypeRessource.normaliser(circuit.getResourceType())).isEqualTo(circuit.getResourceType());
            assertThat(AdressesMessagerie.rappelsPour(circuit.getResourceType())).isNotNull();
            assertThat(circuit.estLeCircuitParDefaut()).isTrue();
            assertThat(circuit.getSteps()).extracting(WorkflowStep::getEtatTraitement)
                    .allMatch(etat -> StatutAction.lire(etat) != null);
        }
        assertThat(AdressesMessagerie.rappelsPour("ACTION_ENJEU")).isEqualTo(AdressesMessagerie.RAPPELS_CONTEXTE);
        assertThat(AdressesMessagerie.rappelsPour("ACTION_RISQUE")).isEqualTo(AdressesMessagerie.RAPPELS_PLANIFICATION);
    }

    @Test
    @DisplayName("La preuve n'est exigée que pour l'action d'un enjeu")
    void preuve() {
        assertThat(action(CIRCUITS.get(0), "DECLARER_L_ACTION_REALISEE").getConditionRequise()).isEqualTo("ACTION_PREUVE_DEPOSEE");
        assertThat(action(CIRCUITS.get(1), "DECLARER_L_ACTION_REALISEE").getConditionRequise()).isNull();
    }

    @Test
    @DisplayName("Déclinée, l'action revient à celui qui répond du dossier, dont le choix devient le titulaire")
    void refus() {
        WorkflowTransition decliner = action(CIRCUITS.get(0), "DECLINER_L_ACTION");

        assertThat(decliner.getDecision()).isEqualTo(StepDecision.REJETE);
        assertThat(decliner.getToStep().getResponsableRole()).isEqualTo("@CREATEUR");
        assertThat(decliner.getToStep().getChampTitulaire()).isEqualTo("responsableId");
        assertThat(action(CIRCUITS.get(0), "SOLDER_L_ACTION").isTerminal()).isTrue();
    }
}
