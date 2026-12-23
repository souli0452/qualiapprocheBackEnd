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
 * Le circuit livré d'un risque : ses états sont les statuts du registre (planification-service),
 * et chaque aiguillage repose sur un fait que le module déclare.
 */
class CircuitRisqueParDefautTest {

    /** Les statuts que le registre sait recopier depuis l'état d'une étape. */
    private static final Set<String> STATUTS = Set.of("BROUILLON", "EN_ANALYSE", "A_VALIDER", "EN_TRAITEMENT",
            "EN_SUIVI", "A_REEVALUER", "A_CLOTURER");

    private final Workflow circuit = WorkflowDataInitializer.circuitRisqueParDefaut();

    private WorkflowStep etape(String code) {
        return circuit.getSteps().stream().filter(e -> code.equals(e.getCode())).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Huit étapes et la réaffectation, chacune à l'état d'un statut du registre")
    void etapes() {
        assertThat(circuit.getResourceType()).isEqualTo("RISQUE");
        assertThat(circuit.getSteps()).hasSize(9);
        assertThat(circuit.getSteps().get(0).getCode()).isEqualTo("RISQUE_IDENTIFICATION");
        assertThat(circuit.getSteps()).allSatisfy(e -> assertThat(STATUTS).contains(e.getEtatTraitement()));
    }

    @Test
    @DisplayName("À la validation, les trois voies qui approuvent sont gardées chacune par son fait")
    void aiguillage_de_la_validation() {
        List<WorkflowTransition> approuvent = etape("RISQUE_VALIDATION").getTransitions().stream()
                .filter(t -> t.getDecision() == StepDecision.APPROUVE).toList();

        assertThat(approuvent).extracting(WorkflowTransition::getConditionRequise).containsExactlyInAnyOrder(
                WorkflowDataInitializer.FAIT_RISQUE_VERS_TRAITEMENT,
                WorkflowDataInitializer.FAIT_RISQUE_VERS_ACCEPTATION,
                WorkflowDataInitializer.FAIT_RISQUE_VERS_ARBITRAGE);
        assertThat(approuvent).allSatisfy(t -> assertThat(t.getConditionLibelle()).isNotBlank());
    }

    @Test
    @DisplayName("Les issues terminales portent les codes que le registre interprète")
    void issues() {
        List<String> terminales = circuit.getSteps().stream().flatMap(e -> e.getTransitions().stream())
                .filter(WorkflowTransition::isTerminal).map(WorkflowTransition::getCode).distinct().toList();

        assertThat(terminales).containsExactlyInAnyOrder("ACCEPTER_LE_RISQUE", "REJETER_LE_RISQUE",
                "METTRE_SOUS_SURVEILLANCE", "CLORE_LE_RISQUE");
        assertThat(circuit.getSteps()).flatExtracting(WorkflowStep::getTransitions)
                .filteredOn(t -> !t.isTerminal())
                .allSatisfy(t -> assertThat(t.getToStep()).isNotNull());
    }

    @Test
    @DisplayName("Les permissions métier s'ajoutent aux rôles et désignations")
    void permissionsCumulatives() {
        assertThat(etape("RISQUE_ANALYSE").getTransitions())
                .extracting(WorkflowTransition::getRequiredPermission).containsOnly("RSK_ASSESS");
        assertThat(etape("RISQUE_ANALYSE").getTransitions())
                .extracting(WorkflowTransition::getRequiredRole).containsOnly("@TITULAIRE");
        assertThat(etape("RISQUE_TRAITEMENT").getTransitions())
                .extracting(WorkflowTransition::getRequiredPermission).containsOnly("RSK_TREAT");
        assertThat(etape("RISQUE_CLOTURE").getTransitions())
                .extracting(WorkflowTransition::getRequiredPermission).containsOnly("RSK_MANAGE");

        WorkflowTransition accepter = etape("RISQUE_VALIDATION").getTransitions().stream()
                .filter(t -> "ACCEPTER_LE_RISQUE".equals(t.getCode())).findFirst().orElseThrow();
        WorkflowTransition accepterHaut = etape("RISQUE_ARBITRAGE").getTransitions().stream()
                .filter(t -> "ACCEPTER_LE_RISQUE".equals(t.getCode())).findFirst().orElseThrow();
        assertThat(accepter.getRequiredPermission()).isEqualTo("RSK_ACCEPT");
        assertThat(accepterHaut.getRequiredPermission()).isEqualTo("RSK_ACCEPT_HIGH");
        assertThat(etape("RISQUE_VALIDATION").getTransitions().stream()
                .filter(t -> "VALIDER_LE_TRAITEMENT".equals(t.getCode())).findFirst().orElseThrow()
                .getRequiredPermission()).isEqualTo("RSK_VALIDATE");
    }

    @Test
    @DisplayName("Les étapes à délai par défaut désignent leur rôle d'escalade")
    void delaisParDefaut() {
        delai("RISQUE_ANALYSE", 10, true, "RESPONSABLE_QUALITE");
        delai("RISQUE_VALIDATION", 5, true, "RISK_MANAGER");
        delai("RISQUE_ARBITRAGE", 5, true, "RISK_MANAGER");
        delai("RISQUE_SUIVI", 30, false, "RISK_MANAGER");
        delai("RISQUE_REEVALUATION", 10, true, "RISK_MANAGER");
        delai("RISQUE_CLOTURE", 5, true, null);
        delai("RISQUE_IDENTIFICATION", null, false, null);
        delai("RISQUE_TRAITEMENT", null, false, null);
    }

    @Test
    @DisplayName("Le responsable refuse le risque : le responsable qualité en nomme un autre, qui reprend l'analyse")
    void refus_de_la_responsabilite() {
        WorkflowTransition refus = etape("RISQUE_ANALYSE").getTransitions().stream()
                .filter(t -> "REFUSER_LA_RESPONSABILITE".equals(t.getCode())).findFirst().orElseThrow();
        WorkflowStep reaffectation = refus.getToStep();

        assertThat(refus.getRequiredRole()).isEqualTo("@TITULAIRE");
        assertThat(reaffectation.getCode()).isEqualTo("RISQUE_REAFFECTATION");
        assertThat(reaffectation.getEtatTraitement()).isEqualTo("EN_ANALYSE");
        assertThat(reaffectation.getResponsableRole()).isEqualTo("RESPONSABLE_QUALITE");
        // Le champ nomme le titulaire : l'analyse s'ouvre à la personne désignée, et à elle seule.
        assertThat(reaffectation.getFields()).singleElement().satisfies(c -> {
            assertThat(c.getFieldName()).isEqualTo(reaffectation.getChampTitulaire()).isEqualTo("responsableId");
            assertThat(c.isRequired()).isTrue();
        });
        assertThat(reaffectation.getTransitions()).singleElement().satisfies(t -> {
            assertThat(t.getToStep().getCode()).isEqualTo("RISQUE_ANALYSE");
            assertThat(t.getRequiredPermission()).isEqualTo("RSK_VALIDATE");
        });
    }

    @Test
    @DisplayName("Seule la fin du traitement se franchit d'elle-même")
    void automatique() {
        assertThat(circuit.getSteps()).flatExtracting(WorkflowStep::getTransitions)
                .filteredOn(WorkflowTransition::isAutomatique)
                .extracting(WorkflowTransition::getCode).containsExactly("TRAITEMENT_REALISE");
    }

    private void delai(String code, Integer jours, boolean ouvres, String escalade) {
        assertThat(etape(code).getDelaiJours()).as(code).isEqualTo(jours);
        assertThat(etape(code).isDelaiOuvre()).as(code).isEqualTo(ouvres);
        assertThat(etape(code).getRoleEscalade()).as(code).isEqualTo(escalade);
    }

    @Test
    @DisplayName("Le traitement n'est réalisé que lorsque toutes les actions du risque sont soldées")
    void fin_du_traitement() {
        WorkflowTransition realise = etape("RISQUE_TRAITEMENT").getTransitions().stream()
                .filter(t -> "TRAITEMENT_REALISE".equals(t.getCode())).findFirst().orElseThrow();

        assertThat(realise.getConditionRequise()).isEqualTo(WorkflowDataInitializer.FAIT_RISQUE_PLANS_SOLDES);
        assertThat(realise.getConditionLibelle()).isNotBlank();
        assertThat(realise.getToStep().getCode()).isEqualTo("RISQUE_SUIVI");
    }
}
