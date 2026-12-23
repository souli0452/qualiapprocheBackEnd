package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.ActionOpportunite;
import com.qualiapproche.planification.repository.ActionOpportuniteRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les actions qui concrétisent les opportunités. */
@Service
public class ActionOpportuniteService extends AbstractActionsDuRegistreService<ActionOpportunite> {

    private final ActionOpportuniteRepository actions;
    private final OpportuniteRepository depot;
    private final OpportuniteService opportunites;

    public ActionOpportuniteService(ActionOpportuniteRepository actions, OutilsDesActions outils, OpportuniteRepository depot,
                                    OpportuniteService opportunites) {
        super(actions, outils);
        this.actions = actions;
        this.depot = depot;
        this.opportunites = opportunites;
    }

    @Override
    protected ActionOpportunite nouvelle(UUID dossierId) {
        ActionOpportunite action = new ActionOpportunite();
        action.setOpportuniteId(dossierId);
        return action;
    }

    @Override
    protected List<ActionOpportunite> actionsDe(UUID dossierId) {
        return actions.findAllByOpportuniteIdOrderByCreatedAtAsc(dossierId);
    }

    @Override
    DossierATraiter lisible(UUID dossierId) {
        return DossierATraiter.de(opportunites.deLaDirection(dossierId));
    }

    @Override
    Optional<DossierATraiter> verrouille(UUID dossierId) {
        return depot.verrouiller(dossierId).map(DossierATraiter::de);
    }

    @Override
    void rendreCompte(UUID dossierId, int total, int soldees) {
        opportunites.surAvancementDesPlans(dossierId, total, soldees);
    }
}
