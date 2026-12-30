package com.qualiapproche.planification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** La saisie d'un périmètre d'analyse. */
@Schema(description = "Saisie d'un périmètre d'analyse (ISO 31000 §6.3.2).")
public record PerimetreSaisie(
        @Schema(description = "Libellé du périmètre (ex. « Cartographie opérationnelle 2026 »).")
        String libelle,
        @Schema(description = "Le niveau : une sous-catégorie de risques (liste : GET /api/v1/risques/categories?pour=RISQUE).")
        UUID niveauId,
        @Schema(description = "Responsable du périmètre : un utilisateur du processus (Keycloak).")
        String responsableId,
        String responsableNom,
        @Schema(description = "Ce que l'analyse couvre.")
        String inclusions,
        @Schema(description = "Ce que l'analyse ne couvre pas.")
        String exclusions,
        @Schema(description = "La période couverte (ex. « Exercice 2026 », « 2026-2030 »).")
        String periode) {
}
