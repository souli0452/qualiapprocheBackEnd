package com.qualiapproche.planification.remontee;

import java.util.UUID;

public record OpportuniteRemonteeSaisie(
        String intitule,
        String benefice,
        String cause,
        String gain,
        UUID processusId,
        String porteurId,
        String porteurNom,
        String activite,
        String perimetre,
        String objectifsImpactes) {
}
