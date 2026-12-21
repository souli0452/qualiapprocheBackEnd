package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.ValeurDto;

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

    static CotationOpportuniteDto de(CotationOpportunite cotation) {
        return new CotationOpportuniteDto(cotation.getId(), cotation.getAttractivite(), cotation.getFaisabilite(),
                cotation.getScore(), ValeurDto.de(cotation.getPriorite()), cotation.getCommentaire(), cotation.getCreatedAt());
    }
}
