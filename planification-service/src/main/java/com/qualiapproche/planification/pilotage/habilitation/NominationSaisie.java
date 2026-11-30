package com.qualiapproche.planification.pilotage.habilitation;

import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Nommer une personne sur un processus. L'habilitation prend effet le jour même. */
@Schema(description = "Nomination : qui, sur quel processus, à quel titre.")
public record NominationSaisie(
        @Schema(description = "Identifiant Keycloak de la personne (liste des utilisateurs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String utilisateurId,
        @Schema(description = "Le processus.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID structureId,
        @Schema(description = "PILOTE ou COPILOTE.", requiredMode = Schema.RequiredMode.REQUIRED)
        RoleSurLeProcessus role) {
}
