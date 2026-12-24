package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.qualiapproche.contexte.enumeration.TypeRevue;

/** @param type événementielle si rien n'est précisé ; la revue périodique et la réactivation ne se demandent pas ici */
public record OuvertureRevueSaisie(
        TypeRevue type,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 2000)
        String motif) {
}
