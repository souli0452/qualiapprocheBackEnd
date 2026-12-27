package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * Ce qu'une décision du moteur change à la fiche PI : le statut.
 * Modèle : {@link com.qualiapproche.contexte.service.DecisionsDuCircuit} (C3).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DecisionsDuCircuitPI {

    /** Codes d'état des étapes du circuit PI (WorkflowDataInitializer du moteur). */
    static final String PI_ANALYSE = "PI_ANALYSE";
    static final String PI_VALIDATION = "PI_VALIDATION";

    private final PartieInteresseeRepository depot;
    private final NotificationPIService notifications;
    private final ConfigurationPIPService configService;

    /**
     * Applique une décision déjà prise au moteur. La PI inconnue ou l'état illisible sont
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
        StatutPI suivant = statutSuivant(pi, typeRessource, etat);
        if (suivant == null) {
            log.debug("PI {} : état « {} » (type {}) sans statut correspondant, fiche inchangée.",
                    pi.getReference(), etat, typeRessource);
            return;
        }
        if (suivant == pi.getStatut()) {
            return;
        }
        pi.setStatut(suivant);
        // L3 — date de prochaine revue à partir de la config lors de la validation finale
        if (suivant == StatutPI.PERTINENTE || suivant == StatutPI.A_REEXAMINER
                || suivant == StatutPI.NON_PERTINENTE) {
            if (pi.getPertinence() != null) {
                ConfigurationPIPService.Reglages r = configService.reglages(pi.getDirectionId());
                pi.setDateProchainerRevue(prochainerRevue(pi.getPertinence(), r));
            }
        }
        depot.save(pi);
        notifications.notifierChangementStatut(pi, suivant);
    }

    private static StatutPI statutSuivant(PartieInteressee pi, String typeRessource, String etat) {
        if (WorkflowPIFacade.TYPE_PI.equals(typeRessource)) {
            if (etat == null) {
                return statutFinalSelonPertinence(pi);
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
                return statutFinalSelonPertinence(pi);
            }
            return StatutPI.A_REEXAMINER;
        }
        // PI_CONFLIT : le conflit ne change pas le statut de la fiche.
        return null;
    }

    private static LocalDate prochainerRevue(Pertinence pertinence, ConfigurationPIPService.Reglages r) {
        return LocalDate.now().plusMonths(switch (pertinence) {
            case PERTINENTE -> r.freqHauteMois();
            case A_REEXAMINER -> r.freqStandardMois();
            case NON_PERTINENTE -> r.freqNonPertinenteMois();
        });
    }

    private static StatutPI statutFinalSelonPertinence(PartieInteressee pi) {
        Pertinence p = pi.getPertinence();
        if (p == null) {
            return null;
        }
        return switch (p) {
            case PERTINENTE -> StatutPI.PERTINENTE;
            case A_REEXAMINER -> StatutPI.A_REEXAMINER;
            case NON_PERTINENTE -> StatutPI.NON_PERTINENTE;
        };
    }
}
