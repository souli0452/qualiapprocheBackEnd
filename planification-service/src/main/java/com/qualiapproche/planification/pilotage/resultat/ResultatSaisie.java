package com.qualiapproche.planification.pilotage.resultat;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Le formulaire de saisie d'un résultat (UC-12) ; la période vient du chemin. */
@Schema(description = "Saisie d'un résultat de mesure.")
public record ResultatSaisie(
        @Schema(description = "Valeur obtenue, dans l'unité de l'indicateur.", example = "97.4")
        BigDecimal valeur,
        @Schema(description = "Commentaire d'analyse.")
        String commentaire,
        @Schema(description = "Facteurs ayant influencé le résultat. Aucune analyse de causes ici : un écart se traite en NC.")
        String facteursContribution) {
}
