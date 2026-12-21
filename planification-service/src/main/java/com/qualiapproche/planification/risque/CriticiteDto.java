package com.qualiapproche.planification.risque;

import com.qualiapproche.planification.risque.reglages.AxeEchelle;
import com.qualiapproche.planification.risque.reglages.Evaluation;
import com.qualiapproche.planification.risque.reglages.ReglagesRisques;
import com.qualiapproche.planification.risque.reglages.RegleDeNiveau;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Une cotation de la fiche, classée d'après le paramétrage du jour : ses axes et leurs libellés,
 * son score, son niveau, et ce que la direction attend de ce niveau (US-20).
 */
@Schema(description = "Criticité : axes, score, niveau, position par rapport à l'appétence, décision attendue.")
public record CriticiteDto(
        Integer probabilite,
        String libelleProbabilite,
        Integer gravite,
        String libelleGravite,
        Integer maitrise,
        int score,
        ValeurDto niveau,
        boolean horsAppetence,
        @Schema(description = "Acceptabilité du niveau, d'après le paramétrage.")
        ValeurDto acceptabilite,
        @Schema(description = "La décision attendue pour ce niveau.", example = "Traiter en priorité dans le délai fixé")
        String decisionAttendue,
        @Schema(description = "Qui la prend.", example = "Direction")
        String decideur) {

    public static CriticiteDto de(CoteDuRisque cote, ReglagesRisques reglages) {
        Evaluation evaluation = reglages.evaluer(cote);
        if (evaluation == null) {
            return null;
        }
        RegleDeNiveau regle = reglages.regleDe(evaluation.niveau());
        return new CriticiteDto(cote.probabilite(),
                cote.probabilite() == null ? null : reglages.libelle(AxeEchelle.PROBABILITE, cote.probabilite()),
                cote.gravite(), cote.gravite() == null ? null : reglages.libelle(AxeEchelle.GRAVITE, cote.gravite()),
                cote.maitrise(), evaluation.score(), ValeurDto.de(evaluation.niveau()), evaluation.horsAppetence(),
                ValeurDto.de(regle.getAcceptabilite()), regle.getDecisionAttendue(), regle.getDecideur());
    }
}
