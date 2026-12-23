package com.qualiapproche.planification.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.entities.ActionDuRegistre;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.numerotation.NumerotationDesActions;
import com.qualiapproche.planification.repository.ActionDuRegistreRepository;
import com.qualiapproche.planification.repository.ActionOpportuniteRepository;
import com.qualiapproche.planification.repository.ActionRisqueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Confie à leurs responsables les actions proposées, quand le traitement est validé.
 *
 * <p>Séparé des services des actions, qui dépendent du registre : le registre l'appelle sans refermer
 * de cycle.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EngagementDesActions {

    private final ActionRisqueRepository actionsDeRisque;
    private final ActionOpportuniteRepository actionsDOpportunite;
    private final NumerotationDesActions numerotation;
    private final CircuitDesActions circuit;

    @Transactional
    public void duRisque(Risque risque) {
        DossierATraiter dossier = DossierATraiter.de(risque);
        actionsDeRisque.findAllByRisqueIdOrderByCreatedAtAsc(risque.getId())
                .forEach(a -> engagerSiPossible(a, dossier, actionsDeRisque));
    }

    @Transactional
    public void deLOpportunite(Opportunite opportunite) {
        DossierATraiter dossier = DossierATraiter.de(opportunite);
        actionsDOpportunite.findAllByOpportuniteIdOrderByCreatedAtAsc(opportunite.getId())
                .forEach(a -> engagerSiPossible(a, dossier, actionsDOpportunite));
    }

    /**
     * Rejouable : une action engagée ne l'est pas deux fois. Sans responsable, elle ne peut être
     * confiée à personne : elle reste une proposition, et le compte des actions soldées la retient.
     */
    <A extends ActionDuRegistre> void engagerSiPossible(A action, DossierATraiter dossier, ActionDuRegistreRepository<A> depot) {
        if (action.getStatut() != StatutAction.BROUILLON) {
            return;
        }
        if (action.getResponsableId() == null) {
            log.warn("Action {} de {} sans responsable : elle n'est pas engagée.", action.getId(), dossier.reference());
            return;
        }
        action.setNumero(numerotation.action(dossier.type(), dossier.directionId(), LocalDate.now().getYear()));
        circuit.ouvrir(action, dossier);
        action.setStatut(StatutAction.A_REALISER);
        action.setEngageeLe(LocalDate.now());
        depot.save(action);
    }
}
