package com.qualiapproche.planification.pilotage.resultat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Un résultat de mesure, avec ce qu'il faut pour l'afficher dans une liste. */
public record ResultatDto(
        UUID id,
        UUID periodeMesureId,
        String periodeLibelle,
        UUID indicateurId,
        String indicateurCode,
        String indicateurIntitule,
        UUID structureId,
        BigDecimal valeur,
        String commentaire,
        String facteursContribution,
        StatutResultat statut,
        String saisiParId,
        String saisiParNom,
        LocalDateTime dateSaisie,
        LocalDateTime dateSoumission,
        String valideParId,
        String valideParNom,
        LocalDateTime dateValidation,
        String motifRejet,
        ApercuDto apercu,
        long nbPieces) {
}
