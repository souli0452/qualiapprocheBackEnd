package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CriterePertinenceSaisie(
        @NotBlank @Size(max = 10) String code,
        @NotBlank @Size(max = 200) String libelle,
        String aide,
        @Min(0) @Max(100) int poids,
        boolean determinant,
        boolean actif,
        int ordre) { }
