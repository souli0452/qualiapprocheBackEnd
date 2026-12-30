package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.StatutRisque;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Une ligne du registre. */
@Schema(description = "Risque, tel que le registre et l'onglet du processus le listent.")
public record RisqueResumeDto(
        UUID id,
        String reference,
        String intitule,
        String evenementRedoute,
        UUID processusId,
        @Schema(description = "Code court du processus (sigle), pour l'affichage en en-tête de colonne.",
                example = "GSI")
        String processusCode,
        String processusLibelle,
        UUID categorieId,
        @Schema(description = "La catégorie de premier niveau.")
        String categorieLibelle,
        @Schema(description = "Sa sous-catégorie, quand la fiche en porte une.")
        String sousCategorieLibelle,
        ValeurDto statut,
        String responsableNom,
        @Schema(description = "Criticité inhérente (cotation brute).")
        CriticiteDto inherent,
        CriticiteDto courante,
        CriticiteDto cible,
        LocalDate dateEcheanceTraitement,
        @Schema(description = "Prochaine réévaluation : la revue périodique d'un risque sous surveillance.")
        LocalDate dateReevaluation,
        boolean traitementEnRetard,
        boolean archive) {

    /** En cours : ni clos ni rejeté. */
    public boolean enCours() {
        return statut != null && !StatutRisque.valueOf(statut.code()).termine();
    }
}
