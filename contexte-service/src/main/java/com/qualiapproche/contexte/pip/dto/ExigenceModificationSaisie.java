package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.PrioriteExigence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ExigenceModificationSaisie(
        @NotBlank @Size(max = 300) String libelle,
        String description,
        LocalDate dateEcheance,
        // Absents, la priorité et le responsable en place sont conservés.
        PrioriteExigence priorite,
        String observations,
        UUID responsableExigenceId) { }
