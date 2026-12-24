package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.EvaluationDto;
import com.qualiapproche.contexte.dto.EvaluationSaisie;
import com.qualiapproche.contexte.dto.SimulationDto;
import com.qualiapproche.contexte.dto.SimulationSaisie;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Evaluation;
import com.qualiapproche.contexte.entities.MethodeEvaluation;
import com.qualiapproche.contexte.entities.NoteCritere;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatPropose;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeMethode;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.EvaluationRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** L'évaluation de la pertinence d'un enjeu, par son responsable. */
@Service
@RequiredArgsConstructor
public class EvaluationService {

    private static final int JUSTIFICATION_MIN = 30;
    private static final int TEXTE_MAX = 2000;

    private final EvaluationRepository depot;
    private final EnjeuRepository enjeux;
    private final EnjeuService registre;
    private final AccesAuxEnjeux acces;
    private final ParametrageService parametrage;
    private final Journal journal;
    private final RevueRepository revues;

    @Transactional(readOnly = true)
    public List<EvaluationDto> historique(UUID enjeuId) {
        return depot.findAllByEnjeuIdOrderByCreatedAtDesc(acces.exiger(enjeuId).getId()).stream().map(EvaluationDto::de).toList();
    }

    /** Le score et ce qu'il propose, pendant la saisie des notes ; rien n'est enregistré. */
    @Transactional
    public SimulationDto simuler(SimulationSaisie saisie) {
        MethodeEvaluation methode = parametrage.methodeActive(DirectionCourante.exiger());
        BigDecimal score = Cotation.score(Cotation.noter(methode, saisie.notes()));
        ResultatPropose resultat = Cotation.resultat(methode, score);
        NiveauPertinence decision = saisie.decision() != null ? saisie.decision()
                : resultat == ResultatPropose.PERTINENT ? NiveauPertinence.PERTINENT : NiveauPertinence.NON_PERTINENT;
        return new SimulationDto(methode.getNumero(), score, resultat,
                Cotation.priorite(methode, score, decision, saisie.tendance()));
    }

    @Transactional
    public EnjeuDto evaluer(UUID enjeuId, EvaluationSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        if (!AccesAuxEnjeux.SOUS_EXAMEN.contains(enjeu.getStatut())) {
            throw Saisie.conflit("La pertinence s'évalue à l'étape d'évaluation ou pendant une revue : "
                    + "l'enjeu est « " + enjeu.getStatut().libelle() + " ».");
        }
        if (enjeu.isRevueSoumise()) {
            throw Saisie.conflit("La revue est soumise : l'évaluation ne change plus avant sa validation.");
        }
        if (!acces.evaluable(enjeu)) {
            throw new BusinessException("Seul le responsable de l'enjeu peut l'évaluer.", HttpStatus.FORBIDDEN);
        }
        if (saisie.decision() == null) {
            throw Saisie.refus("Décidez si l'enjeu est pertinent ou non : la cotation propose, elle ne décide pas.");
        }
        ConfigurationEnjeux reglages = parametrage.reglages(enjeu.getDirectionId());
        Evaluation evaluation = new Evaluation();
        evaluation.setDirectionId(enjeu.getDirectionId());
        evaluation.setEnjeuId(enjeu.getId());
        Revue revue = enjeu.getStatut() != StatutEnjeu.A_REEXAMINER ? null
                : revues.findByEnjeuIdAndDateClotureIsNull(enjeuId).orElse(null);
        evaluation.setRevueId(revue == null ? null : revue.getId());
        evaluation.setMethode(saisie.methode() != null ? saisie.methode() : reglages.getMethodeDefaut());
        evaluation.setDecision(saisie.decision());
        evaluation.setJustification(Saisie.borne(Saisie.motive(saisie.justification(), JUSTIFICATION_MIN, "La justification"),
                TEXTE_MAX, "La justification"));
        if (evaluation.getMethode() == TypeMethode.PONDEREE) {
            coter(evaluation, saisie, enjeu.getTendance());
        }
        fixerLaPriorite(evaluation, saisie);
        Evaluation enregistree = depot.save(evaluation);
        if (revue != null) {
            revue.setEvaluationId(enregistree.getId());
            revues.save(revue);
        }
        Map<String, Object> avant = enjeu.releve();
        reporter(enregistree, enjeu, reglages);
        Enjeu evalue = enjeux.save(enjeu);
        journal.modifications(EnjeuService.objet(evalue), avant, evalue.releve());
        journal.action(EnjeuService.objet(evalue), ActionJournal.EVALUATION, "niveauPertinence", null, resume(enregistree));
        registre.informerLeCircuit(evalue);
        return registre.versDto(evalue);
    }

