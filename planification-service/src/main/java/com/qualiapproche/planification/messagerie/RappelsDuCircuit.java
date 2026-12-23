package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.common.utils.AuteurDuGeste;
import com.qualiapproche.planification.service.ActionOpportuniteService;
import com.qualiapproche.planification.service.ActionRisqueService;
import com.qualiapproche.planification.service.OpportuniteService;
import com.qualiapproche.planification.service.ResultatService;
import com.qualiapproche.planification.service.RisqueService;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Les décisions du moteur qui reviennent à planification-service : celles des résultats de mesure
 * du pilotage, des risques et des opportunités du registre, et de leurs actions. Un rappel d'une autre famille est écarté.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RappelsDuCircuit {

    static final String RESULTAT_MESURE = "RESULTAT_MESURE";
    static final String RISQUE = "RISQUE";
    static final String OPPORTUNITE = "OPPORTUNITE";
    static final String ACTION_RISQUE = "ACTION_RISQUE";
    static final String ACTION_OPPORTUNITE = "ACTION_OPPORTUNITE";
    private static final Set<String> FAMILLES = Set.of(RESULTAT_MESURE, RISQUE, OPPORTUNITE, ACTION_RISQUE, ACTION_OPPORTUNITE);

    private final ResultatService resultats;
    private final RisqueService risques;
    private final OpportuniteService opportunites;
    private final ActionRisqueService actionsDeRisque;
    private final ActionOpportuniteService actionsDOpportunite;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.RAPPELS_PLANIFICATION)
    public void surMessage(Message message) {
        lecteur.lire(message, RappelDuCircuit.class).ifPresent(rappel -> recevoir(rappel, lecteur.identifiant(message)));
    }

    public void recevoir(RappelDuCircuit rappel, String identifiant) {
        if (rappel.getTypeRessource() == null || rappel.getRessourceId() == null) {
            log.error("Rappel {} écarté : type de ressource ou identifiant absent.", identifiant);
            return;
        }
        String type = rappel.getTypeRessource().toUpperCase();
        if (!FAMILLES.contains(type)) {
            log.warn("Rappel ignoré : le type {} ne relève pas de planification-service.", rappel.getTypeRessource());
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        Map<String, Object> contenu = rappel.getContenu() == null ? Map.of() : rappel.getContenu();
        String statut = texte(contenu.get("status"));
        String commentaire = texte(contenu.get("comments"));
        String etat = texte(contenu.get("etatCode"));
        String decision = texte(contenu.get("decision"));
        AuteurDuGeste.pour(rappel.getAuteurId(), rappel.getAuteurNom(), () -> {
            switch (type) {
                case RESULTAT_MESURE -> resultats.surDecisionDuCircuit(rappel.getRessourceId(), statut, commentaire,
                        rappel.getAuteurId(), rappel.getAuteurNom());
                case RISQUE -> risques.surDecisionDuCircuit(rappel.getRessourceId(), statut, etat, decision, commentaire,
                        champs(contenu.get("fields")));
                case ACTION_RISQUE -> actionsDeRisque.surDecision(rappel.getRessourceId(), etat, decision, commentaire,
                        champs(contenu.get("fields")));
                case ACTION_OPPORTUNITE -> actionsDOpportunite.surDecision(rappel.getRessourceId(), etat, decision, commentaire,
                        champs(contenu.get("fields")));
                default -> opportunites.surDecisionDuCircuit(rappel.getRessourceId(), statut, etat, decision, commentaire,
                        champs(contenu.get("fields")));
            }
        });
    }

    /** Les champs saisis sur la transition, indexés par nom ; vides s'ils manquent ou sont illisibles. */
    private static Map<String, Object> champs(Object valeur) {
        if (!(valeur instanceof Map<?, ?> brut)) {
            return Map.of();
        }
        Map<String, Object> champs = new HashMap<>();
        brut.forEach((nom, contenu) -> {
            if (nom != null) {
                champs.put(nom.toString(), contenu);
            }
        });
        return champs;
    }

    private static String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }
}
