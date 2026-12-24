package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Le motif d'une annulation ; facultatif pour qui accorde une annulation déjà motivée. */
public record AnnulationSaisie(
        @Schema(description = "Obligatoire, sauf si l'annulation a déjà été demandée avec un motif.", maxLength = 2000)
        String motif) {
}
