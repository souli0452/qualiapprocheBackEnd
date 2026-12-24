package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/** @param periodeDebut depuis la synthèse précédente si rien n'est précisé, ou douze mois s'il n'y en a pas */
public record SyntheseSaisie(
        LocalDate periodeDebut,
        @Schema(description = "Aujourd'hui si elle est absente ; jamais dans l'avenir.")
        LocalDate periodeFin,
        @Schema(maxLength = 4000)
        String commentaire) {
}
