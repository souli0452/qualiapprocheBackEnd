package com.qualiapproche.planification.risque;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une cotation de l'historique, avec le niveau du jour où elle a été faite. */
public record CotationDto(
        UUID id,
        ValeurDto type,
        int probabilite,
        int gravite,
        int score,
        ValeurDto niveau,
        String commentaire,
        String auteur,
        LocalDateTime le) {

    static CotationDto de(CotationRisque c) {
        return new CotationDto(c.getId(), ValeurDto.de(c.getType()), c.getProbabilite(), c.getGravite(),
                c.getScore(), ValeurDto.de(c.getNiveau()), c.getCommentaire(), c.getCurrentUserfullName(),
                c.getCreatedAt());
    }
}
