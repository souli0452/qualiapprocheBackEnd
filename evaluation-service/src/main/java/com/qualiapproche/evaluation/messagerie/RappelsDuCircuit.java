package com.qualiapproche.evaluation.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RappelDuCircuit;
import com.qualiapproche.common.utils.AuteurDuGeste;
import com.qualiapproche.evaluation.service.CircuitsDeLAudit;
import com.qualiapproche.evaluation.service.DecisionDuCircuit;
import com.qualiapproche.evaluation.service.DemandeDeModificationService;
import com.qualiapproche.evaluation.service.ProgrammeAuditService;
import com.qualiapproche.evaluation.service.RapportGlobalService;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

/** Les décisions du moteur qui reviennent au module Audit : programmes, leurs modifications, rapports. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RappelsDuCircuit {

    private static final Set<String> FAMILLES = Set.of(CircuitsDeLAudit.PROGRAMME, CircuitsDeLAudit.MODIFICATION,
            CircuitsDeLAudit.RAPPORT);

    private final ProgrammeAuditService programmes;
    private final DemandeDeModificationService demandes;
    private final RapportGlobalService rapports;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.RAPPELS_EVALUATION)
    public void surMessage(Message message) {
        lecteur.lire(message, RappelDuCircuit.class).ifPresent(rappel -> recevoir(rappel, lecteur.identifiant(message)));
    }

    public void recevoir(RappelDuCircuit rappel, String identifiant) {
        if (rappel.getTypeRessource() == null || rappel.getRessourceId() == null) {
            log.error("Rappel {} écarté : type de ressource ou identifiant absent.", identifiant);
            return;
        }
        String famille = rappel.getTypeRessource().toUpperCase();
        if (!FAMILLES.contains(famille)) {
            log.warn("Rappel ignoré : le type {} ne relève pas d'evaluation-service.", rappel.getTypeRessource());
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        Map<String, Object> contenu = rappel.getContenu() == null ? Map.of() : rappel.getContenu();
        DecisionDuCircuit decision = new DecisionDuCircuit(texte(contenu.get("status")), texte(contenu.get("statusName")),
                texte(contenu.get("natureDecision")), texte(contenu.get("comments")), rappel.getAuteurId(), rappel.getAuteurNom());
        AuteurDuGeste.pour(rappel.getAuteurId(), rappel.getAuteurNom(), () -> {
            switch (famille) {
                case CircuitsDeLAudit.PROGRAMME -> programmes.surDecision(rappel.getRessourceId(), decision);
                case CircuitsDeLAudit.MODIFICATION -> demandes.surDecision(rappel.getRessourceId(), decision);
                default -> rapports.surDecision(rappel.getRessourceId(), decision);
            }
        });
    }

    private static String texte(Object valeur) {
        return valeur == null || valeur.toString().isBlank() ? null : valeur.toString().strip();
    }
}
