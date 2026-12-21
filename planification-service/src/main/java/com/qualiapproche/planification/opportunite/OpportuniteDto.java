package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.ValeurDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** La fiche complète, avec les derniers score et bénéfice mesuré. */
public record OpportuniteDto(
        UUID id,
        String reference,
        String intitule,
        String description,
        UUID processusId,
        String processusLibelle,
        String porteurId,
        String porteurNom,
        String responsableId,
        String responsableNom,
        String beneficeAttendu,
        String indicateur,
        String unite,
        BigDecimal valeurBase,
        BigDecimal valeurCible,
        BigDecimal valeurActuelle,
        BigDecimal jauge,
        ValeurDto statut,
        Integer score,
        ValeurDto priorite,
        ValeurDto strategie,
        LocalDate dateReexamen,
        String motifAbandon,
        List<UUID> risquesIds,
        int plansTotal,
        int plansSoldes,
        List<String> manquants,
        UUID categorieId,
        String categorie,
        String creePar,
        LocalDateTime creeLe,
        long version) {
}
