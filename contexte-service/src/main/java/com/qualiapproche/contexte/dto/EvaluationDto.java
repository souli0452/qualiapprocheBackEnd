package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Evaluation;
import com.qualiapproche.contexte.entities.NoteCritere;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatPropose;
import com.qualiapproche.contexte.enumeration.TypeMethode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record EvaluationDto(UUID id, TypeMethode methode, Integer versionMethode, List<NoteCritere> notes, BigDecimal score,
                            ResultatPropose resultatPropose, NiveauPertinence decision, String justification, String motifEcart,
                            Priorite prioriteProposee, Priorite priorite, String motifPriorite, String auteurId,
                            String auteurNom, LocalDateTime date) {

    public static EvaluationDto de(Evaluation e) {
        return new EvaluationDto(e.getId(), e.getMethode(), e.getVersionMethode(), List.copyOf(e.getNotes()), e.getScore(),
                e.getResultatPropose(), e.getDecision(), e.getJustification(), e.getMotifEcart(), e.getPrioriteProposee(),
                e.getPriorite(), e.getMotifPriorite(), e.getCreatedById(), e.getCurrentUserfullName(), e.getCreatedAt());
    }
}
