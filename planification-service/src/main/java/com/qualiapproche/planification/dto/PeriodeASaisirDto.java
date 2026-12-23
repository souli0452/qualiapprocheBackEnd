package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.StatutResultat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une ligne de l'onglet « À saisir » : une période échue sans résultat soumis ni validé, avec ce
 * qu'il faut au formulaire — cible, seuil critique, valeur précédente.
 */
public record PeriodeASaisirDto(
        UUID periodeId,
        String libelle,
        LocalDate dateDebut,
        LocalDate dateFin,
        LocalDate dateEcheance,
        boolean enRetard,
        UUID indicateurId,
        String indicateurCode,
        String indicateurIntitule,
        BigDecimal cible,
        BigDecimal seuilCritique,
        String uniteSymbole,
        boolean preuveObligatoire,
        BigDecimal valeurPrecedente,
        UUID resultatId,
        StatutResultat statut,
        String motifRejet) {
}
