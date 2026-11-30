package com.qualiapproche.planification.pilotage.calcul;

import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.qualiapproche.planification.pilotage.indicateur.SensPerformance.MAXIMISER;
import static com.qualiapproche.planification.pilotage.indicateur.SensPerformance.MINIMISER;
import static org.assertj.core.api.Assertions.assertThat;

/** Écart, taux d'atteinte et statut (chapitre 13 du diagramme de classes). */
class RegleDeCalculTest {

    private static BigDecimal d(String valeur) {
        return new BigDecimal(valeur);
    }

    @Test
    @DisplayName("À maximiser : R / C, plafonné à 100 %")
    void taux_a_maximiser() {
        assertThat(RegleDeCalcul.tauxAtteinte(d("90"), d("98"), MAXIMISER)).isEqualByComparingTo("91.8");
        assertThat(RegleDeCalcul.tauxAtteinte(d("99.5"), d("98"), MAXIMISER)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("À minimiser : C / R ; zéro incident atteint toujours la cible")
    void taux_a_minimiser() {
        assertThat(RegleDeCalcul.tauxAtteinte(d("4"), d("2"), MINIMISER)).isEqualByComparingTo("50");
        assertThat(RegleDeCalcul.tauxAtteinte(d("0"), d("2"), MINIMISER)).isEqualByComparingTo("100");
        assertThat(RegleDeCalcul.tauxAtteinte(d("1"), d("2"), MINIMISER)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Une cible nulle à maximiser ne divise pas par zéro")
    void cible_nulle() {
        assertThat(RegleDeCalcul.tauxAtteinte(d("3"), d("0"), MAXIMISER)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Statut à maximiser : atteint dès la cible, vigilance jusqu'au seuil compris, non atteint au-delà")
    void statut_a_maximiser() {
        assertThat(RegleDeCalcul.statut(d("98"), d("98"), d("95"), MAXIMISER)).isEqualTo(CodesPilotage.ATTEINT);
        assertThat(RegleDeCalcul.statut(d("95"), d("98"), d("95"), MAXIMISER)).isEqualTo(CodesPilotage.VIGILANCE);
        assertThat(RegleDeCalcul.statut(d("94.9"), d("98"), d("95"), MAXIMISER)).isEqualTo(CodesPilotage.NON_ATTEINT);
    }

    @Test
    @DisplayName("Statut à minimiser : le sens s'inverse")
    void statut_a_minimiser() {
        assertThat(RegleDeCalcul.statut(d("1"), d("2"), d("5"), MINIMISER)).isEqualTo(CodesPilotage.ATTEINT);
        assertThat(RegleDeCalcul.statut(d("5"), d("2"), d("5"), MINIMISER)).isEqualTo(CodesPilotage.VIGILANCE);
        assertThat(RegleDeCalcul.statut(d("6"), d("2"), d("5"), MINIMISER)).isEqualTo(CodesPilotage.NON_ATTEINT);
        assertThat(RegleDeCalcul.ecart(d("6"), d("2"))).isEqualByComparingTo("4");
    }
}
