package com.qualiapproche.common.plan;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AbstractActionDeTraitementTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);

    private static class Action extends AbstractActionDeTraitement {
    }

    private static Action action(StatutAction statut) {
        Action a = new Action();
        a.setStatut(statut);
        a.setDateEcheance(JOUR.minusDays(1));
        return a;
    }

    @Test
    @DisplayName("Une action va de la réalisation à la solde en gardant sa date et son constat")
    void parcours() {
        Action a = action(StatutAction.A_REALISER);

        assertThat(a.suivre("DECLARER_L_ACTION_REALISEE", "REALISATION_A_VERIFIER", null, JOUR)).isTrue();
        assertThat(a.getDateRealisation()).isEqualTo(JOUR);
        assertThat(a.enRetard(JOUR.plusDays(9))).isFalse();
        a.suivre("CONFIRMER_LA_REALISATION", "EFFICACITE_A_MESURER", null, JOUR);
        a.suivre(AbstractActionDeTraitement.SOLDER, "TERMINE", " 98 % atteints ", JOUR);

        assertThat(a.getStatut()).isEqualTo(StatutAction.SOLDEE);
        assertThat(a.getConstatEfficacite()).isEqualTo("98 % atteints");
    }

    @Test
    @DisplayName("À reprendre, elle n'est plus réalisée et redevient en retard")
    void reprise() {
        Action a = action(StatutAction.EFFICACITE_A_MESURER);
        a.setDateRealisation(JOUR);

        a.suivre("EFFICACITE_NON_ATTEINTE", "A_REALISER", null, JOUR);

        assertThat(a.getDateRealisation()).isNull();
        assertThat(a.enRetard(JOUR)).isTrue();
    }

    @Test
    @DisplayName("Un brouillon, une action terminée ou un état inconnu ne bougent pas")
    void inchangee() {
        assertThat(action(StatutAction.BROUILLON).suivre("X", "A_REALISER", null, JOUR)).isFalse();
        assertThat(action(StatutAction.ANNULEE).suivre("X", "A_REALISER", null, JOUR)).isFalse();
        assertThat(action(StatutAction.A_REALISER).suivre("X", "INCONNU", null, JOUR)).isFalse();
        assertThat(action(StatutAction.BROUILLON).enRetard(JOUR)).isFalse();
    }
}
