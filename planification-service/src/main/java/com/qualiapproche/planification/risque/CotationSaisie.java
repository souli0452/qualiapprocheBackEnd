package com.qualiapproche.planification.risque;

import io.swagger.v3.oas.annotations.media.Schema;

/** Une cotation : type, probabilité et gravité sur l'échelle des réglages. */
@Schema(description = "Cotation d'un risque.")
public record CotationSaisie(
        TypeCotation type,
        @Schema(example = "3") Integer probabilite,
        @Schema(example = "4") Integer gravite,
        String commentaire) {
}
