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
        UUID processusId,
        String processusLibelle,
        ValeurDto statut,
        String responsableNom,
        CriticiteDto courante,
        CriticiteDto cible,
        LocalDate dateEcheanceTraitement,
        boolean traitementEnRetard,
        boolean archive) {

    /** En cours : ni clos ni rejeté. */
    public boolean enCours() {
        return statut != null && !StatutRisque.valueOf(statut.code()).termine();
    }
}
