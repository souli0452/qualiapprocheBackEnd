package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Une évaluation du plan, avec ses preuves. */
public record EvaluationEfficaciteDto(UUID id, int boucle, ResultatEfficacite resultat, String resultatLibelle, String valeurMesuree,
                                      String constat, String evaluateur, LocalDateTime evalueeLe, List<PreuveDto> preuves) {

    public static EvaluationEfficaciteDto de(EvaluationEfficacite e, List<PreuveDto> preuves) {
        return new EvaluationEfficaciteDto(e.getId(), e.getBoucle(), e.getResultat(), e.getResultat().libelle(), e.getValeurMesuree(),
                e.getConstat(), e.getCurrentUserfullName(), e.getCreatedAt(), preuves);
    }
}
