package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.risque.NiveauCriticite;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Les réglages livrés : une matrice 5 × 5 où Élevé et Critique sortent de l'appétence (réponse n° 6). */
class ReglagesRisquesTest {

    private final ReglagesRisques livres = ReglagesRisques.parDefaut();

    @Test
    @DisplayName("Le niveau se lit sur les seuils : 1–4 Faible, 5–9 Modéré, 10–14 Élevé, 15–25 Critique")
    void niveaux() {
        assertThat(livres.niveau(4)).isEqualTo(NiveauCriticite.FAIBLE);
        assertThat(livres.niveau(5)).isEqualTo(NiveauCriticite.MODERE);
        assertThat(livres.niveau(9)).isEqualTo(NiveauCriticite.MODERE);
        assertThat(livres.niveau(10)).isEqualTo(NiveauCriticite.ELEVE);
        assertThat(livres.niveau(15)).isEqualTo(NiveauCriticite.CRITIQUE);
        assertThat(livres.niveau(25)).isEqualTo(NiveauCriticite.CRITIQUE);
    }

    @Test
    @DisplayName("Par défaut, exactement les niveaux Élevé et Critique dépassent l'appétence")
    void appetence() {
        for (int score = 1; score <= 25; score++) {
            NiveauCriticite niveau = livres.niveau(score);
            boolean attendu = niveau == NiveauCriticite.ELEVE || niveau == NiveauCriticite.CRITIQUE;
            assertThat(livres.horsAppetence(score)).as("score %d", score).isEqualTo(attendu);
        }
    }

    @Test
    @DisplayName("Les réglages livrés passent leur propre contrôle")
    void livres_valides() {
        ReglagesRisquesService.verifier(ReglagesRisquesDto.de(livres));
    }

    @Test
    @DisplayName("Des seuils qui ne croissent pas, ou qui sortent de la matrice, sont refusés")
    void seuils_refuses() {
        ReglagesRisquesDto inverses = new ReglagesRisquesDto(5, 10, 5, 15, 9, true, 30, 60, 90, 3, 6, 12, 12);
        ReglagesRisquesDto horsMatrice = new ReglagesRisquesDto(4, 5, 10, 20, 9, true, 30, 60, 90, 3, 6, 12, 12);
        ReglagesRisquesDto echelle = new ReglagesRisquesDto(11, 5, 10, 15, 9, true, 30, 60, 90, 3, 6, 12, 12);

        assertThatThrownBy(() -> ReglagesRisquesService.verifier(inverses)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(horsMatrice)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("16");
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(echelle)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("de 3 à 10");
    }
}
