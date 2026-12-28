package com.qualiapproche.workflow.config;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.workflow.model.Workflow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Les trois circuits des parties intéressées : qualification, revue périodique, conflit. */
class CircuitsDesPartiesInteresseesTest {

    private static final List<Workflow> CIRCUITS = List.of(WorkflowDataInitializer.circuitQualificationPI(),
            WorkflowDataInitializer.circuitRevuePeriodique(), WorkflowDataInitializer.circuitArbitrageConflit());

    /** Sans étape suivante ni marque terminale, le moteur ignore la décision : le dossier n'en sort jamais. */
    @Test
    @DisplayName("Une décision sans étape suivante est terminale, et chaque circuit en a une")
    void chaqueCircuitSAcheve() {
        assertThat(CIRCUITS).allSatisfy(c -> assertThat(c.getSteps().stream().flatMap(e -> e.getTransitions().stream())
                .filter(t -> t.getToStep() == null)).isNotEmpty().allMatch(t -> t.isTerminal()));
        assertThat(CIRCUITS.stream().flatMap(c -> c.getSteps().stream()).flatMap(e -> e.getTransitions().stream())
                .filter(t -> t.getToStep() != null)).noneMatch(t -> t.isTerminal());
    }

    @Test
    @DisplayName("Leurs décisions reviennent à contexte-service")
    void rappels() {
        assertThat(CIRCUITS).allSatisfy(c ->
                assertThat(AdressesMessagerie.rappelsPour(c.getResourceType())).isEqualTo(AdressesMessagerie.RAPPELS_CONTEXTE));
    }
}
