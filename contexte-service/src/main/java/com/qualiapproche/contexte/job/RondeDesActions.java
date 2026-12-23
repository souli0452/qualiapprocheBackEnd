package com.qualiapproche.contexte.job;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.service.CircuitDesActions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Les rappels et les relances des actions (RG-ENJ-164, 166) : trente et sept jours avant l'échéance,
 * à chaque point de suivi, puis le lendemain de l'échéance et tous les sept jours.
 *
 * <p>Chaque action retient son dernier rappel et sa dernière relance : une ronde manquée se rattrape
 * le lendemain, une ronde répétée n'écrit pas deux fois.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesActions {

    private static final int[] JOURS_AVANT_ECHEANCE = {30, 7};
    private static final int JOURS_ENTRE_RELANCES = 7;
    /** Au-delà, le responsable qualité est en copie. */
    private static final int RETARD_A_SIGNALER = 30;

    private final ActionEnjeuRepository depot;
    private final EnjeuRepository enjeux;
    private final CircuitDesActions circuit;
    private final TransactionTemplate transactions;

    @Scheduled(cron = "${qualisira.enjeux.actions-cron:0 45 6 * * *}")
    @SchedulerLock(name = "enjeux-rappels-des-actions", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        ronde(LocalDate.now());
    }

    void ronde(LocalDate jour) {
        for (ActionEnjeu action : depot.findAllByStatutIn(List.of(StatutAction.A_REALISER, StatutAction.A_REAFFECTER))) {
            try {
                // Une transaction par action : un échec ne retient pas les courriels des autres.
                transactions.executeWithoutResult(t -> examiner(action, jour));
            } catch (RuntimeException e) {
                log.error("Rappel de l'action {} impossible : {}", action.getId(), e.getMessage());
            }
        }
    }

    private void examiner(ActionEnjeu action, LocalDate jour) {
        Enjeu enjeu = enjeux.findById(action.getEnjeuId()).orElse(null);
        if (enjeu == null || action.getDateEcheance() == null) {
            return;
        }
        if (action.enRetard(jour)) {
            if (action.getDerniereRelance() == null || !action.getDerniereRelance().plusDays(JOURS_ENTRE_RELANCES).isAfter(jour)) {
                long retard = ChronoUnit.DAYS.between(action.getDateEcheance(), jour);
                circuit.relancer(action, enjeu, "Cette action dépasse son échéance de " + retard + (retard > 1 ? " jours." : " jour."),
                        retard > RETARD_A_SIGNALER);
                action.setDerniereRelance(jour);
                depot.save(action);
            }
            return;
        }
        LocalDate depuis = action.getDernierRappel() != null ? action.getDernierRappel() : action.getEngageeLe();
        if (depuis != null && unPointEstPasse(action, depuis, jour)) {
            long reste = ChronoUnit.DAYS.between(jour, action.getDateEcheance());
            circuit.rappeler(action, enjeu, reste == 0 ? "Cette action arrive à échéance aujourd'hui."
                    : "Il reste " + reste + (reste > 1 ? " jours" : " jour") + " avant l'échéance de cette action.");
            action.setDernierRappel(jour);
            depot.save(action);
        }
    }

    /** Un seuil avant échéance ou un point de suivi est survenu depuis le dernier rappel. */
    private static boolean unPointEstPasse(ActionEnjeu action, LocalDate depuis, LocalDate jour) {
        for (int avant : JOURS_AVANT_ECHEANCE) {
            LocalDate seuil = action.getDateEcheance().minusDays(avant);
            if (seuil.isAfter(depuis) && !seuil.isAfter(jour)) {
                return true;
            }
        }
        LocalDate point = action.getFrequenceSuivi() == null ? null : action.getFrequenceSuivi().dernierPoint(action.getDateDebutPrevue(), jour);
        return point != null && point.isAfter(depuis);
    }
}
