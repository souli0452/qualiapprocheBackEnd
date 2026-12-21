package com.qualiapproche.planification.risque.categorie;

import com.qualiapproche.planification.risque.ValeurDto;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Une catégorie, avec son chemin complet et le nombre de fiches qui la portent. */
@Schema(description = "Catégorie de risques et d'opportunités.")
public record CategorieDto(
        UUID id,
        String libelle,
        @Schema(example = "Fournisseurs › Sous-traitance") String chemin,
        String description,
        ValeurDto type,
        UUID parentId,
        @Schema(description = "1 pour une catégorie, 2 pour une sous-catégorie.") int niveau,
        int ordre,
        boolean active,
        @Schema(description = "Risques et opportunités qui la portent : une catégorie utilisée ne se supprime pas.")
        long utilisations,
        long version) {
}
