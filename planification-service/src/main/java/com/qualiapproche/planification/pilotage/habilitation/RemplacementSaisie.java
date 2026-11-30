package com.qualiapproche.planification.pilotage.habilitation;

import io.swagger.v3.oas.annotations.media.Schema;

/** Remplacer le pilote d'un processus : le nouveau. */
@Schema(description = "Remplacement du pilote : l'ancien est clos et le nouveau nommé dans le même geste.")
public record RemplacementSaisie(
        @Schema(description = "Identifiant Keycloak du nouveau pilote.", requiredMode = Schema.RequiredMode.REQUIRED)
        String utilisateurId) {
}
