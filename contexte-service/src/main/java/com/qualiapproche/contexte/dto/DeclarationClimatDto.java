package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.AxeExamine;
import com.qualiapproche.contexte.entities.DeclarationClimat;
import com.qualiapproche.contexte.entities.LienClimat;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutClimat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** @param decisionLibelle « Non déterminé » tant que rien n'est décidé */
public record DeclarationClimatDto(UUID id, String reference, StatutClimat statut, String statutLibelle,
                                   NiveauPertinence decision, String decisionLibelle, List<AxeExamine> axes,
                                   String justification, String consequences, String surveillance, List<LienClimat> liens,
                                   LocalDate dateReexamen, LocalDate dateDecision, String valideurNom, String motifRetour,
                                   String auteurNom, LocalDateTime creeeLe, List<String> manquants) {

    public static DeclarationClimatDto de(DeclarationClimat d, List<String> manquants) {
        return new DeclarationClimatDto(d.getId(), d.getReference(), d.getStatut(), d.getStatut().libelle(), d.getDecision(),
                d.getDecision() == null ? "Non déterminé" : d.getDecision().libelle(),
                d.getAxes().stream().sorted(Comparator.comparing(AxeExamine::axe)).toList(), d.getJustification(),
                d.getConsequences(), d.getSurveillance(), List.copyOf(d.getLiens()), d.getDateReexamen(), d.getDateDecision(),
                d.getValideurNom(), d.getMotifRetour(), d.getCurrentUserfullName(), d.getCreatedAt(), manquants);
    }
}
