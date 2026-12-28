package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.service.Journal;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Ce qu'une décision du moteur change à la fiche PI : le statut.
 * Modèle : {@link com.qualiapproche.contexte.service.DecisionsDuCircuit}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DecisionsDuCircuitPI {

    /** Codes d'état des étapes du circuit PI (WorkflowDataInitializer du moteur). */
    static final String PI_ANALYSE = "PI_ANALYSE";
    static final String PI_VALIDATION = "PI_VALIDATION";

    /** La nature d'une décision qui refuse, quel que soit le code donné à l'action. */
    private static final String REFUS = "REJETE";

    private final PartieInteresseeRepository depot;
    private final NotificationPIService notifications;
    private final ConfigurationPIPService configService;
    private final Journal journal;

    /**
     * Applique une décision déjà prise au moteur. {@code decision} en est la nature, {@code etat}
     * l'étape atteinte, absente quand le circuit s'achève. La PI inconnue ou l'état illisible sont
     * signalés sans échouer : relivrer le message n'y changerait rien.
     */
    @Transactional
    public void appliquer(UUID piId, String typeRessource, String etat, String decision,
                          String commentaire, Map<String, Object> champs) {
        PartieInteressee pi = depot.findById(piId).orElse(null);
        if (pi == null) {
            log.warn("Rappel du circuit pour une PI inconnue : {}.", piId);
            return;
        }
        boolean refus = etat == null && REFUS.equalsIgnoreCase(decision);
        StatutPI suivant = statutSuivant(pi, typeRessource, etat, refus);
        if (suivant == null) {
            log.debug("PI {} : état « {} » (type {}) sans statut correspondant, fiche inchangée.",
                    pi.getReference(), etat, typeRessource);
            return;
        }
        StatutPI avant = pi.getStatut();
        // Achevé sans changer le statut, un circuit de revue repousse quand même l'échéance.
        if (suivant == avant && etat != null) {
            return;
        }
        pi.setStatut(suivant);
        if (suivant == StatutPI.REJETEE) {
            pi.setMotifRejet(PartieInteresseeService.motif(commentaire));
        }
        // Date de prochaine revue à partir de la config lors de la validation finale
        if (etat == null && suivant.qualifie()) {
            pi.setDateProchainerRevue(configService.reglages(pi.getDirectionId()).prochaineRevue(pi.getPertinence()));
        }
        depot.save(pi);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.DECISION, "statut", avant,
                Saisie.texte(commentaire) == null ? suivant : suivant + " — " + commentaire.strip());
        if (suivant != avant) {
            notifications.notifierChangementStatut(pi, suivant);
        }
    }

    private static StatutPI statutSuivant(PartieInteressee pi, String typeRessource, String etat, boolean refus) {
        if (WorkflowPIFacade.TYPE_PI.equals(typeRessource)) {
            if (refus) {
                return StatutPI.REJETEE;
            }
            if (etat == null) {
                return qualification(pi);
            }
            if (PI_VALIDATION.equalsIgnoreCase(etat)) {
                return StatutPI.A_VALIDER;
            }
            if (PI_ANALYSE.equalsIgnoreCase(etat)) {
                return StatutPI.EN_ANALYSE;
            }
        }
        if (WorkflowPIFacade.TYPE_PI_REVUE.equals(typeRessource)) {
            if (etat == null) {
                return pi.getPertinence() == null ? null : StatutPI.selon(pi.getPertinence());
            }
            return StatutPI.A_REEXAMINER;
        }
        // PI_CONFLIT : le conflit ne change pas le statut de la fiche.
        return null;
    }

    /**
     * Le statut d'une fiche dont le circuit s'achève. Validée sans avoir été évaluée — un circuit
     * recomposé peut le permettre —, elle revient à l'analyse au lieu de rester bloquée « à valider ».
     */
    private static StatutPI qualification(PartieInteressee pi) {
        if (pi.getPertinence() == null) {
            log.warn("PI {} : circuit achevé sans évaluation de pertinence, la fiche revient à l'analyse.", pi.getReference());
            return StatutPI.EN_ANALYSE;
        }
        return StatutPI.selon(pi.getPertinence());
    }
}
