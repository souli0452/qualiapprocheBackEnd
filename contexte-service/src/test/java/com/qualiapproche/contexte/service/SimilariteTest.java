package com.qualiapproche.contexte.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SimilariteTest {

    @Test
    @DisplayName("Casse, accents et ponctuation ne comptent pas ; deux sujets différents ne se ressemblent pas")
    void similarite() {
        assertThat(Similarite.entre("Dépendance à un prestataire", "DEPENDANCE A UN PRESTATAIRE.")).isEqualTo(1.0);
        assertThat(Similarite.entre("Dépendance à un prestataire informatique", "Dépendance à un seul prestataire informatique"))
                .isGreaterThan(Similarite.SEUIL);
        assertThat(Similarite.entre("Hausse des coûts de l'énergie", "Départ massif de personnel qualifié")).isLessThan(0.4);
        assertThat(Similarite.entre("", "Autre")).isZero();
    }

    @Test
    @DisplayName("Le doublon donné en exemple par la recette est signalé (TST-ENJ-03)")
    void exempleDeLaRecette() {
        assertThat(Similarite.entre("Dématérialisation des échanges avec l'administration fiscale",
                "Dématérialisation des factures fiscales")).isGreaterThanOrEqualTo(Similarite.SEUIL);
    }
}
