package com.qualiapproche.planification.service;

import com.qualiapproche.planification.enumeration.Tendance;
import com.qualiapproche.planification.utils.CodesPilotage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.qualiapproche.planification.enumeration.SensPerformance.MAXIMISER;
import static com.qualiapproche.planification.enumeration.SensPerformance.MINIMISER;
import static org.assertj.core.api.Assertions.assertThat;

/** La série d'un indicateur et l'agrégation des statuts (chapitre 13 du diagramme de classes). */
class CalculDeLaPerformanceTest {

    private static List<BigDecimal> valeurs(String... v) {
        return java.util.Arrays.stream(v).map(BigDecimal::new).toList();
    }

    private static final Map<String, CalculDeLaPerformance.Niveau> NIVEAUX = CalculDeLaPerformance.NIVEAUX_PAR_DEFAUT;

    @Test
    @DisplayName("Tendance : stable sous 0,5 % de la cible, sinon hausse ou baisse ; dégradations lues selon le sens")
    void tendance_et_degradations() {
        List<CalculDeLaPerformance.Evaluation> serie = CalculDeLaPerformance.evaluerSerie(
                valeurs("97", "97.3", "96", "95.5", "94"), new BigDecimal("98"), new BigDecimal("95"), MAXIMISER,
                new BigDecimal("0.5"));

        assertThat(serie).extracting(CalculDeLaPerformance.Evaluation::tendance)
                .containsExactly(null, Tendance.STABLE, Tendance.BAISSE, Tendance.BAISSE, Tendance.BAISSE);
        assertThat(serie).extracting(CalculDeLaPerformance.Evaluation::degradationsConsecutives).containsExactly(0, 0, 1, 2, 3);
        assertThat(serie).extracting(CalculDeLaPerformance.Evaluation::periodesSousSeuil).containsExactly(0, 0, 0, 0, 1);
    }

    @Test
    @DisplayName("À minimiser, une baisse est une progression et remet les dégradations à zéro")
    void a_minimiser() {
        List<CalculDeLaPerformance.Evaluation> serie = CalculDeLaPerformance.evaluerSerie(
                valeurs("6", "7", "3"), new BigDecimal("2"), new BigDecimal("5"), MINIMISER, new BigDecimal("0.5"));

        assertThat(serie).extracting(CalculDeLaPerformance.Evaluation::degradationsConsecutives).containsExactly(0, 1, 0);
        assertThat(serie).extracting(CalculDeLaPerformance.Evaluation::periodesSousSeuil).containsExactly(1, 2, 0);
        assertThat(CalculDeLaPerformance.estUneProgression(Tendance.BAISSE, MINIMISER)).isTrue();
        assertThat(CalculDeLaPerformance.estUneProgression(Tendance.BAISSE, MAXIMISER)).isFalse();
    }

    @Test
    @DisplayName("Score : moyenne pondérée des points ; état : le pire statut ; non renseigné exclu et signalé")
    void agregation() {
        CalculDeLaPerformance.Agregat agregat = CalculDeLaPerformance.agreger(List.of(
                new CalculDeLaPerformance.Contribution(3, CodesPilotage.ATTEINT),
                new CalculDeLaPerformance.Contribution(1, CodesPilotage.VIGILANCE),
                new CalculDeLaPerformance.Contribution(2, CodesPilotage.NON_RENSEIGNE)), NIVEAUX);

        assertThat(agregat.score()).isEqualByComparingTo("87.5");
        assertThat(agregat.statut()).isEqualTo(CodesPilotage.VIGILANCE);
        assertThat(agregat.mesurePartielle()).isTrue();
        assertThat(agregat.nbMesures()).isEqualTo(2);
        assertThat(agregat.nbAttendus()).isEqualTo(3);
        assertThat(agregat.nbAtteints()).isEqualTo(1);
        assertThat(agregat.couverture()).isEqualByComparingTo("66.7");
    }

    @Test
    @DisplayName("L'indice n'est pas publié sous la couverture minimale")
    void couverture_minimale() {
        CalculDeLaPerformance.Agregat agregat = CalculDeLaPerformance.agreger(List.of(
                new CalculDeLaPerformance.Contribution(1, CodesPilotage.ATTEINT),
                new CalculDeLaPerformance.Contribution(1, CodesPilotage.NON_RENSEIGNE),
                new CalculDeLaPerformance.Contribution(1, CodesPilotage.NON_RENSEIGNE)), NIVEAUX);

        assertThat(agregat.indice(50)).isNull();
        assertThat(agregat.indice(30)).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Sans aucun indicateur mesuré : non renseigné, sans score")
    void rien_de_mesure() {
        CalculDeLaPerformance.Agregat agregat = CalculDeLaPerformance.agreger(List.of(), NIVEAUX);

        assertThat(agregat.statut()).isEqualTo(CodesPilotage.NON_RENSEIGNE);
        assertThat(agregat.score()).isNull();
        assertThat(agregat.indice(0)).isNull();
    }
}
