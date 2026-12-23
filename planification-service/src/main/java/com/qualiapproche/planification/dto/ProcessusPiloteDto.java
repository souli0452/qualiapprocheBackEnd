package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Un processus du sélecteur de l'espace de pilotage. */
@Schema(description = "Processus que l'utilisateur peut ouvrir dans l'espace de pilotage, et à quel titre.")
public record ProcessusPiloteDto(
        @Schema(description = "Identifiant de la structure du référentiel.")
        UUID id,
        @Schema(description = "Sigle du processus.", example = "GSI")
        String libelleCourt,
        @Schema(description = "Intitulé du processus.", example = "Gestion des systèmes d'information")
        String libelleLong,
        @Schema(description = "Catégorie : pilotage, réalisation, support.", example = "Support")
        String typeProcessusLibelle,
        @Schema(description = "À quel titre l'utilisateur l'ouvre.")
        RoleSurLeProcessus monRole) {
}
