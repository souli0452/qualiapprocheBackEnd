package com.qualiapproche.planification.pilotage.objectif;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Un objectif, tel que la zone Z4 et la fiche objectif le lisent. */
@Schema(description = "Objectif d'un processus pour un exercice.")
public record ObjectifDto(
        UUID id,
        @Schema(example = "OBJ-GSI-01")
        String code,
        String intitule,
        String description,
        UUID structureId,
        UUID exerciceId,
        String exerciceLibelle,
        UUID typeObjectifId,
        String typeObjectifLibelle,
        UUID objectifParentId,
        String objectifParentCode,
        String responsableId,
        LocalDate dateDebut,
        LocalDate dateFin,
        boolean actif,
        @Schema(description = "Indicateurs suivis qui le mesurent.")
        long nbIndicateurs) {
}
