package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

/**
 * Le formulaire de la fiche risque. Au brouillon, seuls l'intitulé et le processus sont exigés ;
 * le reste l'est à la soumission (réponse n° 16), que la fiche annonce dans {@code manquants}.
 */
@Schema(description = "Saisie d'une fiche risque ; la référence et le statut sont attribués.")
public record RisqueSaisie(
        @Schema(description = "5 caractères au moins.", example = "Rupture d'approvisionnement en réactifs")
        String intitule,
        @Schema(description = "Ce qui peut arriver.")
        String evenementRedoute,
        @Schema(description = "Processus : une structure SERVICE du référentiel. Ne change plus après le brouillon.")
        UUID processusId,
        @Schema(description = "Catégorie paramétrée, qui classe les risques (liste : GET /api/v1/risques/categories?pour=RISQUE).")
        UUID categorieId,
        SourceIdentification source,
        @Schema(description = "Responsable du risque : identifiant Keycloak.")
        String responsableId,
        String responsableNom,
        @Schema(description = "Pilote du processus ; vide à la création, le pilote nommé est proposé.")
        String piloteId,
        String piloteNom,
        String activite,
        @Schema(description = "Périmètre d'analyse du risque (liste : GET /api/v1/risques/perimetres?actives=true).")
        UUID perimetreId,
        String objectifsImpactes,
        List<String> causes,
        List<String> consequences,
        @Schema(description = "Option proposée à l'analyse.")
        OptionTraitement optionTraitement,
        @Schema(description = "Obligatoire pour accepter le risque.")
        String justificationTraitement) {
}
