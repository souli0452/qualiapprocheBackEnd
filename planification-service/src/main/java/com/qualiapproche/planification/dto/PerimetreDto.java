package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.Perimetre;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Le périmètre d'analyse d'un risque (ISO 31000 §6.3.2). */
@Schema(description = "Périmètre d'analyse : cadrage du risque — niveau, période, responsable, inclusions et exclusions.")
public record PerimetreDto(
        UUID id,
        String libelle,
        @Schema(description = "Le niveau du périmètre : la sous-catégorie de risques choisie.")
        UUID niveauId,
        String niveauLibelle,
        @Schema(description = "Responsable du périmètre : un utilisateur du processus (Keycloak).")
        String responsableId,
        String responsableNom,
        @Schema(description = "Ce que l'analyse couvre.")
        String inclusions,
        @Schema(description = "Ce que l'analyse ne couvre pas.")
        String exclusions,
        @Schema(description = "La période couverte, libelle (ex. « Exercice 2026 », « 2026-2030 »).")
        String periode,
        boolean actif,
        long version) {

    public static PerimetreDto de(Perimetre p) {
        return new PerimetreDto(p.getId(), p.getLibelle(),
                p.getNiveau() == null ? null : p.getNiveau().getId(),
                p.getNiveau() == null ? null : p.getNiveau().getLibelle(),
                p.getResponsableId(), p.getResponsableNom(), p.getInclusions(), p.getExclusions(),
                p.getPeriode(), p.isActif(), p.getVersion());
    }
}
