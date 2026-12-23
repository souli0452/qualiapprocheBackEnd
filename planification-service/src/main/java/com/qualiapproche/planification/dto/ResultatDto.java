package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.StatutResultat;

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
        long nbPieces,
        /* La version de la période : 1, puis une de plus par demande de rectification. */
        int numeroVersion,
        /* Pour une demande de rectification : la version qu'elle remplace. */
        UUID rectifieId,
        String motifRectification,
        /* Validé par le pilote qui l'avait saisi : « auto-validé par » valideParNom. */
        boolean autoValide,
        /* Demande du pilote lui-même : le responsable qualité décide. */
        boolean decisionQualite,
        /* Double validation : l'autorité qui a confirmé, et quand. */
        String confirmeParNom,
        LocalDateTime dateConfirmation) {
}
