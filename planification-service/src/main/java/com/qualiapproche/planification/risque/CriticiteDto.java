package com.qualiapproche.planification.risque;

import com.qualiapproche.planification.risque.reglages.ReglagesRisques;
import io.swagger.v3.oas.annotations.media.Schema;

/** Un score et son niveau d'après les réglages du jour. */
@Schema(description = "Criticité : score (probabilité × gravité) et niveau.")
public record CriticiteDto(int score, ValeurDto niveau, boolean horsAppetence) {

    static CriticiteDto de(Integer score, ReglagesRisques reglages) {
        return score == null ? null
                : new CriticiteDto(score, ValeurDto.de(reglages.niveau(score)), reglages.horsAppetence(score));
    }
}
