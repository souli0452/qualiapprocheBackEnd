package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.dto.EvaluationEfficaciteDto;
import com.qualiapproche.contexte.dto.EvaluationEfficaciteSaisie;
import com.qualiapproche.contexte.dto.PlanSaisie;
import com.qualiapproche.contexte.dto.PlanTraitementDto;
import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.entities.Preuve;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.repository.EvaluationEfficaciteRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Le plan de traitement d'un enjeu et l'évaluation de son efficacité. */
@Service
@RequiredArgsConstructor
public class PlanTraitementService {

    /** Au-delà, la direction est alertée et la stratégie est à revoir (RG-ENJ-159). */
    static final int BOUCLES_AVANT_ALERTE = 2;

    private static final int COURT_MAX = 500;
    private static final int UNITE_MAX = 30;
    private static final int VALEUR_MAX = 100;
    private static final int TEXTE_MAX = 2000;

    private final PlanTraitementRepository depot;
    private final EvaluationEfficaciteRepository evaluations;
    private final LectureDuTraitement lecture;
    private final AccesAuxEnjeux acces;
    private final EnjeuService enjeux;
    private final ParametrageService parametrage;
    private final Preuves preuves;
    private final PresentationDesActions presentation;
    private final CircuitDesEnjeux circuit;
    private final Journal journal;

    @Transactional
    public PlanTraitementDto lire(UUID enjeuId) {
        return versDto(acces.exiger(enjeuId));
    }

    /** Choisit la stratégie et fixe l'objectif du plan, à l'évaluation de l'enjeu ou pendant son traitement. */
    @Transactional
    public PlanTraitementDto definir(UUID enjeuId, PlanSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        acces.exigerDePouvoirPlanifier(enjeu);
        if (saisie.strategie() == null) {
            throw Saisie.refus("Choisissez la stratégie de réponse à l'enjeu.");
        }
        if (enjeu.getStatut() == StatutEnjeu.EN_TRAITEMENT && saisie.strategie() == StrategieReponse.SURVEILLER) {
            throw Saisie.conflit("Le traitement est engagé : annulez ses actions plutôt que de passer à « Surveiller seulement ».");
        }
        PlanTraitement plan = depot.findByEnjeuId(enjeuId).orElseGet(() -> {
            PlanTraitement nouveau = new PlanTraitement();
            nouveau.setEnjeuId(enjeuId);
            nouveau.setDirectionId(enjeu.getDirectionId());
            return nouveau;
        });
        Map<String, Object> avant = plan.releve();
        plan.setStrategie(saisie.strategie());
        plan.setJustificationStrategie(Saisie.borne(saisie.justificationStrategie(), TEXTE_MAX, "La justification de la stratégie"));
        plan.setObjectif(Saisie.borne(saisie.objectif(), COURT_MAX, "L'objectif du plan"));
        plan.setCritereEfficacite(Saisie.borne(saisie.critereEfficacite(), COURT_MAX, "Le critère d'efficacité du plan"));
        plan.setValeurCible(saisie.valeurCible());
        plan.setUnite(Saisie.borne(saisie.unite(), UNITE_MAX, "L'unité"));
        plan.setDateEvaluationPrevue(saisie.dateEvaluationPrevue());
        PlanTraitement enregistre = depot.save(plan);
        journal.modifications(EnjeuService.objet(enjeu), avant, enregistre.releve());
        enjeux.informerLeCircuit(enjeu);
        return versDto(enjeu);
    }

