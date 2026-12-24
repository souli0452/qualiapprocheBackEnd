package com.qualiapproche.contexte.pip.parametrage;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.UUID;

public record ConfigurationPIPSaisie(
        @Min(0) @Max(100) int seuilPertinence,
        @Min(1) @Max(60) int periodiciteRevueMois,
        @Min(1) @Max(365) int delaiRelanceJours,
        UUID responsablePipId,
        String responsablePipNom,
        boolean activationsConflit,
        String observations) {}
