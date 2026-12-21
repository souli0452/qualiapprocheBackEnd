package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.planification.risque.ValeurDto;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La cartographie des risques (UC-10, UC-20) : la matrice probabilité × gravité, aux tailles du
 * paramétrage, avec le niveau et les risques de chaque case, puis la répartition par processus.
 * Chaque nombre renvoie au registre filtré par les mêmes critères.
 */
@Schema(description = "Cartographie des risques : matrice et répartition par processus.")
public record CartographieDto(
        @Schema(description = "La cotation représentée : courante, brute ou cible.")
        ValeurDto vue,
        String filtres,
        int echelleProbabilite,
        int echelleGravite,
        List<ValeurAxeDto> probabilites,
        List<ValeurAxeDto> gravites,
        @Schema(description = "Toutes les cases, vides comprises.")
        List<CaseDto> cases,
        List<ProcessusDto> parProcessus,
        @Schema(description = "Risques placés sur la matrice.")
        int total,
        @Schema(description = "Risques retenus mais non cotés sur cette vue : absents de la matrice.")
        int nonCotes) {

    /** Un niveau d'un axe et son libellé. */
    public record ValeurAxeDto(int rang, String libelle) {
    }

    public record CaseDto(int probabilite, int gravite, ValeurDto niveau, int nombre, List<RisqueDeLaCaseDto> risques) {
    }

    public record RisqueDeLaCaseDto(UUID id, String reference, String intitule) {
    }

    /** Une ligne de la cartographie par processus : le nombre de risques de chaque niveau. */
    public record ProcessusDto(UUID processusId, String processusLibelle, Map<String, Integer> parNiveau, int total) {
    }
}
