package com.qualiapproche.contexte.pip.registre;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ExigenceModificationSaisie(
        @NotBlank @Size(max = 300) String libelle,
        String description,
        LocalDate dateEcheance,
        Integer priorite,
        String observations) {}
