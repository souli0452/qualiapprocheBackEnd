package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.dto.NoteSaisie;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CalculPertinenceTest {

    private final CalculPertinence calcul = new CalculPertinence();

    @Test
    void scoreMaximumAvecToutesNotes5() {
        UUID idC1 = UUID.randomUUID();
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 50);
        CriterePertinence c2 = critere(idC2, "C2", 50);
        List<NoteSaisie> notes = List.of(
                new NoteSaisie(idC1, 5, null),
                new NoteSaisie(idC2, 5, null));
        // score = (5*50 + 5*50) / 5 = 500/5 = 100
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1, c2), notes);
        assertThat(r.score()).isEqualTo(100);
        assertThat(r.pertinenteDeDroit()).isTrue();
    }

    @Test
    void scoreAvecNotesMinimales() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 1, null));
        // score = (1*100) / 5 = 20
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.score()).isEqualTo(20);
        assertThat(r.pertinenteDeDroit()).isFalse();
    }

    @Test
    void pertinenteDeDroitSiC2NoteSuperieurOuEgal3() {
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c2 = critere(idC2, "C2", 25);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC2, 3, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c2), notes);
        assertThat(r.pertinenteDeDroit()).isTrue();
    }

    @Test
    void pasPertinenteDeDroitSiC2NoteInferieurA3() {
        UUID idC2 = UUID.randomUUID();
        CriterePertinence c2 = critere(idC2, "C2", 25);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC2, 2, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c2), notes);
        assertThat(r.pertinenteDeDroit()).isFalse();
    }

    @Test
    void scorePlafonneA100() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 5, null));
        // score = 5*100/5 = 100 → déjà 100, pas de dépassement
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.score()).isLessThanOrEqualTo(100);
        assertThat(r.score()).isEqualTo(100);
    }

    @Test
    void critereInactifIgnore() {
        UUID idC1 = UUID.randomUUID();
        CriterePertinence c1 = critere(idC1, "C1", 100);
        c1.setActif(false);
        List<NoteSaisie> notes = List.of(new NoteSaisie(idC1, 5, null));
        CalculPertinence.ResultatCalcul r = calcul.calculer(List.of(c1), notes);
        assertThat(r.score()).isEqualTo(0);
    }

    private CriterePertinence critere(UUID id, String code, int poids) {
        CriterePertinence c = new CriterePertinence();
        c.setId(id);
        c.setCode(code);
        c.setPoids(poids);
        c.setActif(true);
        return c;
    }
}
