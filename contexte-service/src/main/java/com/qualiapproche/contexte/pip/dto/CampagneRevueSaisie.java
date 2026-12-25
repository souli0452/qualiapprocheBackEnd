package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record CampagneRevueSaisie(
        @Min(2020) int annee,
        @Min(1) int cycle,
        @NotNull LocalDate dateDebut,
        LocalDate dateFin,
        @NotNull UUID responsableId,
        String partiesIds,
        String observations) {
}
