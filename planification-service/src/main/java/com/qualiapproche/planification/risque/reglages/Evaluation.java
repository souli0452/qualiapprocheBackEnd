package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.planification.risque.NiveauCriticite;

/**
 * Une cotation classée selon les réglages : son score, son niveau et sa position par rapport à
 * l'appétence. Deux évaluations se comparent par niveau, puis par score.
 */
public record Evaluation(int score, NiveauCriticite niveau, boolean horsAppetence) {

    /** Celle-ci est-elle au plus aussi critique que l'autre ? */
    public boolean auPlus(Evaluation autre) {
        int parNiveau = Integer.compare(niveau.ordinal(), autre.niveau.ordinal());
        return parNiveau < 0 || parNiveau == 0 && score <= autre.score;
    }
}
