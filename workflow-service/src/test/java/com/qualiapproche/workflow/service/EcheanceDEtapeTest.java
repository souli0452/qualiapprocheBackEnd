package com.qualiapproche.workflow.service;

import com.qualiapproche.workflow.model.WorkflowStep;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** L'échéance d'une étape, en jours ouvrés ou calendaires. */
class EcheanceDEtapeTest {

    private static final LocalDate JEUDI = LocalDate.of(2026, 1, 1);

    @Test
    @DisplayName("En jours ouvrés, le samedi et le dimanche ne comptent pas, dans les deux sens")
    void joursOuvres() {
        assertThat(EcheanceDEtape.decaler(JEUDI, 5, true)).isEqualTo(LocalDate.of(2026, 1, 8));
        assertThat(EcheanceDEtape.decaler(LocalDate.of(2026, 1, 5), -2, true)).isEqualTo(JEUDI);
        assertThat(EcheanceDEtape.decaler(LocalDate.of(2026, 1, 3), 1, true)).isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(EcheanceDEtape.decaler(JEUDI, 0, true)).isEqualTo(JEUDI);
    }

    @Test
    @DisplayName("En jours calendaires, tous comptent ; sans délai, pas d'échéance")
    void joursCalendaires() {
        assertThat(EcheanceDEtape.de(WorkflowStep.builder().delaiJours(5).build(), JEUDI)).isEqualTo(LocalDate.of(2026, 1, 6));
        assertThat(EcheanceDEtape.de(new WorkflowStep(), JEUDI)).isNull();
    }
}
