package com.qualiapproche.planification.pilotage.maitrise;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

/** Le formulaire NC pré-rempli depuis un écart (UC-17, étape 1). */
@Schema(description = "Proposition de NC : processus, origine, gravité proposée et description de l'écart.")
public record PropositionDeNcDto(
        UUID indicateurId,
        String indicateurCode,
        UUID processusId,
        String processusLibelle,
        @Schema(description = "La période en écart sur laquelle porte la déclaration.") String periodeLibelle,
        @Schema(description = "Description de l'écart : indicateur, cible, seuil, dernières valeurs.") String description,
        @Schema(description = "Les origines (types) de NC du module ; la proposée est « Revue de processus » si elle existe.")
        List<ChoixDto> types,
        UUID typePropose,
        List<ChoixDto> gravites,
        @Schema(description = "La gravité la plus haute (score), proposée au déclarant ; le responsable qualité la confirme.")
        UUID gravitePropose,
        @Schema(description = "Déjà déclarée pour cette période : la NC existante, à ouvrir plutôt qu'à redéclarer.")
        DeclarationNcDto dejaDeclaree) {
}
