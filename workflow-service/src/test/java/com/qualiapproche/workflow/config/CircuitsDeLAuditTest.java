package com.qualiapproche.workflow.config;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.workflow.model.StepDecision;
import com.qualiapproche.workflow.model.TypeRessource;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Les trois circuits du module Audit : programme, modification du programme, rapport. */
class CircuitsDeLAuditTest {

    private static final List<Workflow> CIRCUITS = List.of(WorkflowDataInitializer.circuitProgrammeAuditParDefaut(),
            WorkflowDataInitializer.circuitModificationProgrammeParDefaut(), WorkflowDataInitializer.circuitRapportAuditParDefaut());

    @Test
    @DisplayName("Chaque famille est reconnue, et ses décisions reviennent à evaluation-service")
    void familles() {
        assertThat(CIRCUITS).allSatisfy(c -> {
            assertThat(TypeRessource.normaliser(c.getResourceType())).isEqualTo(c.getResourceType());
            assertThat(AdressesMessagerie.rappelsPour(c.getResourceType())).isEqualTo(AdressesMessagerie.RAPPELS_EVALUATION);
            assertThat(c.estLeCircuitParDefaut()).isTrue();
        });
    }

    @Test
    @DisplayName("Le rapport se vérifie d'abord, puis s'approuve ; la vérification ne suffit pas à le diffuser")
    void rapportOrdonne() {
        List<WorkflowStep> etapes = CIRCUITS.get(2).getSteps();
        assertThat(etapes).extracting(WorkflowStep::getResponsableRole).containsExactly("RESPONSABLE_QUALITE", "DIRECTION");
        WorkflowTransition verifier = etapes.get(0).getTransitions().get(0);
        assertThat(verifier.getToStep()).isSameAs(etapes.get(1));
        assertThat(verifier.isTerminal()).isFalse();
    }

    @Test
    @DisplayName("Tout renvoi termine le circuit et prévient qui a soumis le dossier")
    void renvoi() {
        assertThat(CIRCUITS.stream().flatMap(c -> c.getSteps().stream()).flatMap(e -> e.getTransitions().stream())
                .filter(t -> t.getDecision() == StepDecision.REJETE)).hasSize(4).allSatisfy(t -> {
                    assertThat(t.isTerminal()).isTrue();
                    assertThat(t.getDestinataireCourriel()).isEqualTo("@CREATEUR");
                });
    }
}
