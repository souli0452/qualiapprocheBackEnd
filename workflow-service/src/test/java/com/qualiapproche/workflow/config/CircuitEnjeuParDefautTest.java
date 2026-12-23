package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.TypeRessource;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CircuitEnjeuParDefautTest {

    private final Workflow circuit = WorkflowDataInitializer.circuitEnjeuParDefaut();

    private WorkflowTransition action(String etape, String code) {
        return circuit.getSteps().stream().filter(e -> etape.equals(e.getCode()))
                .flatMap(e -> e.getTransitions().stream()).filter(t -> code.equals(t.getCode()))
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Chaque étape publie le statut que contexte-service recopie, et n'a qu'un acteur")
    void etapes() {
        assertThat(TypeRessource.normaliser("enjeu")).isEqualTo("ENJEU");
        assertThat(circuit.estLeCircuitParDefaut()).isTrue();
        assertThat(circuit.getSteps()).extracting(WorkflowStep::getEtatTraitement)
                .containsExactly("BROUILLON", "EN_EVALUATION", "A_VALIDER", "A_VALIDER", "EN_TRAITEMENT", "A_EVALUER_EFFICACITE",
                        "A_EVALUER_EFFICACITE", "EN_EVALUATION");
        assertThat(circuit.getSteps()).extracting(WorkflowStep::getResponsableRole)
                .containsExactly("@CREATEUR", "@TITULAIRE", "RESPONSABLE_QUALITE", "DIRECTION", "@TITULAIRE", "@TITULAIRE",
                        "RESPONSABLE_QUALITE", "RESPONSABLE_QUALITE");
    }

    @Test
    @DisplayName("À la validation, clore et transmettre à la direction s'excluent : chacune attend son fait")
    void arbitrage() {
        assertThat(action("ENJEU_VALIDATION", "VALIDER_L_ENJEU").isTerminal()).isTrue();
        assertThat(action("ENJEU_VALIDATION", "VALIDER_L_ENJEU").getConditionRequise()).isEqualTo("ENJEU_SANS_ARBITRAGE");
        assertThat(action("ENJEU_VALIDATION", "TRANSMETTRE_A_LA_DIRECTION").getConditionRequise())
                .isEqualTo("ENJEU_ARBITRAGE_REQUIS");
        assertThat(action("ENJEU_ARBITRAGE", "CONFIRMER_L_ENJEU").isTerminal()).isTrue();
        assertThat(action("ENJEU_ARBITRAGE", "CONFIRMER_L_ENJEU").getRequiredPermission()).isEqualTo("ENJ_ARBITRATE");
    }

    @Test
    @DisplayName("Retours, refus et rejet sont des décisions négatives : un motif y sera exigé")
    void refus() {
        assertThat(circuit.getSteps()).flatExtracting(WorkflowStep::getTransitions)
                .filteredOn(t -> t.getDecision() == StepDecision.REJETE)
                .extracting(WorkflowTransition::getCode)
                .containsExactlyInAnyOrder("REFUSER_LA_RESPONSABILITE", "RENVOYER_A_L_EVALUATION", "REJETER_L_ENJEU",
                        "RENVOYER_A_L_EVALUATION", "RELANCER_LE_TRAITEMENT");
    }

    @Test
    @DisplayName("Refuser la responsabilité mène au responsable qualité, dont le choix devient le titulaire")
    void reaffectation() {
        WorkflowStep reaffectation = action("ENJEU_EVALUATION", "REFUSER_LA_RESPONSABILITE").getToStep();

        assertThat(reaffectation.getCode()).isEqualTo("ENJEU_REAFFECTATION");
        assertThat(reaffectation.getChampTitulaire()).isEqualTo("responsableId");
        assertThat(reaffectation.getFields()).singleElement()
                .satisfies(f -> assertThat(f.getFieldName()).isEqualTo("responsableId"));
        assertThat(action("ENJEU_REAFFECTATION", "REAFFECTER_L_ENJEU").getToStep().getCode()).isEqualTo("ENJEU_EVALUATION");
    }

    @Test
    @DisplayName("Un plan d'actions mène au traitement, qui passe seul à l'évaluation, puis se clôt ou se relance")
    void traitement() {
        assertThat(action("ENJEU_VALIDATION", "ENGAGER_LE_TRAITEMENT").getConditionRequise())
                .isEqualTo("ENJEU_TRAITEMENT_SANS_ARBITRAGE");
        assertThat(action("ENJEU_ARBITRAGE", "ENGAGER_LE_TRAITEMENT").getConditionRequise()).isEqualTo("ENJEU_A_TRAITER");
        WorkflowTransition realise = action("ENJEU_TRAITEMENT", "TRAITEMENT_REALISE");
        assertThat(realise.isAutomatique()).isTrue();
        assertThat(realise.getConditionRequise()).isEqualTo("ENJEU_ACTIONS_SOLDEES");
        assertThat(realise.getToStep().getCode()).isEqualTo("ENJEU_EFFICACITE");
        assertThat(action("ENJEU_CLOTURE", "CLOTURER_LE_TRAITEMENT").isTerminal()).isTrue();
        assertThat(action("ENJEU_CLOTURE", "CLOTURER_AVEC_JUSTIFICATION").getDecision()).isEqualTo(StepDecision.CLOTURE);
        assertThat(action("ENJEU_CLOTURE", "RELANCER_LE_TRAITEMENT").getToStep().getCode()).isEqualTo("ENJEU_TRAITEMENT");
    }
}
