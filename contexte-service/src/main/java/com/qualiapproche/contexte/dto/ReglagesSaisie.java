package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.TypeMethode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

public record ReglagesSaisie(
        @Schema(description = "Un réglage absent garde sa valeur.")
        TypeMethode methodeDefaut,
        @Schema(description = "En mois : 1, 3, 6, 12 ou 24.")
        Integer frequenceHaute,
        @Schema(description = "En mois : 1, 3, 6, 12 ou 24.")
        Integer frequenceMoyenne,
        @Schema(description = "En mois : 1, 3, 6, 12 ou 24.")
        Integer frequenceBasse,
        @Schema(description = "En mois : 1, 3, 6, 12 ou 24.")
        Integer frequenceNonPertinent,
        @Schema(description = "Un enjeu de priorité haute passe devant la direction.")
        Boolean arbitrageHaute,
        @Schema(description = "Un enjeu confidentiel passe devant la direction.")
        Boolean arbitrageConfidentiel,
        @Schema(description = "Un enjeu lié au climat passe devant la direction.")
        Boolean arbitrageClimat,
        @Schema(description = "En FCFA ; au-delà, le plan passe devant la direction.", minimum = "0")
        BigDecimal seuilBudgetArbitrage,
        @Schema(description = "À chacun, chaque matin, ce qui l'attend.")
        Boolean recapitulatifQuotidien) {
}
