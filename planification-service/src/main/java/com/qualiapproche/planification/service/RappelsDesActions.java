package com.qualiapproche.planification.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.entities.ActionDuRegistre;
import com.qualiapproche.planification.entities.ActionOpportunite;
import com.qualiapproche.planification.entities.ActionRisque;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.ActionOpportuniteRepository;
import com.qualiapproche.planification.repository.ActionRisqueRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Les rappels et les relances des actions du registre : trente et sept jours avant l'échéance, puis le
 * lendemain et tous les sept jours. Chaque action retient son dernier courriel : une ronde manquée se
 * rattrape, une ronde répétée n'écrit pas deux fois.
 */
@Service
@RequiredArgsConstructor
public class RappelsDesActions {

    private static final int[] JOURS_AVANT_ECHEANCE = {30, 7};
    private static final int JOURS_ENTRE_RELANCES = 7;
    /** Au-delà, le gestionnaire des risques est en copie. */
    private static final int RETARD_A_SIGNALER = 30;

    private final ActionRisqueRepository actionsDeRisque;
    private final ActionOpportuniteRepository actionsDOpportunite;
    private final RisqueRepository risques;
    private final OpportuniteRepository opportunites;
    private final CircuitDesActions circuit;

    @Transactional(readOnly = true)
    public List<ActionDuRegistre> aSuivre() {
        List<StatutAction> aFaire = List.of(StatutAction.A_REALISER, StatutAction.A_REAFFECTER);
        List<ActionDuRegistre> actions = new ArrayList<>(actionsDeRisque.findAllByStatutIn(aFaire));
        actions.addAll(actionsDOpportunite.findAllByStatutIn(aFaire));
        return actions;
    }

    /** Une transaction par action : un échec ne retient pas les courriels des autres. */
    @Transactional
    public void examiner(ActionDuRegistre action, LocalDate jour) {
        DossierATraiter dossier = action.getTypeDossier() == TypeElementRO.RISQUE
                ? risques.findById(action.getDossierId()).map(DossierATraiter::de).orElse(null)
                : opportunites.findById(action.getDossierId()).map(DossierATraiter::de).orElse(null);
        if (dossier == null || action.getDateEcheance() == null) {
            return;
        }
        if (action.enRetard(jour)) {
            if (action.getDerniereRelance() == null || !action.getDerniereRelance().plusDays(JOURS_ENTRE_RELANCES).isAfter(jour)) {
                long retard = ChronoUnit.DAYS.between(action.getDateEcheance(), jour);
                circuit.relancer(action, dossier, "Cette action dépasse son échéance de " + retard + (retard > 1 ? " jours." : " jour."),
                        retard > RETARD_A_SIGNALER);
                action.setDerniereRelance(jour);
                enregistrer(action);
            }
        } else if (unSeuilEstPasse(action, jour)) {
            long reste = ChronoUnit.DAYS.between(jour, action.getDateEcheance());
            circuit.rappeler(action, dossier, reste == 0 ? "Cette action arrive à échéance aujourd'hui."
                    : "Il reste " + reste + (reste > 1 ? " jours" : " jour") + " avant l'échéance de cette action.");
            action.setDernierRappel(jour);
            enregistrer(action);
        }
    }

    private static boolean unSeuilEstPasse(ActionDuRegistre action, LocalDate jour) {
        LocalDate depuis = action.getDernierRappel() != null ? action.getDernierRappel() : action.getEngageeLe();
        return depuis != null && Arrays.stream(JOURS_AVANT_ECHEANCE).mapToObj(action.getDateEcheance()::minusDays)
                .anyMatch(seuil -> seuil.isAfter(depuis) && !seuil.isAfter(jour));
    }

    private void enregistrer(ActionDuRegistre action) {
        if (action instanceof ActionRisque a) {
            actionsDeRisque.save(a);
        } else if (action instanceof ActionOpportunite a) {
            actionsDOpportunite.save(a);
        }
    }
}