    /** Enregistre une évaluation du plan ; elle s'ajoute aux précédentes, et une preuve doit l'appuyer (RG-ENJ-159). */
    @Transactional
    public PlanTraitementDto evaluer(UUID enjeuId, EvaluationEfficaciteSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        PlanTraitement plan = exigerEvaluable(enjeu);
        if (saisie.resultat() == null) {
            throw Saisie.refus("Dites si le plan est efficace, partiellement efficace ou non efficace.");
        }
        EvaluationEfficacite evaluation = new EvaluationEfficacite();
        evaluation.setDirectionId(enjeu.getDirectionId());
        evaluation.setEnjeuId(enjeuId);
        evaluation.setBoucle(plan.getNbBoucles());
        evaluation.setResultat(saisie.resultat());
        evaluation.setValeurMesuree(Saisie.obligatoire(saisie.valeurMesuree(), VALEUR_MAX, "La valeur mesurée"));
        evaluation.setConstat(Saisie.obligatoire(saisie.constat(), TEXTE_MAX, "Le constat"));
        EvaluationEfficacite enregistree = evaluations.save(evaluation);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.EVALUATION, "efficaciteDuPlan", null,
                enregistree.getResultat().libelle() + " — " + enregistree.getValeurMesuree());
        enjeux.informerLeCircuit(enjeu);
        return versDto(enjeu);
    }

    @Transactional
    public PreuveDto joindre(UUID enjeuId, UUID evaluationId, MultipartFile fichier) {
        Enjeu enjeu = acces.exiger(enjeuId);
        exigerEvaluable(enjeu);
        exigerEvaluation(enjeuId, evaluationId);
        Preuve preuve = preuves.deposer(fichier, evaluationId, enjeu.getReference());
        enjeux.informerLeCircuit(enjeu);
        return PreuveDto.de(preuve);
    }

    @Transactional(readOnly = true)
    public Preuve preuve(UUID enjeuId, UUID evaluationId, UUID preuveId) {
        acces.exiger(enjeuId);
        exigerEvaluation(enjeuId, evaluationId);
        return preuves.exiger(evaluationId, preuveId);
    }

    /** L'évaluation part au responsable qualité : elle est figée jusqu'à sa décision. */
    @Transactional
    public void soumettre(UUID enjeuId) {
        depot.findByEnjeuId(enjeuId).ifPresent(plan -> {
            plan.setEvaluationSoumise(true);
            depot.save(plan);
        });
    }

    /** Une nouvelle boucle commence : il y faut de nouvelles actions, et à la deuxième la direction est alertée. */
    @Transactional
    public void relancer(Enjeu enjeu) {
        depot.findByEnjeuId(enjeu.getId()).ifPresent(plan -> {
            plan.setNbBoucles(plan.getNbBoucles() + 1);
            plan.setEvaluationSoumise(false);
            depot.save(plan);
            int relances = plan.getNbBoucles() - plan.getBoucleInitiale();
            if (relances >= BOUCLES_AVANT_ALERTE) {
                circuit.demanderUnCourriel(enjeu.getId(), "enjeuPlanNonEfficace", "DIRECTION,RESPONSABLE_QUALITE", "@RESPONSABLE",
                        "Le traitement de l'enjeu " + enjeu.getReference() + " a été relancé " + relances
                                + " fois sans que son plan soit efficace.");
            }
        });
    }

    /**
     * Une revue relance le traitement : un nouveau cycle commence, distinct des boucles du précédent.
     * Si rien n'a encore été engagé sur ce plan, c'est son premier cycle, et rien ne change.
     */
    @Transactional
    public void recommencer(Enjeu enjeu) {
        EtatDuTraitement etat = lecture.de(enjeu.getId());
        PlanTraitement plan = etat.plan();
        if (plan == null || etat.actions().stream().allMatch(a -> a.getStatut() == StatutAction.BROUILLON)) {
            return;
        }
        plan.setNbBoucles(plan.getNbBoucles() + 1);
        plan.setBoucleInitiale(plan.getNbBoucles());
        plan.setEvaluationSoumise(false);
        depot.save(plan);
    }

    private PlanTraitement exigerEvaluable(Enjeu enjeu) {
        PlanTraitement plan = depot.findByEnjeuId(enjeu.getId())
                .orElseThrow(() -> Saisie.conflit("Cet enjeu n'a pas de plan de traitement à évaluer."));
        if (enjeu.getStatut() != StatutEnjeu.A_EVALUER_EFFICACITE) {
            throw Saisie.conflit("L'efficacité du plan s'évalue une fois toutes ses actions terminées : l'enjeu est « "
                    + enjeu.getStatut().libelle() + " ».");
        }
        if (plan.isEvaluationSoumise()) {
            throw Saisie.conflit("L'évaluation du plan est déjà soumise au responsable qualité.");
        }
        if (!acces.conduit(enjeu)) {
            throw new BusinessException("Seul le responsable de l'enjeu évalue l'efficacité de son plan.", HttpStatus.FORBIDDEN);
        }
        return plan;
    }

    private void exigerEvaluation(UUID enjeuId, UUID evaluationId) {
        evaluations.findById(evaluationId).filter(e -> enjeuId.equals(e.getEnjeuId()))
                .orElseThrow(() -> Saisie.introuvable("Aucune évaluation ne porte cet identifiant : " + evaluationId));
    }

    private PlanTraitementDto versDto(Enjeu enjeu) {
        EtatDuTraitement etat = lecture.de(enjeu.getId());
        PlanTraitement plan = etat.plan();
        List<String> manquants = enjeu.getNiveauPertinence() == NiveauPertinence.NON_PERTINENT
                // Pendant une revue, c'est elle qui dit ce qu'il manque.
                || enjeu.getStatut() == StatutEnjeu.A_REEXAMINER ? List.of()
                : ControleDuPlan.manquants(enjeu, etat);
        boolean modifiable = acces.planifiable(enjeu);
        if (plan == null) {
            return new PlanTraitementDto(enjeu.getId(), null, null, false, null, null, null, null, null, null, 0,
                    BigDecimal.ZERO, BigDecimal.ZERO, false, 0, 0, List.of(), List.of(), manquants, modifiable, false);
        }
        ConfigurationEnjeux reglages = parametrage.reglages(enjeu.getDirectionId());
        List<EvaluationEfficaciteDto> passees = evaluations.findAllByEnjeuIdOrderByCreatedAtDesc(enjeu.getId()).stream()
                .map(e -> EvaluationEfficaciteDto.de(e, preuves.de(e.getId()).stream().map(PreuveDto::de).toList())).toList();
        LocalDate jour = LocalDate.now();
        return new PlanTraitementDto(enjeu.getId(), plan.getStrategie(), plan.getStrategie().libelle(),
                !plan.getStrategie().convientA(enjeu.getSens()), plan.getJustificationStrategie(), plan.getObjectif(),
                plan.getCritereEfficacite(), plan.getValeurCible(), plan.getUnite(), plan.getDateEvaluationPrevue(),
                plan.getNbBoucles(), etat.budgetEstime(), etat.budgetConsomme(),
                etat.budgetEstime().compareTo(reglages.getSeuilBudgetArbitrage()) > 0, etat.avancement(),
                etat.actions().stream().filter(a -> a.enRetard(jour)).count(),
                presentation.toutes(etat.actions(), Map.of(enjeu.getId(), enjeu)), passees, manquants, modifiable,
                enjeu.getStatut() == StatutEnjeu.A_EVALUER_EFFICACITE && !plan.isEvaluationSoumise() && acces.conduit(enjeu));
    }
}
