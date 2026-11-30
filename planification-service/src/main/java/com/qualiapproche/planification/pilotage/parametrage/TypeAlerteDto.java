package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametreBaseDto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Voir {@link TypeAlerte}. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Schema(description = "Une règle d'alerte (AL-01 à AL-09) : le seuil qui la déclenche et le niveau qu'elle porte.")
public class TypeAlerteDto extends ParametreBaseDto {

    @Schema(description = "Niveau attribué aux alertes de cette règle.")
    private UUID niveauAlerteId;

    @Schema(description = "Valeur de déclenchement, en périodes ou en jours.", example = "2")
    private int seuil;

    @Schema(description = "Unité du seuil : PERIODES ou JOURS.", example = "PERIODES")
    private UniteSeuil uniteSeuil;

    @Schema(description = "Texte du bouton d'action proposé.", example = "Déclarer une NC")
    private String actionRecommandee;
}
