package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Le circuit de revue d'un risque (réponse C10) : ouvert à chaque réouverture, il commence à la
 * réévaluation et finit comme le circuit par défaut, que le registre lit de la même façon.
 */
class CircuitRevueRisqueTest {

    private static final Set<String> STATUTS = Set.of("A_VALIDER", "EN_TRAITEMENT", "EN_SUIVI", "A_REEVALUER",
            "A_CLOTURER");

    private final Workflow circuit = WorkflowDataInitializer.circuitRevueRisque();

    private WorkflowStep etape(String code) {
        return circuit.getSteps().stream().filter(e -> code.equals(e.getCode())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Circuit RISQUE réservé à la cible REVUE, qui commence à la réévaluation")
    void reserve_a_la_revue() {
        assertThat(circuit.getResourceType()).isEqualTo("RISQUE");
        assertThat(circuit.getCibleId()).isEqualTo("REVUE");
        assertThat(circuit.estLeCircuitParDefaut()).isFalse();
        assertThat(circuit.getSteps()).hasSize(6);
        WorkflowStep premiere = circuit.getSteps().stream()
                .min(java.util.Comparator.comparing(WorkflowStep::getStepOrder)).orElseThrow();
        assertThat(premiere.getCode()).isEqualTo("RISQUE_REEVALUATION");
        assertThat(circuit.getSteps()).allSatisfy(e -> assertThat(STATUTS).contains(e.getEtatTraitement()));
    }

    @Test
    @DisplayName("À la réévaluation, rester maîtrisé ou repartir au traitement dépend d'une cotation faite pendant la revue")
    void aiguillage_de_la_reevaluation() {
        List<WorkflowTransition> sorties = etape("RISQUE_REEVALUATION").getTransitions();

        assertThat(sorties).extracting(WorkflowTransition::getConditionRequise).containsExactlyInAnyOrder(
                WorkflowDataInitializer.FAIT_RISQUE_REVUE_MAITRISE, WorkflowDataInitializer.FAIT_RISQUE_REVUE_A_TRAITER);
        assertThat(sorties).allSatisfy(t -> assertThat(t.getConditionLibelle()).isNotBlank());
    }

    @Test
    @DisplayName("Pas de rejet ni de retour à l'analyse : les renvois ramènent à la réévaluation")
    void renvois() {
        List<WorkflowTransition> toutes = circuit.getSteps().stream().flatMap(e -> e.getTransitions().stream()).toList();

        assertThat(toutes).extracting(WorkflowTransition::getCode).doesNotContain("REJETER_LE_RISQUE", "REANALYSER");
        assertThat(toutes).filteredOn(t -> t.getDecision() == StepDecision.REJETE)
                .allSatisfy(t -> assertThat(t.getToStep().getCode()).isEqualTo("RISQUE_REEVALUATION"));
    }

    @Test
    @DisplayName("Les issues terminales sont celles que le registre interprète déjà")
    void issues() {
        List<String> terminales = circuit.getSteps().stream().flatMap(e -> e.getTransitions().stream())
                .filter(WorkflowTransition::isTerminal).map(WorkflowTransition::getCode).distinct().toList();

        assertThat(terminales).containsExactlyInAnyOrder("ACCEPTER_LE_RISQUE", "METTRE_SOUS_SURVEILLANCE",
                "CLORE_LE_RISQUE");
    }
}
