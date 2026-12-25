package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.DecisionTraitement;
import com.qualiapproche.contexte.pip.enumeration.ModePriseEnCompte;
import com.qualiapproche.contexte.pip.enumeration.MotifNonTraitement;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record PriseEnCompteSaisie(
        @NotNull UUID exigenceId,
        @NotNull UUID partieInteresseeId,
        String processusPorteurId,
        String processusPorteurLibelle,
        UUID responsableId,
        @NotNull DecisionTraitement decisionTraitement,
        MotifNonTraitement motifNonTraitement,
        String motifNonTraitementTexte,
        LocalDate dateEngagement,
        ModePriseEnCompte modePriseEnCompte,
        String methodeMesure,
        String observations) {
}
