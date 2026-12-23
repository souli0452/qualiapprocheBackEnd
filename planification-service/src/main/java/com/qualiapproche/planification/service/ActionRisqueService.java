package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.ActionRisque;
import com.qualiapproche.planification.repository.ActionRisqueRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les actions du plan de traitement des risques. */
@Service
public class ActionRisqueService extends AbstractActionsDuRegistreService<ActionRisque> {

    private final ActionRisqueRepository actions;
    private final RisqueRepository depot;
    private final RisqueService risques;

    public ActionRisqueService(ActionRisqueRepository actions, OutilsDesActions outils, RisqueRepository depot, RisqueService risques) {
        super(actions, outils);
        this.actions = actions;
        this.depot = depot;
        this.risques = risques;
    }

    @Override
    protected ActionRisque nouvelle(UUID dossierId) {
        ActionRisque action = new ActionRisque();
        action.setRisqueId(dossierId);
        return action;
    }

    @Override
    protected List<ActionRisque> actionsDe(UUID dossierId) {
        return actions.findAllByRisqueIdOrderByCreatedAtAsc(dossierId);
    }

    @Override
    DossierATraiter lisible(UUID dossierId) {
        return DossierATraiter.de(risques.deLaDirection(dossierId));
    }

    @Override
    Optional<DossierATraiter> verrouille(UUID dossierId) {
        return depot.verrouiller(dossierId).map(DossierATraiter::de);
    }

    @Override
    void rendreCompte(UUID dossierId, int total, int soldees) {
        risques.surAvancementDesPlans(dossierId, total, soldees);
    }
}
