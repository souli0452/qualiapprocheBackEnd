package com.qualiapproche.contexte.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.common.utils.AuteurDuGeste;
import com.qualiapproche.contexte.pip.service.DecisionsDuCircuitPI;
import com.qualiapproche.contexte.service.ActionEnjeuService;
import com.qualiapproche.contexte.service.DecisionsDuCircuit;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/**
 * Les décisions du moteur qui reviennent au registre des enjeux, sur un enjeu ou sur une
 * action de son plan. Un rappel d'une autre famille est écarté.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RappelsDuCircuit {

    static final String ENJEU = "ENJEU";
    static final String ACTION_ENJEU = "ACTION_ENJEU";
    static final String PI_QUALIFICATION = "PI_QUALIFICATION";
    static final String PI_REVUE = "PI_REVUE";
    static final String PI_CONFLIT = "PI_CONFLIT";

    private final DecisionsDuCircuit decisions;
    private final DecisionsDuCircuitPI decisionsPI;
    private final ActionEnjeuService actions;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.RAPPELS_CONTEXTE)
    public void surMessage(Message message) {
        lecteur.lire(message, RappelDuCircuit.class).ifPresent(rappel -> recevoir(rappel, lecteur.identifiant(message)));
    }

    public void recevoir(RappelDuCircuit rappel, String identifiant) {
        if (rappel.getTypeRessource() == null || rappel.getRessourceId() == null) {
            log.error("Rappel {} écarté : type de ressource ou identifiant absent.", identifiant);
            return;
        }
        boolean surUneAction = ACTION_ENJEU.equalsIgnoreCase(rappel.getTypeRessource());
        boolean surUnEnjeu = ENJEU.equalsIgnoreCase(rappel.getTypeRessource());
        boolean surUnePI = PI_QUALIFICATION.equalsIgnoreCase(rappel.getTypeRessource())
                || PI_REVUE.equalsIgnoreCase(rappel.getTypeRessource())
                || PI_CONFLIT.equalsIgnoreCase(rappel.getTypeRessource());
        if (!surUneAction && !surUnEnjeu && !surUnePI) {
            log.warn("Rappel ignoré : le type {} ne relève pas de contexte-service.", rappel.getTypeRessource());
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        Map<String, Object> contenu = rappel.getContenu() == null ? Map.of() : rappel.getContenu();
        String etat = texte(contenu.get("etatCode"));
        String decision = texte(contenu.get("decision"));
        String commentaire = texte(contenu.get("comments"));
        Map<String, Object> champs = champs(contenu.get("fields"));
        AuteurDuGeste.pour(rappel.getAuteurId(), rappel.getAuteurNom(), () -> {
            if (surUneAction) {
                actions.surDecision(rappel.getRessourceId(), etat, decision, commentaire, champs);
            } else if (surUnePI) {
                if (etat == null && "EN_COURS".equals(texte(contenu.get("status")))) {
                    // Étape introuvable au moteur : sans état, on croirait à tort le circuit achevé.
                    log.warn("Rappel {} écarté : l'étape atteinte par la fiche {} est inconnue.", identifiant, rappel.getRessourceId());
                    return;
                }
                // La nature de la décision, non son code : l'administrateur renomme les actions à sa guise.
                String nature = texte(contenu.get("natureDecision"));
                decisionsPI.appliquer(rappel.getRessourceId(), rappel.getTypeRessource(),
                        etat, nature == null ? decision : nature, commentaire, champs);
            } else {
                decisions.appliquer(rappel.getRessourceId(), etat, decision, commentaire, champs);
            }
        });
    }

    /** Les champs saisis sur la transition, par nom ; vides s'ils manquent ou sont illisibles. */
    private static Map<String, Object> champs(Object valeur) {
        Map<String, Object> champs = new HashMap<>();
        if (valeur instanceof Map<?, ?> brut) {
            brut.forEach((nom, contenu) -> champs.put(String.valueOf(nom), contenu));
        }
        return champs;
    }

    private static String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }
}
