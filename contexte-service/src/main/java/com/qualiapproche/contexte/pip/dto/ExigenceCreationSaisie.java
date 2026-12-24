package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.NatureExigence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ExigenceCreationSaisie(
        @NotNull UUID partieInteresseeId,
        @NotBlank @Size(max = 300) String libelle,
        String description,
        @NotNull NatureExigence nature,
        LocalDate dateEcheance,
        Integer priorite,
        String observations) {}
