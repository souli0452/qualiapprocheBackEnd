package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.EvalPertinenceSaisie;
import com.qualiapproche.contexte.pip.dto.EvaluationPertinenceDto;
import com.qualiapproche.contexte.pip.dto.NoteCritereDto;
import com.qualiapproche.contexte.pip.dto.NoteSaisie;
import com.qualiapproche.contexte.pip.dto.PICreationSaisie;
import com.qualiapproche.contexte.pip.dto.PIModificationSaisie;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeDto;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import com.qualiapproche.contexte.pip.entities.EvaluationPertinence;
import com.qualiapproche.contexte.pip.entities.NoteCritere;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.QuadrantMendelow;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.pip.repository.EvaluationPertinenceRepository;
import com.qualiapproche.contexte.pip.repository.NoteCritereRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PartieInteresseeService {

    private final PartieInteresseeRepository piRepo;
    private final EvaluationPertinenceRepository evalRepo;
    private final NoteCritereRepository noteRepo;
    private final CriterePertinenceRepository critereRepo;
    private final NumerotationPI numerotation;
    private final CalculPertinence calcul;

    public PartieInteresseeService(PartieInteresseeRepository piRepo,
                                   EvaluationPertinenceRepository evalRepo,
                                   NoteCritereRepository noteRepo,
                                   CriterePertinenceRepository critereRepo,
                                   NumerotationPI numerotation,
                                   CalculPertinence calcul) {
        this.piRepo = piRepo;
        this.evalRepo = evalRepo;
        this.noteRepo = noteRepo;
        this.critereRepo = critereRepo;
        this.numerotation = numerotation;
        this.calcul = calcul;
    }

    @Transactional(readOnly = true)
    public Page<PartieInteresseeResumeDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return piRepo.findByDirectionId(dir, pageable).map(PartieInteresseeResumeDto::de);
    }

    @Transactional(readOnly = true)
    public PartieInteresseeDto lire(UUID id, boolean avecConfidentiel) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        if (pi.isConfidentiel() && !avecConfidentiel) {
            return PartieInteresseeDto.deMasque(pi);
        }
        return PartieInteresseeDto.de(pi);
    }

    @Transactional
    public PartieInteresseeDto creer(PICreationSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        if (piRepo.existsByDenominationIgnoreCaseAndDirectionId(saisie.denomination(), dir)) {
            throw new BusinessException("Une partie intéressée avec cette dénomination existe déjà", HttpStatus.CONFLICT);
        }
        String ref = numerotation.prochainPI();
        PartieInteressee pi = PartieInteressee.builder()
                .reference(ref)
                .denomination(saisie.denomination())
                .acronyme(saisie.acronyme())
                .typePartie(saisie.typePartie())
                .secteurActivite(saisie.secteurActivite())
                .pays(saisie.pays())
                .siteWeb(saisie.siteWeb())
                .coordonnees(saisie.coordonnees())
                .interlocuteur(saisie.interlocuteur())
                .confidentiel(saisie.confidentiel())
                .statut(StatutPI.BROUILLON)
                .pertinenteDeDroit(false)
                .observations(saisie.observations())
                .build();
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    @Transactional
    public PartieInteresseeDto modifier(UUID id, PIModificationSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        if (!pi.peutEtreModifiee()) {
            throw new BusinessException("La partie intéressée ne peut plus être modifiée dans son statut actuel", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        pi.setDenomination(saisie.denomination());
        pi.setAcronyme(saisie.acronyme());
        pi.setSecteurActivite(saisie.secteurActivite());
        pi.setPays(saisie.pays());
        pi.setSiteWeb(saisie.siteWeb());
        pi.setCoordonnees(saisie.coordonnees());
        pi.setInterlocuteur(saisie.interlocuteur());
        pi.setConfidentiel(saisie.confidentiel());
        pi.setObservations(saisie.observations());
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    @Transactional
    public PartieInteresseeDto soumettre(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        if (pi.getStatut() != StatutPI.BROUILLON) {
            throw new BusinessException("Seul un brouillon peut être soumis à l'analyse", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        pi.setStatut(StatutPI.EN_ANALYSE);
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    @Transactional
    public EvaluationPertinenceDto evaluerPertinence(UUID id, EvalPertinenceSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        List<CriterePertinence> criteres = critereRepo.findByDirectionIdAndActifTrueOrderByOrdre(dir);
        if (criteres.isEmpty()) {
            throw new BusinessException("Aucun critère de pertinence actif configuré", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        CalculPertinence.ResultatCalcul resultat = calcul.calculer(criteres, saisie.notes());
        QuadrantMendelow quadrant = QuadrantMendelow.calculer(saisie.noteInfluence(), saisie.noteInteret());

        EvaluationPertinence eval = EvaluationPertinence.builder()
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .dateEvaluation(saisie.dateEvaluation())
                .score(resultat.score())
                .pertinenteDeDroit(resultat.pertinenteDeDroit())
                .noteInfluence(saisie.noteInfluence())
                .noteInteret(saisie.noteInteret())
                .observations(saisie.observations())
                .build();
        eval = evalRepo.save(eval);

        final UUID evalId = eval.getId();
        List<NoteCritere> notesEntites = saisie.notes().stream().map(n -> {
            CriterePertinence c = criteres.stream()
                    .filter(cr -> cr.getId().equals(n.critereId()))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("Critère introuvable: " + n.critereId(), HttpStatus.BAD_REQUEST));
            return NoteCritere.builder()
                    .evaluationPertinenceId(evalId)
                    .critereId(c.getId())
                    .critereCode(c.getCode())
                    .critereLibelle(c.getLibelle())
                    .poids(c.getPoids())
                    .note(n.note())
                    .commentaire(n.commentaire())
                    .build();
        }).collect(Collectors.toList());
        noteRepo.saveAll(notesEntites);

        pi.qualifier(resultat.score(), resultat.pertinenteDeDroit(), quadrant);
        piRepo.save(pi);

        List<NoteCritereDto> noteDtos = notesEntites.stream().map(NoteCritereDto::de).collect(Collectors.toList());
        return EvaluationPertinenceDto.de(eval, noteDtos);
    }

    @Transactional
    public PartieInteresseeDto valider(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        if (pi.getStatut() != StatutPI.A_QUALIFIER && pi.getStatut() != StatutPI.QUALIFIEE) {
            throw new BusinessException("La partie intéressée doit être qualifiée pour être validée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        pi.setStatut(StatutPI.ACTIVE);
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    @Transactional
    public PartieInteresseeDto rejeter(UUID id, String motif) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        pi.setStatut(StatutPI.REJETEE);
        pi.setMotifRejet(motif);
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    @Transactional
    public PartieInteresseeDto archiver(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        pi.setStatut(StatutPI.ARCHIVEE);
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    private PartieInteressee trouver(UUID id, UUID directionId) {
        return piRepo.findById(id)
                .filter(pi -> directionId.equals(pi.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
    }
}
