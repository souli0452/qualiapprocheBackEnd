package com.qualiapproche.planification.service;

import com.qualiapproche.planification.enumeration.FrequenceMesure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Le découpage d'un exercice en périodes de mesure (UC-22). */
class CalendrierDeMesureTest {

    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 12, 31);

    @Test
    @DisplayName("Mensuelle : douze périodes, nommées par leur mois, échéance = fin + délai")
    void mensuelle() {
        List<CalendrierDeMesure.Periode> periodes =
                CalendrierDeMesure.periodes(DEBUT, FIN, 2026, FrequenceMesure.MENSUELLE, 5, DEBUT);

        assertThat(periodes).hasSize(12);
        assertThat(periodes.get(1).libelle()).isEqualTo("Févr. 2026");
        assertThat(periodes.get(1).dateFin()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(periodes.get(9).libelle()).isEqualTo("Oct. 2026");
        assertThat(periodes.get(9).dateEcheance()).isEqualTo(LocalDate.of(2026, 11, 5));
    }

    @Test
    @DisplayName("Trimestrielle, mise en suivi en mai : seules les périodes qui finissent après sont attendues")
    void trimestrielle_mise_en_suivi_en_cours_d_annee() {
        List<CalendrierDeMesure.Periode> periodes = CalendrierDeMesure.periodes(DEBUT, FIN, 2026,
                FrequenceMesure.TRIMESTRIELLE, 0, LocalDate.of(2026, 5, 10));

        assertThat(periodes).extracting(CalendrierDeMesure.Periode::libelle).containsExactly("T2 2026", "T3 2026", "T4 2026");
        assertThat(periodes.get(0).dateDebut()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(periodes.get(0).dateFin()).isEqualTo(LocalDate.of(2026, 6, 30));
    }

    @Test
    @DisplayName("La dernière période s'arrête à la fin de l'exercice, même décalé")
    void la_derniere_periode_s_arrete_a_la_fin_de_l_exercice() {
        List<CalendrierDeMesure.Periode> periodes = CalendrierDeMesure.periodes(LocalDate.of(2026, 7, 1),
                LocalDate.of(2027, 4, 30), 2026, FrequenceMesure.SEMESTRIELLE, 10, null);

        assertThat(periodes).extracting(CalendrierDeMesure.Periode::libelle).containsExactly("S1 2026", "S2 2026");
        assertThat(periodes.get(1).dateFin()).isEqualTo(LocalDate.of(2027, 4, 30));
    }

    @Test
    @DisplayName("Annuelle : une seule période, l'exercice")
    void annuelle() {
        assertThat(CalendrierDeMesure.periodes(DEBUT, FIN, 2026, FrequenceMesure.ANNUELLE, 5, DEBUT))
                .singleElement().satisfies(p -> {
                    assertThat(p.libelle()).isEqualTo("Exercice 2026");
                    assertThat(p.dateFin()).isEqualTo(FIN);
                });
    }
}
