package com.qualiapproche.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** L'heure d'une tâche quand elle change sans redémarrage. */
class EcheanceQuotidienneTest {

    private static final String CRON = "0 15 6 * * *";
    private static final ZoneId UTC = ZoneOffset.UTC;

    private static Instant le(int jour, String heure) {
        return Instant.parse("2026-12-" + jour + "T" + heure + ":00Z");
    }

    @Test
    @DisplayName("Sans heure saisie, le cron de la configuration vaut, une fois par échéance")
    void cronParDefaut() {
        EcheanceQuotidienne echeance = new EcheanceQuotidienne(CRON, le(20, "06:00"));

        assertThat(echeance.estDue(null, UTC, le(20, "06:14"))).isFalse();
        assertThat(echeance.estDue(null, UTC, le(20, "06:15"))).isTrue();
        assertThat(echeance.estDue(null, UTC, le(20, "06:16"))).isFalse();
        assertThat(echeance.estDue(null, UTC, le(21, "06:15"))).isTrue();
    }

    @Test
    @DisplayName("L'heure saisie remplace le cron ; illisible, elle est ignorée")
    void heureSaisie() {
        EcheanceQuotidienne saisie = new EcheanceQuotidienne(CRON, le(20, "06:00"));
        assertThat(saisie.estDue("08:30", UTC, le(20, "06:20"))).isFalse();
        assertThat(saisie.estDue("08:30", UTC, le(20, "08:30"))).isTrue();

        EcheanceQuotidienne illisible = new EcheanceQuotidienne(CRON, le(20, "06:00"));
        assertThat(illisible.estDue("8h30", UTC, le(20, "06:20"))).isTrue();
    }

    @Test
    @DisplayName("Reculer l'heure après le passage du jour ne rejoue pas la tâche")
    void heureReculee_pasDeSecondPassage() {
        EcheanceQuotidienne echeance = new EcheanceQuotidienne(CRON, le(20, "06:00"));
        assertThat(echeance.estDue("06:15", UTC, le(20, "06:15"))).isTrue();

        assertThat(echeance.estDue("10:00", UTC, le(20, "10:00"))).isFalse();
        assertThat(echeance.estDue("10:00", UTC, le(21, "10:00"))).isTrue();
    }

    @Test
    @DisplayName("Un battement en retard ne fait pas manquer l'échéance, un démarrage tardif ne la rattrape pas")
    void retardEtDemarrage() {
        EcheanceQuotidienne enRetard = new EcheanceQuotidienne(CRON, le(20, "06:14"));
        assertThat(enRetard.estDue(null, UTC, le(20, "06:45"))).isTrue();

        EcheanceQuotidienne demarreeApres = new EcheanceQuotidienne(CRON, le(20, "06:30"));
        assertThat(demarreeApres.estDue(null, UTC, le(20, "06:31"))).isFalse();
    }

    @Test
    @DisplayName("L'heure se lit dans le fuseau donné")
    void fuseau() {
        EcheanceQuotidienne echeance = new EcheanceQuotidienne(CRON, le(20, "05:00"));

        // 06:15 à Paris, en hiver, est 05:15 en temps universel.
        assertThat(echeance.estDue("06:15", ZoneId.of("Europe/Paris"), le(20, "05:15"))).isTrue();
    }

    @Test
    @DisplayName("Un tiret coupe la tâche, un cron invalide est refusé dès la construction")
    void cronCoupeOuInvalide() {
        EcheanceQuotidienne coupee = new EcheanceQuotidienne("-", le(20, "06:00"));
        assertThat(coupee.estDue(null, UTC, le(21, "12:00"))).isFalse();

        Instant depart = le(20, "06:00");
        assertThatThrownBy(() -> new EcheanceQuotidienne("15 6 * * *", depart))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