    private void coter(Evaluation evaluation, EvaluationSaisie saisie, Tendance tendance) {
        MethodeEvaluation methode = parametrage.methodeActive(evaluation.getDirectionId());
        List<NoteCritere> notes = Cotation.noter(methode, saisie.notes());
        BigDecimal score = Cotation.score(notes);
        evaluation.setVersionMethode(methode.getNumero());
        evaluation.setNotes(new ArrayList<>(notes));
        evaluation.setScore(score);
        evaluation.setResultatPropose(Cotation.resultat(methode, score));
        evaluation.setPrioriteProposee(Cotation.priorite(methode, score, saisie.decision(), tendance));
        if (Cotation.ecart(evaluation.getResultatPropose(), saisie.decision())) {
            String motif = Saisie.borne(saisie.motifEcart(), TEXTE_MAX, "Le motif d'écart");
            if (motif == null) {
                throw Saisie.refus("La cotation propose « " + evaluation.getResultatPropose().libelle() + " » (" + score
                        + ") : dites pourquoi la décision s'en écarte.");
            }
            evaluation.setMotifEcart(motif);
        }
    }

    /** Sans cotation, l'évaluateur choisit la priorité ; avec elle, il ne s'en écarte qu'en le motivant (RG-ENJ-025). */
    private static void fixerLaPriorite(Evaluation evaluation, EvaluationSaisie saisie) {
        if (saisie.decision() != NiveauPertinence.PERTINENT) {
            return;
        }
        Priorite retenue = saisie.priorite() != null ? saisie.priorite() : evaluation.getPrioriteProposee();
        if (retenue == null) {
            throw Saisie.refus("Choisissez la priorité de l'enjeu.");
        }
        if (evaluation.getPrioriteProposee() != null && retenue != evaluation.getPrioriteProposee()) {
            String motif = Saisie.borne(saisie.motifPriorite(), TEXTE_MAX, "Le motif de la priorité");
            if (motif == null) {
                throw Saisie.refus("La priorité proposée est « " + evaluation.getPrioriteProposee().libelle()
                        + " » : dites pourquoi vous en retenez une autre.");
            }
            evaluation.setMotifPriorite(motif);
        }
        evaluation.setPriorite(retenue);
    }

    /** Recopie l'évaluation sur la fiche. La fréquence de revue suit la priorité, sauf si elle a été choisie. */
    private static void reporter(Evaluation evaluation, Enjeu enjeu, ConfigurationEnjeux reglages) {
        boolean parDefaut = enjeu.getFrequenceMois() == null || enjeu.getNiveauPertinence() != null
                && enjeu.getFrequenceMois() == reglages.frequence(enjeu.getPriorite());
        enjeu.setNiveauPertinence(evaluation.getDecision());
        enjeu.setScore(evaluation.getScore());
        enjeu.setJustification(evaluation.getJustification());
        enjeu.setPriorite(evaluation.getPriorite());
        if (parDefaut) {
            enjeu.setFrequenceMois(reglages.frequence(evaluation.getPriorite()));
        }
    }

    private static String resume(Evaluation e) {
        return e.getDecision().libelle() + (e.getScore() == null ? "" : " (" + e.getScore() + ")")
                + (e.getPriorite() == null ? "" : ", priorité " + e.getPriorite().libelle().toLowerCase(Locale.ROOT))
                + (e.getMotifEcart() == null ? "" : " — écart : " + e.getMotifEcart());
    }
}
