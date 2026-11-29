package com.qualiapproche.planification.pilotage.maitrise;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Le formulaire NC complété par le déclarant (UC-17, étapes 2 et 3). */
@Schema(description = "Déclaration d'une NC à partir de l'écart d'un indicateur.")
public record DeclarationNcSaisie(
        @Schema(description = "Origine (type) de NC du module Non-conformités.") UUID typeNonConformiteId,
        @Schema(description = "Gravité proposée ; le responsable qualité la confirme ou la modifie.") UUID niveauNonConformiteId,
        @Schema(description = "Description de l'écart, complétée par le déclarant ; obligatoire.") String description,
        @Schema(description = "L'alerte AL-01 d'où part la déclaration, s'il y en a une : elle est alors traitée.") UUID alerteId) {
}
