package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.UUID;

public record ConfigurationPIPSaisie(
        @Min(0) @Max(100) int seuilPertinente,
        @Min(0) @Max(100) int seuilAReexaminer,
        @Min(1) @Max(60) int freqHauteMois,
        @Min(1) @Max(60) int freqStandardMois,
        @Min(1) @Max(120) int freqNonPertinenteMois,
        @Min(1) @Max(365) int delaiRelanceJours,
        UUID responsablePipId,
        String responsablePipNom,
        boolean activationsConflit,
        Long seuilBudget,
        String observations) { }
