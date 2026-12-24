package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.StrategieReponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;

/** La saisie du plan de traitement ; elle le remplace en entier. */
public record PlanSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        StrategieReponse strategie,
        @Schema(description = "Trente caractères au moins pour « Surveiller seulement » ; exigée aussi si la stratégie est "
                + "inhabituelle pour la nature de l'enjeu.",
                maxLength = 2000)
        String justificationStrategie,
        @Schema(description = "Exigé dès que la stratégie appelle des actions.", maxLength = 500)
        String objectif,
        @Schema(description = "Exigé dès que la stratégie appelle des actions.", maxLength = 500)
        String critereEfficacite,
        BigDecimal valeurCible,
        @Schema(maxLength = 30, example = "%")
        String unite,
        @Schema(description = "Au plus tôt à la dernière vérification d'action. Exigée dès que la stratégie appelle des actions.")
        LocalDate dateEvaluationPrevue) {
}
