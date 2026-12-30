package com.qualiapproche.planification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** La fiche risque. */
@Schema(description = "Fiche d'un risque du registre.")
public record RisqueDto(
        UUID id,
        @Schema(example = "R-2026-001")
        String reference,
        String intitule,
        String evenementRedoute,
        UUID processusId,
        String processusLibelle,
        UUID categorieId,
        @Schema(description = "Chemin de la catégorie, « Catégorie › Sous-catégorie ».")
        String categorie,
        ValeurDto source,
        String responsableId,
        String responsableNom,
        String piloteId,
        String piloteNom,
        String activite,
        @Schema(description = "Périmètre d'analyse rattaché au risque.")
        PerimetreDto perimetre,
        String objectifsImpactes,
        List<String> causes,
        List<String> consequences,
        ValeurDto statut,
        ValeurDto optionTraitement,
        String justificationTraitement,
        boolean archive,
        @Schema(description = "Prochaine revue d'un risque sous surveillance.")
        LocalDate dateProchaineRevue,
        @Schema(description = "Échéance du traitement en cours, calculée selon sa criticité à son ouverture.")
        LocalDate dateEcheanceTraitement,
        @Schema(description = "Vrai quand le traitement est encore ouvert après son échéance.")
        boolean traitementEnRetard,
        CriticiteDto brute,
        CriticiteDto actuelle,
        CriticiteDto cible,
        @Schema(description = "La criticité qui compte : l'actuelle, sinon la brute.")
        CriticiteDto courante,
        @Schema(description = "Plans d'action rattachés au risque, et ceux qui sont soldés.")
        int plansTotal,
        int plansSoldes,
        @Schema(description = "Champs à renseigner avant la soumission ; vide si la fiche est complète.")
        List<String> manquants,
        @Schema(description = "Moyens de maîtrise existants, avec leur efficacité (US-12).")
        List<MoyenMaitriseDto> moyensMaitrise,
        String creePar,
        LocalDateTime creeLe,
        long version) {
}
