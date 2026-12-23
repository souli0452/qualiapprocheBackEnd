package com.qualiapproche.planification.utils;

import com.qualiapproche.planification.client.ParametresClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La lecture des réglages : rare, et jamais bloquante. */
class ReglagesOrganisationTest {

    private static final Instant T0 = Instant.parse("2026-12-20T06:00:00Z");

    private final ParametresClient client = mock(ParametresClient.class);
    private final ReglagesOrganisation reglages = new ReglagesOrganisation(client);

    @Test
    @DisplayName("Les valeurs sont gardées cinq minutes, puis relues")
    void retention() {
        when(client.valeursPubliques()).thenReturn(Map.of("CLE", "a"), Map.of("CLE", "b"));

        assertThat(reglages.valeurs(T0)).containsEntry("CLE", "a");
        assertThat(reglages.valeurs(T0.plusSeconds(299))).containsEntry("CLE", "a");
        verify(client, times(1)).valeursPubliques();
        assertThat(reglages.valeurs(T0.plusSeconds(300))).containsEntry("CLE", "b");
    }

    @Test
    @DisplayName("Référentiel injoignable : les dernières valeurs connues restent, l'essai suivant vient une minute après")
    void referentielInjoignable() {
        when(client.valeursPubliques()).thenReturn(Map.of("CLE", "a"))
                .thenThrow(new IllegalStateException("connection refused"))
                .thenReturn(Map.of("CLE", "b"));

        reglages.valeurs(T0);
        assertThat(reglages.valeurs(T0.plusSeconds(300))).containsEntry("CLE", "a");
        assertThat(reglages.valeurs(T0.plusSeconds(360))).containsEntry("CLE", "b");
    }
}
