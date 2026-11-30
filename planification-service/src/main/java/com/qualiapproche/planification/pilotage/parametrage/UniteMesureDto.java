package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametreBaseDto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Voir {@link UniteMesure}. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Schema(description = "Une unité de mesure d'indicateur (%, h…) : son symbole, sa précision et les bornes de la saisie.")
public class UniteMesureDto extends ParametreBaseDto {

    @Schema(description = "Symbole affiché après la valeur.", example = "%")
    private String symbole;

    @Schema(description = "Décimales à la saisie et à l'affichage.", example = "1")
    private int nbDecimales;

    @Schema(description = "Borne basse de la saisie ; vide, aucune.", example = "0")
    private BigDecimal valeurMin;

    @Schema(description = "Borne haute de la saisie ; vide, aucune.", example = "100")
    private BigDecimal valeurMax;
}
