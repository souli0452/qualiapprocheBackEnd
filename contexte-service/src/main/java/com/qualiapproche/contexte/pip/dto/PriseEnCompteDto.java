package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.PriseEnCompte;
import com.qualiapproche.contexte.pip.enumeration.DecisionTraitement;
import com.qualiapproche.contexte.pip.enumeration.ModePriseEnCompte;
import com.qualiapproche.contexte.pip.enumeration.MotifNonTraitement;
import com.qualiapproche.contexte.pip.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.pip.enumeration.StatutPriseEnCompte;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record PriseEnCompteDto(
        UUID id,
        UUID exigenceId,
        String exigenceLibelle,
        UUID partieInteresseeId,
        String processusPorteurId,
        String processusPorteurLibelle,
        UUID responsableId,
        DecisionTraitement decisionTraitement,
        MotifNonTraitement motifNonTraitement,
        String motifNonTraitementTexte,
        LocalDate dateEngagement,
        LocalDate dateRealisation,
        NiveauSatisfaction satisfaction,
        String methodeMesure,
        ModePriseEnCompte modePriseEnCompte,
        StatutPriseEnCompte statut,
        String observations,
        LocalDateTime createdAt) {

    public static PriseEnCompteDto de(PriseEnCompte p) {
        return new PriseEnCompteDto(
                p.getId(), p.getExigenceId(), p.getExigenceLibelle(), p.getPartieInteresseeId(),
                p.getProcessusPorteurId(), p.getProcessusPorteurLibelle(), p.getResponsableId(),
                p.getDecisionTraitement(), p.getMotifNonTraitement(), p.getMotifNonTraitementTexte(),
                p.getDateEngagement(), p.getDateRealisation(), p.getSatisfaction(),
                p.getMethodeMesure(), p.getModePriseEnCompte(), p.getStatut(),
                p.getObservations(), p.getCreatedAt());
    }
}
