package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.dto.NoteSaisie;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CalculPertinenceTest {

    private final CalculPertinence calcul = new CalculPertinence();

    @Test
    void scoreMaximumAvecToutesNotes4() {
        UUID idC1 = UUID.randomUUID();
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 50, false);
        CriterePertinence c2 = critere(idC2, "C2", 50, true);
        List<NoteSaisie> notes = List.of(
                new NoteSaisie(idC1, 4, null),
                new NoteSaisie(idC2, 4, null));
        // score = (50*(4-1)/3) + (50*(4-1)/3) = 50 + 50 = 100
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1, c2), notes);
        assertThat(r.score()).isEqualByComparingTo(BigDecimal.valueOf(100));
        assertThat(r.pertinenteDeDroit()).isTrue();
    }

    @Test
    void scoreAvecNotesMinimales() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100, false);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 1, null));
        // score = 100*(1-1)/3 = 0
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.score()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(r.pertinenteDeDroit()).isFalse();
    }

    @Test
    void pertinenteDeDroitSiCritereDeterminantNoteSuperieurOuEgal3() {
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c2 = critere(idC2, "C2", 25, true);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC2, 3, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c2), notes);
        assertThat(r.pertinenteDeDroit()).isTrue();
    }

    @Test
    void pasPertinenteDeDroitSiCritereDeterminantNoteInferieurA3() {
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c2 = critere(idC2, "C2", 25, true);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC2, 2, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c2), notes);
        assertThat(r.pertinenteDeDroit()).isFalse();
    }

    @Test
    void pasPertinenteDeDroitSiCritereNonDeterminant() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100, false);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 4, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.pertinenteDeDroit()).isFalse();
    }

    @Test
    void scorePlafonneA100() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100, false);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 4, null));
        // score = 100*(4-1)/3 = 100
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.score()).isLessThanOrEqualTo(BigDecimal.valueOf(100));
        assertThat(r.score()).isEqualByComparingTo(BigDecimal.valueOf(100));
    }

    @Test
    void critereInactifIgnore() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100, false);
        c1.setActif(false);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 4, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.score()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void scoreIntermediaire() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 60, false);
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c2 = critere(idC2, "C2", 40, false);
        List<NoteSaisie> notes = List.of(
                new NoteSaisie(idC1, 2, null),  // 60*(2-1)/3 = 20
                new NoteSaisie(idC2, 3, null));  // 40*(3-1)/3 = 26.67
        // total ≈ 46.67
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1, c2), notes);
        assertThat(r.score().doubleValue()).isGreaterThan(40).isLessThan(60);
    }

    private CriterePertinence critere(UUID id, String code, int poids, boolean determinant) {
        CriterePertinence c = new CriterePertinence();
        c.setId(id);
        c.setCode(code);
        c.setPoids(poids);
        c.setDeterminant(determinant);
        c.setActif(true);
        return c;
    }
}
