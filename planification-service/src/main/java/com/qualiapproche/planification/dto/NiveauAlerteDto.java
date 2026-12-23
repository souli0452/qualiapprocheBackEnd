package com.qualiapproche.planification.dto;

import com.qualiapproche.common.parametrage.ParametreBaseDto;
import com.qualiapproche.planification.entities.NiveauAlerte;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Voir {@link NiveauAlerte}. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Schema(description = "Un niveau de gravité d'alerte (Critique, Élevé, Moyen, Info) : son rang et ses canaux de notification.")
public class NiveauAlerteDto extends ParametreBaseDto {

    @Schema(description = "Couleur de l'alerte, #RRGGBB.", example = "#dc2626")
    private String couleur;

    @Schema(description = "Rang de tri, la plus grave en premier.", example = "1")
    private int rang;

    @Schema(description = "Notifier dans la cloche de QUALI SIRA.", example = "true")
    private boolean notifierCloche;

    @Schema(description = "Envoyer un courriel au pilote et au copilote.", example = "true")
    private boolean notifierEmail;
}
