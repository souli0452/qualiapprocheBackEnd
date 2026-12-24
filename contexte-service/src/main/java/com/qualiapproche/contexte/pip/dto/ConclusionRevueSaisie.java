package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record ConclusionRevueSaisie(
        @NotBlank String conclusions,
        LocalDate dateProchainerRevue) {}
