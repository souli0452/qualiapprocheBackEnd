package com.qualiapproche.planification.pilotage.resultat;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Ce que vaudrait la valeur saisie : l'aperçu affiché dès la saisie (UC-12, étape 4). */
@Schema(description = "Écart, taux d'atteinte et statut que donne la valeur, d'après la cible et le seuil critique.")
public record ApercuDto(BigDecimal ecart, BigDecimal tauxAtteinte,
                        @Schema(description = "ATTEINT, VIGILANCE ou NON_ATTEINT.") String statut) {
}
