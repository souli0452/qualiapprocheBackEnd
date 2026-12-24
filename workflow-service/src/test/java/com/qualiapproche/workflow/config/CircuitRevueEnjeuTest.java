package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CircuitRevueEnjeuTest {

    private final Workflow circuit = WorkflowDataInitializer.circuitRevueEnjeu();

    private WorkflowTransition action(String etape, String code) {
        return circuit.getSteps().stream().filter(e -> etape.equals(e.getCode()))
                .flatMap(e -> e.getTransitions().stream()).filter(t -> code.equals(t.getCode()))
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Réservé à la revue, il commence au réexamen par le responsable de l'enjeu")
    void reserveALaRevue() {
        assertThat(circuit.getResourceType()).isEqualTo("ENJEU");
        assertThat(circuit.getCibleId()).isEqualTo("REVUE");
        assertThat(circuit.estLeCircuitParDefaut()).isFalse();
        assertThat(circuit.getSteps()).extracting(WorkflowStep::getEtatTraitement).containsExactly("A_REEXAMINER",
                "A_REEXAMINER", "A_REEXAMINER", "EN_TRAITEMENT", "A_EVALUER_EFFICACITE", "A_EVALUER_EFFICACITE");
        assertThat(circuit.getSteps().getFirst().getResponsableRole()).isEqualTo("@TITULAIRE");
        assertThat(action("ENJEU_REEXAMEN", "SOUMETTRE_LA_REVUE").getConditionRequise()).isEqualTo("ENJEU_REVUE_COMPLETE");
        assertThat(action("ENJEU_REEXAMEN", "SOUMETTRE_LA_REVUE").getRequiredPermission()).isEqualTo("ENJ_MONITOR");
    }

    @Test
    @DisplayName("Valider, engager et transmettre à la direction attendent chacun leur fait")
    void aiguillage() {
        assertThat(action("ENJEU_REVUE_VALIDATION", "VALIDER_LA_REVUE").isTerminal()).isTrue();
        assertThat(action("ENJEU_REVUE_VALIDATION", "VALIDER_LA_REVUE").getConditionRequise()).isEqualTo("ENJEU_SANS_ARBITRAGE");
        assertThat(action("ENJEU_REVUE_VALIDATION", "TRANSMETTRE_A_LA_DIRECTION").getConditionRequise())
                .isEqualTo("ENJEU_ARBITRAGE_REQUIS");
        assertThat(action("ENJEU_REVUE_VALIDATION", "ENGAGER_LE_TRAITEMENT").getConditionRequise())
                .isEqualTo("ENJEU_TRAITEMENT_SANS_ARBITRAGE");
        assertThat(action("ENJEU_ARBITRAGE", "CONFIRMER_LA_REVUE").isTerminal()).isTrue();
    }

    @Test
    @DisplayName("Un retour ramène au réexamen, et le traitement relancé finit comme celui du circuit par défaut")
    void retourEtTraitement() {
        assertThat(circuit.getSteps()).flatExtracting(WorkflowStep::getTransitions)
                .filteredOn(t -> t.getDecision() == StepDecision.REJETE && "RETOURNER_LA_REVUE".equals(t.getCode()))
                .hasSize(2).allSatisfy(t -> assertThat(t.getToStep().getCode()).isEqualTo("ENJEU_REEXAMEN"));
        assertThat(action("ENJEU_TRAITEMENT", "TRAITEMENT_REALISE").isAutomatique()).isTrue();
        assertThat(action("ENJEU_CLOTURE", "CLOTURER_LE_TRAITEMENT").isTerminal()).isTrue();
        assertThat(action("ENJEU_CLOTURE", "RELANCER_LE_TRAITEMENT").getToStep().getCode()).isEqualTo("ENJEU_TRAITEMENT");
    }
}
