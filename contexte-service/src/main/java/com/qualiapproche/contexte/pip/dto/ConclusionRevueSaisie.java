package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.DecisionRevue;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ConclusionRevueSaisie(
        @NotBlank String conclusions,
        @NotNull DecisionRevue decision,
        LocalDate dateProchainerRevue,
        BigDecimal scoreNouveau,
        Pertinence pertinenceNouvelle) { }
