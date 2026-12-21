package com.qualiapproche.planification.risque;

import com.qualiapproche.planification.surveillance.ReouvertureRisqueDemandee;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Relie la surveillance au registre : la réévaluation demandée depuis une alerte rouvre le risque.
 *
 * <p>Écoute synchrone, dans la transaction de la demande : si le risque ne peut pas être rouvert
 * (moteur de circuits injoignable, risque clos), l'exception annule aussi le changement d'état de
 * l'alerte, qui reste ouverte et peut être redemandée. Une écoute après validation laisserait au
 * contraire une alerte « réévaluation demandée » sans réouverture, et sans moyen de la rejouer.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReouverturesSurAlerte {

    private final RisqueService risques;

    @EventListener
    public void surDemande(ReouvertureRisqueDemandee demande) {
        boolean rouvert = risques.rouvrirSurAlerte(demande.risqueId(), demande.motif());
        if (!rouvert) {
            log.info("Alerte {} : le risque {} est déjà dans son circuit, son statut ne change pas.",
                    demande.alerteId(), demande.risqueId());
        }
    }
}
