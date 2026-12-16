package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.common.utils.AuteurDuGeste;
import com.qualiapproche.planification.pilotage.resultat.ResultatService;
import com.qualiapproche.planification.risque.RisqueService;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Ce que le moteur de circuit dit des résultats de mesure, après chaque décision.
 *
 * <p>Une décision prise depuis l'espace de pilotage est déjà appliquée quand le rappel arrive : il
 * est alors sans effet. Il compte pour celle prise depuis l'écran du circuit (« mes tâches »).
 * Un rappel relivré est écarté par le dédoublonnage ; une exception rend le message au courtier.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RappelsDuCircuit {

    static final String RESULTAT_MESURE = "RESULTAT_MESURE";
    static final String RISQUE = "RISQUE";

    private final ResultatService resultats;
    private final RisqueService risques;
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
        boolean risque = RISQUE.equalsIgnoreCase(rappel.getTypeRessource());
        if (!risque && !RESULTAT_MESURE.equalsIgnoreCase(rappel.getTypeRessource())) {
            log.warn("Rappel ignoré : le type {} ne relève pas de planification-service.", rappel.getTypeRessource());
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        Map<String, Object> contenu = rappel.getContenu() == null ? Map.of() : rappel.getContenu();
        Object commentaire = contenu.get("comments");
        if (risque) {
            AuteurDuGeste.pour(rappel.getAuteurId(), rappel.getAuteurNom(),
                    () -> risques.surDecisionDuCircuit(rappel.getRessourceId(), texte(contenu.get("status")),
                            texte(contenu.get("etatCode")), texte(contenu.get("decision")), texte(commentaire)));
            return;
        }
        AuteurDuGeste.pour(rappel.getAuteurId(), rappel.getAuteurNom(),
                () -> resultats.surDecisionDuCircuit(rappel.getRessourceId(), (String) contenu.get("status"),
                        commentaire == null ? null : commentaire.toString(), rappel.getAuteurId(), rappel.getAuteurNom()));
    }

    private static String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }
}
