package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.ReglagesPilotage;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Les réglages généraux du pilotage, tels que la page « Paramétrage du pilotage » les lit et les saisit. */
@Schema(description = "Réglages du calcul de l'indice, de la saisie et des alertes, communs à tous les processus de la direction.")
public record ReglagesPilotageDto(
        @Schema(description = "Indice à partir duquel la jauge est verte.", example = "75")
        int seuilIndiceVert,
        @Schema(description = "Indice à partir duquel la jauge est orange ; en dessous, rouge.", example = "50")
        int seuilIndiceOrange,
        @Schema(description = "Part minimale (%) d'indicateurs mesurés pour publier l'indice.", example = "50")
        int couvertureMinimalePct,
        @Schema(description = "Délai de saisie (jours) après la fin d'une période, à défaut de celui de l'indicateur.", example = "5")
        int delaiSaisieDefautJours,
        @Schema(description = "Variation (% de la cible) sous laquelle la tendance est stable.", example = "0.5")
        BigDecimal seuilTendancePct,
        @Schema(description = "Nombre d'alertes affichées au plus sur le tableau de bord.", example = "6")
        int nbAlertesMax) {

    public static ReglagesPilotageDto de(ReglagesPilotage reglages) {
        return new ReglagesPilotageDto(reglages.getSeuilIndiceVert(), reglages.getSeuilIndiceOrange(),
                reglages.getCouvertureMinimalePct(), reglages.getDelaiSaisieDefautJours(),
                reglages.getSeuilTendancePct(), reglages.getNbAlertesMax());
    }
}
