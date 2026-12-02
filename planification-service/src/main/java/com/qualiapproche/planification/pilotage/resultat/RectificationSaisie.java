package com.qualiapproche.planification.pilotage.resultat;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** La demande de rectification d'un résultat validé : la nouvelle valeur et ce qui la justifie. */
public record RectificationSaisie(
        @Schema(description = "La valeur corrigée, dans l'unité de l'indicateur.", example = "96.8")
        BigDecimal valeur,
        @Schema(description = "Pourquoi la valeur validée est fausse. Obligatoire.")
        String motif,
        @Schema(description = "Commentaire d'analyse de la nouvelle valeur.")
        String commentaire,
        @Schema(description = "Facteurs ayant influencé le résultat.")
        String facteursContribution) {
}
