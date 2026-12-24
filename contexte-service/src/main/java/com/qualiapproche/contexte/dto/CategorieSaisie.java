package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.TypeApplicable;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record CategorieSaisie(
        @Schema(description = "Mis en majuscules.", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 20)
        String code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100)
        String libelle,
        @Schema(description = "Le type d'enjeu que la catégorie admet.")
        TypeApplicable typeApplicable,
        @Schema(description = "Pour une sous-catégorie, sa catégorie.")
        UUID parentId,
        Boolean actif,
        @Schema(description = "Rang dans les listes.")
        Integer ordre) {
}
