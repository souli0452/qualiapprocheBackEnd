package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

/** Les totaux ne se saisissent pas : la synthèse les relève dans le registre. */
public record SyntheseRDPISaisie(
        @Min(2020) int annee,
        @Min(1) int cycle,
        @NotNull LocalDate dateRDPI,
        UUID redacteurId,
        String pointsPositifs,
        String pointsVigilance,
        String decisions,
        String prochainRevueObjectifs,
        LocalDate prochaineRevuePrevue) {
}
