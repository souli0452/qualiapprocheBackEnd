package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.MethodeEvaluation;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatPropose;
import com.qualiapproche.contexte.enumeration.Tendance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CotationTest {

    private final MethodeEvaluation methode = Fiches.cotation();

    @ParameterizedTest(name = "{0},{1},{2},{3},{4} → {5} {6}")
    @DisplayName("Les scores du cahier de recette (TST-ENJ-10 à 12)")
    @CsvSource({"3,3,2,4,3,75.00,PERTINENT,HAUTE", "0,1,0,0,1,8.75,NON_PERTINENT,BASSE", "3,3,2,3,4,72.50,PERTINENT,MOYENNE",
            "3,2,2,1,1,48.75,A_EXAMINER,MOYENNE", "4,4,4,4,4,100.00,PERTINENT,HAUTE", "0,0,0,0,0,0.00,NON_PERTINENT,BASSE"})
    void scores(int c1, int c2, int c3, int c4, int c5, BigDecimal attendu, ResultatPropose resultat, Priorite priorite) {
        BigDecimal score = Cotation.score(Cotation.noter(methode, Fiches.notes(c1, c2, c3, c4, c5)));

        assertThat(score).isEqualTo(attendu);
        assertThat(Cotation.resultat(methode, score)).isEqualTo(resultat);
        assertThat(Cotation.priorite(methode, score, NiveauPertinence.PERTINENT, Tendance.STABLE)).isEqualTo(priorite);
    }

    @Test
    @DisplayName("À la hausse, un enjeu dont le score est pertinent devient prioritaire ; à examiner, non")
    void tendance() {
        assertThat(Cotation.priorite(methode, new BigDecimal("60"), NiveauPertinence.PERTINENT, Tendance.EN_HAUSSE))
                .isEqualTo(Priorite.HAUTE);
        assertThat(Cotation.priorite(methode, new BigDecimal("59.99"), NiveauPertinence.PERTINENT, Tendance.EN_HAUSSE))
                .isEqualTo(Priorite.MOYENNE);
        assertThat(Cotation.priorite(methode, new BigDecimal("90"), NiveauPertinence.NON_PERTINENT, Tendance.EN_HAUSSE)).isNull();
    }

    @Test
    @DisplayName("Un critère oublié, inconnu ou hors de l'échelle est refusé")
    void notesInvalides() {
        assertThatThrownBy(() -> Cotation.noter(methode, Fiches.notes(3, 3, 2, 4))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> Cotation.noter(methode, Fiches.notes(3, 3, 2, 4, 5))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> Cotation.noter(methode, Fiches.notes(3, 3, 2, 4, 3, 1))).hasMessageContaining("C6");
    }

    @Test
    @DisplayName("« À examiner » laisse la décision libre ; ailleurs, la contredire est un écart")
    void ecart() {
        assertThat(Cotation.ecart(ResultatPropose.A_EXAMINER, NiveauPertinence.PERTINENT)).isFalse();
        assertThat(Cotation.ecart(ResultatPropose.PERTINENT, NiveauPertinence.PERTINENT)).isFalse();
        assertThat(Cotation.ecart(ResultatPropose.PERTINENT, NiveauPertinence.NON_PERTINENT)).isTrue();
        assertThat(Cotation.ecart(ResultatPropose.NON_PERTINENT, NiveauPertinence.PERTINENT)).isTrue();
    }
}
