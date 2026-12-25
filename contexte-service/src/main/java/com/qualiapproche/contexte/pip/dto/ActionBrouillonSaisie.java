package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.Priorite;
import com.qualiapproche.contexte.pip.enumeration.TypeActionPI;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ActionBrouillonSaisie(
        @NotNull UUID partieInteresseeId,
        UUID exigenceId,
        @NotNull TypeActionPI typeAction,
        @NotBlank @Size(max = 300) String libelle,
        String description,
        @NotNull UUID responsableId,
        LocalDate dateEcheance,
        @NotNull Priorite priorite,
        String observations) {
}
