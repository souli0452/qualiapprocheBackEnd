package com.qualiapproche.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Ce que l'écran accepte pour les réglages des tâches planifiées, et ce que les services en lisent. */
class FormatsDesReglagesTest {

    @ParameterizedTest
    @CsvSource({
            "RISQUES_DELAIS_HEURE, 24:00", "RISQUES_REVUES_HEURE, 6:15", "RISQUES_MESURES_HEURE, 0 15 6 * * *",
            "OPPORTUNITES_REEXAMENS_HEURE, matin", "REMONTEES_HORS_DELAI_HEURE, 06:60", "WORKFLOW_RELANCES_HEURE, 06h15",
            "WORKFLOW_RELANCES_ACTIF, peut-être", "WORKFLOW_RELANCES_FUSEAU, Ouaga",
            "WORKFLOW_RELANCE_R1_JOURS, -1", "WORKFLOW_RELANCE_R2_JOURS, 366", "WORKFLOW_ESCALADE_JOURS, deux"})
    @DisplayName("Chaque réglage refuse une valeur que les services ne sauraient pas lire")
    void valeurIllisible_refusee(String cle, String valeur) {
        assertThat(FormatsDesReglages.anomalie(cle, valeur)).isPresent();
    }

    @ParameterizedTest
    @CsvSource({
            "RISQUES_DELAIS_HEURE, 06:15", "WORKFLOW_RELANCES_HEURE, 23:59", "WORKFLOW_RELANCES_ACTIF, NON",
            "WORKFLOW_RELANCES_FUSEAU, Africa/Ouagadougou", "WORKFLOW_RELANCE_R1_JOURS, 0", "WORKFLOW_ESCALADE_JOURS, 365",
            "RISQUES_DELAIS_HEURE, ''", "CONTACT_EMAIL, n'importe quoi"})
    @DisplayName("Une valeur lisible, vide, ou d'une autre clé, passe")
    void valeurLisible_admise(String cle, String valeur) {
        assertThat(FormatsDesReglages.anomalie(cle, valeur)).isEmpty();
    }

    @Test
    @DisplayName("Les valeurs se lisent espaces retirés, et une absence rend du vide")
    void lecture() {
        assertThat(FormatsDesReglages.heure(" 06:15 ")).contains(LocalTime.of(6, 15));
        assertThat(FormatsDesReglages.ouiOuNon("Oui")).contains(true);
        assertThat(FormatsDesReglages.ouiOuNon("false")).contains(false);
        assertThat(FormatsDesReglages.jours("3")).contains(3);
        assertThat(FormatsDesReglages.heure(null)).isEmpty();
        assertThat(FormatsDesReglages.fuseau(null)).isEmpty();
        assertThat(FormatsDesReglages.ouiOuNon(" ")).isEmpty();
    }
}
