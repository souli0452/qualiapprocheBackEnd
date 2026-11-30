package com.qualiapproche.planification.pilotage.objectif;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Le formulaire « Nouvel objectif » / « Modifier » ; le processus vient du chemin, le code est attribué. */
@Schema(description = "Saisie d'un objectif du processus.")
public record ObjectifSaisie(
        @Schema(description = "Intitulé, avec un verbe d'action ; 5 caractères au moins.", example = "Réduire les incidents de production")
        String intitule,
        String description,
        @Schema(description = "Type d'objectif (paramétrage).")
        UUID typeObjectifId,
        @Schema(description = "Exercice, ouvert.")
        UUID exerciceId,
        @Schema(description = "Objectif décliné, du même exercice ; vide s'il n'en décline aucun.")
        UUID objectifParentId,
        @Schema(description = "Responsable : identifiant Keycloak.")
        String responsableId,
        @Schema(description = "Début ; vide, celui de l'exercice.")
        LocalDate dateDebut,
        @Schema(description = "Échéance ; vide, la fin de l'exercice.")
        LocalDate dateFin) {
}
