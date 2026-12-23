package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.TypeCategorie;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Une catégorie, créée ou modifiée par l'administrateur. */
@Schema(description = "Catégorie de risques et d'opportunités.")
public record CategorieSaisie(
        @Schema(example = "Fournisseurs et sous-traitance") String libelle,
        String description,
        @Schema(description = "RISQUE, OPPORTUNITE ou LES_DEUX.") TypeCategorie type,
        @Schema(description = "Vide : catégorie de premier niveau ; sinon, la catégorie parente.") UUID parentId,
        @Schema(description = "Rang d'affichage ; vide, à la suite.") Integer ordre,
        @Schema(description = "Faux : retirée des listes de choix, gardée par les fiches qui la portent.") Boolean active) {
}
