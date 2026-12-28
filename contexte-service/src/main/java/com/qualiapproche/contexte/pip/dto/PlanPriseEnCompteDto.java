package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.PlanPriseEnCompte;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record PlanPriseEnCompteDto(
        UUID id,
        UUID exigenceId,
        String exigenceReference,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        String action,
        String detail,
        UUID responsableId,
        String responsableNom,
        LocalDate dateEcheance,
        LocalDate dateRealisation,
        boolean realise,
        String observations,
        LocalDateTime createdAt) {

    public static PlanPriseEnCompteDto de(PlanPriseEnCompte p) {
        return new PlanPriseEnCompteDto(
                p.getId(), p.getExigenceId(), p.getExigenceReference(), p.getPartieInteresseeId(),
                p.getPartieInteresseeDenomination(), p.getAction(), p.getDetail(), p.getResponsableId(),
                p.getResponsableNom(), p.getDateEcheance(), p.getDateRealisation(), p.isRealise(),
                p.getObservations(), p.getCreatedAt());
    }
}
