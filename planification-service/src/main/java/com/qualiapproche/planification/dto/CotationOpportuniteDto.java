package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.CotationOpportunite;

import java.time.LocalDateTime;
import java.util.UUID;

public record CotationOpportuniteDto(
        UUID id,
        int attractivite,
        int faisabilite,
        int score,
        ValeurDto priorite,
        String commentaire,
        LocalDateTime coteeLe) {

    public static CotationOpportuniteDto de(CotationOpportunite cotation) {
        return new CotationOpportuniteDto(cotation.getId(), cotation.getAttractivite(), cotation.getFaisabilite(),
                cotation.getScore(), ValeurDto.de(cotation.getPriorite()), cotation.getCommentaire(), cotation.getCreatedAt());
    }
}
