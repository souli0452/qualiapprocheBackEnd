package com.qualiapproche.contexte.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record PlanPriseEnCompteSaisie(
        @NotNull UUID exigenceId,
        @NotBlank @Size(max = 300) String action,
        String detail,
        UUID responsableId,
        @Size(max = 200) String responsableNom,
        @NotNull LocalDate dateEcheance,
        String observations) { }
