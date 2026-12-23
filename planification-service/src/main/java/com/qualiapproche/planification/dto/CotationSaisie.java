package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.TypeCotation;
import io.swagger.v3.oas.annotations.media.Schema;

/** Une cotation : type, probabilité et gravité sur les échelles des réglages, et maîtrise des moyens existants. */
@Schema(description = "Cotation d'un risque.")
public record CotationSaisie(
        TypeCotation type,
        @Schema(example = "3") Integer probabilite,
        @Schema(example = "4") Integer gravite,
        String commentaire,
        @Schema(description = "Rang du niveau de maîtrise ; exigé pour l'actuelle et la cible avec la règle "
                + "P × G × (1 − maîtrise), ignoré pour la brute.", example = "2")
        Integer maitrise) {

    public CotationSaisie(TypeCotation type, Integer probabilite, Integer gravite, String commentaire) {
        this(type, probabilite, gravite, commentaire, null);
    }
}
