package com.qualiapproche.planification.risque.reglages;

import io.swagger.v3.oas.annotations.media.Schema;

/** Les réglages du module, lus et saisis tels quels. */
@Schema(description = "Réglages du module Risques de la direction : échelle, seuils, appétence, délais.")
public record ReglagesRisquesDto(
        @Schema(description = "Niveaux de la probabilité et de la gravité, de 3 à 10.", example = "5")
        int echelle,
        @Schema(description = "Score à partir duquel le risque est Modéré.", example = "5")
        int seuilModere,
        @Schema(description = "Score à partir duquel le risque est Élevé.", example = "10")
        int seuilEleve,
        @Schema(description = "Score à partir duquel le risque est Critique.", example = "15")
        int seuilCritique,
        @Schema(description = "Score le plus haut accepté ; au-delà, hors appétence.", example = "9")
        int seuilAppetence,
        @Schema(description = "Arbitrage de la direction pour un risque hors appétence.")
        boolean arbitrageDirection,
        int delaiTraitementCritiqueJours,
        int delaiTraitementEleveJours,
        int delaiTraitementModereJours,
        int revueCritiqueMois,
        int revueEleveMois,
        int revueModereMois,
        int revueFaibleMois) {

    public static ReglagesRisquesDto de(ReglagesRisques r) {
        return new ReglagesRisquesDto(r.getEchelle(), r.getSeuilModere(), r.getSeuilEleve(), r.getSeuilCritique(),
                r.getSeuilAppetence(), r.isArbitrageDirection(), r.getDelaiTraitementCritiqueJours(),
                r.getDelaiTraitementEleveJours(), r.getDelaiTraitementModereJours(), r.getRevueCritiqueMois(),
                r.getRevueEleveMois(), r.getRevueModereMois(), r.getRevueFaibleMois());
    }
}
