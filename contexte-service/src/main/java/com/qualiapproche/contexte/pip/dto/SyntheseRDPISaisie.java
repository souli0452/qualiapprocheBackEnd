package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record SyntheseRDPISaisie(
        @Min(2020) int annee,
        @Min(1) int cycle,
        @NotNull LocalDate dateRDPI,
        UUID redacteurId,
        int totalPartiesActives,
        int totalPertinentes,
        int totalAExaminer,
        int totalNonPertinentes,
        int totalExigencesRetenues,
        int totalExigencesTraitees,
        int exigencesEnRetard,
        int relevesPeriode,
        String pointsPositifs,
        String pointsVigilance,
        String decisions,
        String prochainRevueObjectifs,
        LocalDate prochaineRevuePrevue) {
}
