package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeRevue;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Une revue telle que l'écran la montre.
 *
 * @param manquants     ce qu'il reste avant de la soumettre ; vide une fois close
 * @param casDArbitrage pourquoi la direction aura à trancher ; vide, elle ne sera pas saisie
 */
public record RevueDto(UUID id, String reference, TypeRevue type, String typeLibelle, String motifOuverture,
                       LocalDate dateOuverture, String ouvertePar, NiveauPertinence pertinenceAvant, Priorite prioriteAvant,
                       UUID evaluationId, String evolution, DecisionDeRevue decision, String decisionLibelle,
                       String motifDecision, LocalDate dateCloture, List<String> manquants, List<String> casDArbitrage) {

    public static RevueDto de(Revue r, List<String> manquants, List<String> casDArbitrage) {
        return new RevueDto(r.getId(), r.getReference(), r.getType(), r.getType().libelle(), r.getMotifOuverture(),
                r.getDateOuverture(), r.getCurrentUserfullName(), r.getPertinenceAvant(), r.getPrioriteAvant(),
                r.getEvaluationId(), r.getEvolution(), r.getDecision(),
                r.getDecision() == null ? null : r.getDecision().libelle(), r.getMotifDecision(), r.getDateCloture(),
                manquants, casDArbitrage);
    }
}
