package com.qualiapproche.planification.pilotage.tableaudebord;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.pilotage.calcul.TypeFenetre;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.reglages.ReglagesPilotage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La jauge de l'indice et la fenêtre affichée par défaut. */
class TableauDeBordServiceTest {

    @Test
    @DisplayName("La jauge suit les seuils des réglages : vert dès 75, orange dès 50, rouge en dessous")
    void couleur_de_la_jauge() {
        ReglagesPilotage r = ReglagesPilotage.parDefaut();

        assertThat(TableauDeBordService.couleur(new BigDecimal("75"), r)).isEqualTo("VERT");
        assertThat(TableauDeBordService.couleur(new BigDecimal("74.9"), r)).isEqualTo("ORANGE");
        assertThat(TableauDeBordService.couleur(new BigDecimal("49.9"), r)).isEqualTo("ROUGE");
        assertThat(TableauDeBordService.couleur(null, r)).isNull();
    }

    @Test
    @DisplayName("Par défaut : le dernier mois terminé ; une clé inconnue est refusée")
    void fenetre_par_defaut() {
        int annee = LocalDate.now().getYear() - 1;
        Exercice passe = Exercice.builder().annee(annee).dateDebut(LocalDate.of(annee, 1, 1))
                .dateFin(LocalDate.of(annee, 12, 31)).build();

        assertThat(TableauDeBordService.fenetre(passe, null)).satisfies(f -> {
            assertThat(f.type()).isEqualTo(TypeFenetre.MOIS);
            assertThat(f.debut()).isEqualTo(LocalDate.of(annee, 12, 1));
        });
        assertThat(TableauDeBordService.fenetre(passe, "TRIMESTRE:" + annee + "-04-01").libelle()).isEqualTo("T2 " + annee);
        assertThatThrownBy(() -> TableauDeBordService.fenetre(passe, "MOIS:1999-01-01")).isInstanceOf(BusinessException.class);
    }
}
