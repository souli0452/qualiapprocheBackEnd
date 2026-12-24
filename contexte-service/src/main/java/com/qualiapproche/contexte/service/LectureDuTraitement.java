package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.repository.ActionContributiveRepository;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EvaluationEfficaciteRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import com.qualiapproche.contexte.repository.PreuveRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Relit l'état du traitement d'un enjeu en base. */
@Component
@RequiredArgsConstructor
public class LectureDuTraitement {

    private final PlanTraitementRepository plans;
    private final ActionEnjeuRepository actions;
    private final EvaluationEfficaciteRepository evaluations;
    private final PreuveRepository preuves;
    private final ActionContributiveRepository citations;

    /** Efface le plan et les citations d'un brouillon qu'on supprime : aucune de ses actions n'a été engagée. */
    void effacer(UUID enjeuId) {
        citations.deleteAll(citations.findAllByEnjeuIdOrderByCreatedAtAsc(enjeuId));
        actions.deleteAll(actions.findAllByEnjeuIdOrderByCreatedAtAsc(enjeuId));
        plans.findByEnjeuId(enjeuId).ifPresent(plans::delete);
    }

    EtatDuTraitement de(UUID enjeuId) {
        PlanTraitement plan = plans.findByEnjeuId(enjeuId).orElse(null);
        if (plan == null) {
            return EtatDuTraitement.AUCUN;
        }
        EvaluationEfficacite derniere = evaluations.findAllByEnjeuIdOrderByCreatedAtDesc(enjeuId).stream()
                .filter(e -> e.getBoucle() == plan.getNbBoucles()).findFirst().orElse(null);
        return new EtatDuTraitement(plan, actions.findAllByEnjeuIdOrderByCreatedAtAsc(enjeuId), derniere,
                derniere != null && preuves.existsByRessourceId(derniere.getId()));
    }
}
