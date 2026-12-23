package com.qualiapproche.planification.dto;

import com.qualiapproche.common.parametrage.ParametreBaseDto;
import com.qualiapproche.planification.entities.NiveauQualification;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Voir {@link NiveauQualification}. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Schema(description = "Un statut d'indicateur ou d'objectif (Atteint, Vigilance, Non atteint, Non renseigné) et ce qu'il vaut dans l'indice.")
public class NiveauQualificationDto extends ParametreBaseDto {

    @Schema(description = "Couleur de la pastille, #RRGGBB.", example = "#16a34a")
    private String couleur;

    @Schema(description = "Points retenus dans l'indice de performance (0 à 100).", example = "100")
    private int points;

    @Schema(description = "Faux : l'indicateur est exclu de l'indice (Non renseigné).", example = "true")
    private boolean inclusDansIndice;

    @Schema(description = "Du meilleur au pire : l'état d'un objectif est le pire statut de ses indicateurs.", example = "1")
    private int rangGravite;
}
