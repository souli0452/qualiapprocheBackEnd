package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.enumeration.StatutExercice;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Un exercice, tel que la liste « Exercice » et l'écran Configurations › Pilotage › Exercices le lisent. */
@Schema(description = "Exercice de pilotage : l'année de référence des objectifs.")
public record ExerciceDto(
        @Schema(accessMode = Schema.AccessMode.READ_ONLY)
        UUID id,
        @Schema(description = "Année, unique dans la direction.", example = "2027")
        int annee,
        @Schema(description = "Libellé affiché ; vide, « Exercice <année> ».", example = "Exercice 2027")
        String libelle,
        @Schema(description = "Début ; vide, le 1er janvier de l'année.", example = "2027-01-01")
        LocalDate dateDebut,
        @Schema(description = "Fin ; vide, le 31 décembre de l'année.", example = "2027-12-31")
        LocalDate dateFin,
        @Schema(description = "OUVERT ou CLOTURE ; change par l'action « Clôturer ».", accessMode = Schema.AccessMode.READ_ONLY)
        StatutExercice statut) {

    public static ExerciceDto de(Exercice exercice) {
        return new ExerciceDto(exercice.getId(), exercice.getAnnee(), exercice.getLibelle(),
                exercice.getDateDebut(), exercice.getDateFin(), exercice.getStatut());
    }
}
