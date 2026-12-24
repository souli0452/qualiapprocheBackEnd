package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.PertinenceValidee;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Ce qu'une décision du circuit change à la fiche : le statut, le responsable, la prochaine revue. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DecisionsDuCircuit {

    /** Les codes de transition du circuit ENJEU ({@code WorkflowDataInitializer} du moteur). */
    static final String VALIDER = "VALIDER_L_ENJEU";
    static final String CONFIRMER = "CONFIRMER_L_ENJEU";
    static final String REJETER = "REJETER_L_ENJEU";
    static final String REAFFECTER = "REAFFECTER_L_ENJEU";

    static final String ENGAGER = "ENGAGER_LE_TRAITEMENT";
    static final String SOUMETTRE_L_EVALUATION = "SOUMETTRE_L_EVALUATION_DU_PLAN";
    static final String CLOTURER = "CLOTURER_LE_TRAITEMENT";
    static final String CLOTURER_MALGRE_TOUT = "CLOTURER_AVEC_JUSTIFICATION";
    static final String RELANCER = "RELANCER_LE_TRAITEMENT";

    /** Ceux du circuit de revue. */
    static final String SOUMETTRE_LA_REVUE = "SOUMETTRE_LA_REVUE";
    static final String VALIDER_LA_REVUE = "VALIDER_LA_REVUE";
    static final String CONFIRMER_LA_REVUE = "CONFIRMER_LA_REVUE";
    static final String RETOURNER_LA_REVUE = "RETOURNER_LA_REVUE";

    /** Les statuts dont les faits dépendent du traitement : y entrer ou en sortir les change. */
    private static final Set<StatutEnjeu> EN_COURS_DE_TRAITEMENT = Set.of(StatutEnjeu.EN_TRAITEMENT, StatutEnjeu.A_EVALUER_EFFICACITE);

    private final EnjeuRepository depot;
    private final EnjeuService enjeux;
    private final ParametrageService parametrage;
    private final Organisme organisme;
    private final CircuitDesEnjeux circuit;
    private final Journal journal;
    private final ActionEnjeuService actions;
    private final PlanTraitementService plans;
    private final RevueService revues;

    /**
     * Applique une décision déjà prise au moteur. L'enjeu inconnu ou l'état illisible sont signalés
     * sans échouer : relivrer le message n'y changerait rien.
     */
    @Transactional
    public void appliquer(UUID enjeuId, String etat, String decision, String commentaire, Map<String, Object> champs) {
        Enjeu enjeu = depot.findById(enjeuId).orElse(null);
        if (enjeu == null) {
            log.warn("Rappel du circuit pour un enjeu inconnu : {}.", enjeuId);
            return;
        }
        String code = decision == null ? "" : decision.strip().toUpperCase(Locale.ROOT);
        StatutEnjeu avant = enjeu.getStatut();
        StatutEnjeu apres = statutApres(enjeu, code, etat);
        if (apres == null) {
            log.warn("Enjeu {} : état « {} » (décision {}) sans statut correspondant, fiche inchangée.",
                    enjeu.getReference(), etat, code);
            return;
        }
        enjeu.setStatut(apres);
        // Quitter le réexamen, c'est avoir validé la revue — qu'elle s'arrête là ou relance un traitement.
        Revue revue = avant == StatutEnjeu.A_REEXAMINER && apres != avant ? revues.enCours(enjeuId).orElse(null) : null;
        boolean valide = revue != null || StatutEnjeu.VALIDES.contains(apres);
        if (valide) {
            mettreSousSurveillance(enjeu, revue);
        }
        if (revue != null) {
            revues.clore(enjeu, revue);
        } else if (SOUMETTRE_LA_REVUE.equals(code) || RETOURNER_LA_REVUE.equals(code)) {
            enjeu.setRevueSoumise(SOUMETTRE_LA_REVUE.equals(code));
        }
        if (REAFFECTER.equals(code)) {
            changerDeResponsable(enjeu, champs.get("responsableId"));
        }
        Enjeu enregistre = depot.save(enjeu);
        String observation = observation(code, commentaire, champs);
        if (avant != apres || observation != null) {
            journal.action(EnjeuService.objet(enregistre), ActionJournal.DECISION, "statut", avant,
                    observation == null ? apres : apres + " — " + observation);
        }
        if (valide) {
            circuit.annoncerLaModification(enregistre);
        }
        if (revue != null && ENGAGER.equals(code)) {
            plans.recommencer(enregistre);
        }
        poursuivreLeTraitement(enregistre, code);
        if (avant != apres && (EN_COURS_DE_TRAITEMENT.contains(avant) || EN_COURS_DE_TRAITEMENT.contains(apres))) {
            enjeux.informerLeCircuit(enregistre);
        }
    }

    private void poursuivreLeTraitement(Enjeu enjeu, String decision) {
        switch (decision) {
            case ENGAGER -> actions.engagerLePlan(enjeu);
            case SOUMETTRE_L_EVALUATION -> plans.soumettre(enjeu.getId());
            case RELANCER -> plans.relancer(enjeu);
            default -> { }
        }
    }

    /** Clore un plan imparfait se justifie dans un champ du circuit : c'est ce motif que le journal retient. */
    private static String observation(String decision, String commentaire, Map<String, Object> champs) {
        Object justification = CLOTURER_MALGRE_TOUT.equals(decision) ? champs.get("justificationCloture") : null;
        return justification != null ? Saisie.texte(justification.toString()) : Saisie.texte(commentaire);
    }

    /** Validé, l'enjeu prend la décision que porte sa fiche : le valideur approuve, il ne décide pas à sa place. */
    private static StatutEnjeu statutApres(Enjeu enjeu, String decision, String etat) {
        return switch (decision) {
            case VALIDER, CONFIRMER, VALIDER_LA_REVUE, CONFIRMER_LA_REVUE -> enjeu.getNiveauPertinence() == null ? null
                    : enjeu.getNiveauPertinence() == NiveauPertinence.PERTINENT ? StatutEnjeu.PERTINENT : StatutEnjeu.NON_PERTINENT;
            case REJETER -> StatutEnjeu.REJETE;
            case CLOTURER, CLOTURER_MALGRE_TOUT -> StatutEnjeu.PERTINENT;
            default -> StatutEnjeu.lire(etat);
        };
    }

    /** La prochaine revue se compte de la validation (RG-ENJ-050). */
    private void mettreSousSurveillance(Enjeu enjeu, Revue revue) {
        PertinenceValidee ancienne = PertinenceValidee.de(enjeu, revue);
        if (enjeu.getFrequenceMois() == null) {
            enjeu.setFrequenceMois(parametrage.reglages(enjeu.getDirectionId()).frequence(enjeu.getPriorite()));
        }
        LocalDate jour = LocalDate.now();
        enjeu.setDateDerniereRevue(jour);
        enjeu.setDateProchaineRevue(jour.plusMonths(enjeu.getFrequenceMois()));
        enjeu.setRevueReportee(false);
        enjeu.setRappelDeRevue(null);
        journal.modifications(EnjeuService.objet(enjeu), ancienne.releve(), PertinenceValidee.de(enjeu, null).releve());
    }

    /** Le moteur a déjà fait du nouveau responsable le titulaire : il n'y a que la fiche à accorder. */
    private void changerDeResponsable(Enjeu enjeu, Object designe) {
        String responsable = designe == null ? null : Saisie.texte(designe.toString());
        if (responsable == null || responsable.equals(enjeu.getResponsableId())) {
            return;
        }
        String ancien = enjeu.getResponsableNom();
        enjeu.setResponsableId(responsable);
        enjeu.setResponsableNom(organisme.nomOuRien(responsable));
        journal.action(EnjeuService.objet(enjeu), ActionJournal.MODIFICATION, "responsable", ancien, enjeu.getResponsableNom());
        enjeux.informerLeCircuit(enjeu);
    }
}
