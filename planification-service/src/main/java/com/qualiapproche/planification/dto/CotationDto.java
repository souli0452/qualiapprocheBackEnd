package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.CotationRisque;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Une cotation de l'historique, avec le niveau du jour où elle a été faite et le paramétrage qui
 * l'a classée : elle se relit avec son échelle d'origine.
 */
public record CotationDto(
        UUID id,
        ValeurDto type,
        int probabilite,
        int gravite,
        Integer maitrise,
        Double coefficientMaitrise,
        int score,
        ValeurDto niveau,
        ValeurDto regleCalcul,
        int echelleProbabilite,
        int echelleGravite,
        long versionReglages,
        String commentaire,
        String auteur,
        LocalDateTime le) {

    public static CotationDto de(CotationRisque c) {
        return new CotationDto(c.getId(), ValeurDto.de(c.getType()), c.getProbabilite(), c.getGravite(),
                c.getMaitrise(), c.getCoefficientMaitrise(), c.getScore(), ValeurDto.de(c.getNiveau()),
                ValeurDto.de(c.getRegleCalcul()), c.getEchelleProbabilite(), c.getEchelleGravite(),
                c.getVersionReglages(), c.getCommentaire(), c.getCurrentUserfullName(), c.getCreatedAt());
    }
}
