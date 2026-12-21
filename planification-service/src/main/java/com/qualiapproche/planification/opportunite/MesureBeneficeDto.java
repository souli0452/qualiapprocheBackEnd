package com.qualiapproche.planification.opportunite;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record MesureBeneficeDto(
        UUID id,
        LocalDate mesureLe,
        BigDecimal valeur,
        BigDecimal jauge,
        String commentaire,
        LocalDateTime enregistreeLe) {

    static MesureBeneficeDto de(MesureBenefice mesure) {
        return new MesureBeneficeDto(mesure.getId(), mesure.getMesureLe(), mesure.getValeur(), mesure.getJauge(),
                mesure.getCommentaire(), mesure.getCreatedAt());
    }
}
