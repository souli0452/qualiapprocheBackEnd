package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.config.JetonDuService;
import com.qualiapproche.amelioration.service.impl.PlansDUneSource;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.PlansAEngager;
import com.qualiapproche.common.utils.IdentiteDeleguee;
import com.qualiapproche.common.utils.OrigineDuPlan;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

/**
 * Engage les plans d'un risque — ou d'une opportunité — quand son module le demande : le
 * traitement vient d'être validé, les actions proposées deviennent exécutoires.
 *
 * <p>Les circuits des plans s'ouvrent au nom de la personne qui a pris la décision
 * ({@link IdentiteDeleguee#pourUnMessage}). Pas de dédoublonnage : l'engagement est rejouable, un
 * plan déjà engagé n'est pas repris. Une erreur passagère rend le message au courtier.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlansAEngagerRecus {

    private final PlansDUneSource plans;
    private final JetonDuService jetonDuService;
    private final LecteurDeMessages lecteur;

    @JmsListener(destination = AdressesMessagerie.PLANS_A_ENGAGER)
    public void surMessage(Message message) {
        lecteur.lire(message, PlansAEngager.class).ifPresent(demande -> recevoir(demande, lecteur.identifiant(message)));
    }

    public void recevoir(PlansAEngager demande, String identifiant) {
        if (demande.getOrigine() == null || demande.getOrigine() == OrigineDuPlan.NC || demande.getSourceId() == null
                || demande.getAuteurId() == null || demande.getAuteurId().isBlank()) {
            // Ne guérira pas : relivrée, la demande échouerait de même.
            log.error("Demande d'engagement {} écartée : origine, source ou auteur absent.", identifiant);
            return;
        }
        String jeton = jetonDuService.obtenir();
        if (jeton == null) {
            throw new IllegalStateException("Jeton du service indisponible : l'engagement des plans du "
                    + demande.getOrigine() + " " + demande.getSourceId() + " sera relivré.");
        }
        int engages = IdentiteDeleguee.pourUnMessage(jeton, demande.getAuteurId(), demande.getAuteurNom(),
                demande.getDirectionId(), () -> plans.engager(demande.getOrigine(), demande.getSourceId()));
        log.info("{} plan(s) d'action engagé(s) pour le {} {}.", engages, demande.getOrigine(), demande.getSourceId());
    }
}
