package com.qualiapproche.planification.pilotage.resultat;

import io.swagger.v3.oas.annotations.media.Schema;

/** La décision du pilote sur un résultat soumis (UC-14). */
@Schema(description = "Commentaire de la décision ; obligatoire pour un rejet : c'en est le motif.")
public record DecisionSaisie(String commentaire) {
}
