package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.EvalPertinenceSaisie;
import com.qualiapproche.contexte.pip.dto.EvaluationPertinenceDto;
import com.qualiapproche.contexte.pip.dto.NoteCritereDto;
import com.qualiapproche.contexte.pip.dto.PICreationSaisie;
import com.qualiapproche.contexte.pip.dto.PIModificationSaisie;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeDto;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import com.qualiapproche.contexte.pip.entities.EvaluationPertinence;
import com.qualiapproche.contexte.pip.entities.NoteCritere;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.event.PIStatutChangeEvent;
import com.qualiapproche.contexte.pip.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.pip.repository.EvaluationPertinenceRepository;
import com.qualiapproche.contexte.pip.repository.NoteCritereRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.context.ApplicationEventPublisher;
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
    private final ApplicationEventPublisher events;

    public PartieInteresseeService(PartieInteresseeRepository piRepo,
                                   EvaluationPertinenceRepository evalRepo,
                                   NoteCritereRepository noteRepo,
                                   CriterePertinenceRepository critereRepo,
                                   NumerotationPI numerotation,
                                   CalculPertinence calcul,
                                   ApplicationEventPublisher events) {
        this.piRepo = piRepo;
        this.evalRepo = evalRepo;
        this.noteRepo = noteRepo;
        this.critereRepo = critereRepo;
        this.numerotation = numerotation;
        this.calcul = calcul;
        this.events = events;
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
                .nature(saisie.nature())
                .secteurActivite(saisie.secteurActivite())
                .pays(saisie.pays())
                .siteWeb(saisie.siteWeb())
                .coordonnees(saisie.coordonnees())
                .interlocuteur(saisie.interlocuteur())
                .confidentiel(saisie.confidentiel())
                .statut(StatutPI.BROUILLON)
                .archive(false)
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
        PartieInteressee saved = piRepo.save(pi);
        events.publishEvent(new PIStatutChangeEvent(saved.getId(), saved.getReference(),
                saved.getDenomination(), StatutPI.EN_ANALYSE, saved.getResponsableId(), null));
        return PartieInteresseeDto.de(saved);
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

        EvaluationPertinence eval = EvaluationPertinence.builder()
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .dateEvaluation(saisie.dateEvaluation())
                .score(resultat.score().intValue())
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

        pi.setPouvoir(saisie.noteInfluence());
        pi.setInteret(saisie.noteInteret());
        pi.qualifier(resultat.score(), resultat.pertinenteDeDroit());
        piRepo.save(pi);

        List<NoteCritereDto> noteDtos = notesEntites.stream().map(NoteCritereDto::de).collect(Collectors.toList());
        return EvaluationPertinenceDto.de(eval, noteDtos);
    }

    @Transactional
    public PartieInteresseeDto valider(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        if (pi.getStatut() != StatutPI.A_VALIDER) {
            throw new BusinessException("La partie intéressée doit être en attente de validation", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        StatutPI nouveauStatut;
        Pertinence p = pi.getPertinence();
        if (p == Pertinence.PERTINENTE) {
            nouveauStatut = StatutPI.PERTINENTE;
        } else if (p == Pertinence.A_REEXAMINER) {
            nouveauStatut = StatutPI.A_REEXAMINER;
        } else {
            nouveauStatut = StatutPI.NON_PERTINENTE;
        }
        pi.setStatut(nouveauStatut);
        PartieInteressee saved = piRepo.save(pi);
        events.publishEvent(new PIStatutChangeEvent(saved.getId(), saved.getReference(),
                saved.getDenomination(), nouveauStatut, saved.getResponsableId(), null));
        return PartieInteresseeDto.de(saved);
    }

    @Transactional
    public PartieInteresseeDto rejeter(UUID id, String motif) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        pi.setStatut(StatutPI.REJETEE);
        pi.setMotifRejet(motif);
        PartieInteressee saved = piRepo.save(pi);
        events.publishEvent(new PIStatutChangeEvent(saved.getId(), saved.getReference(),
                saved.getDenomination(), StatutPI.REJETEE, saved.getResponsableId(), null));
        return PartieInteresseeDto.de(saved);
    }

    @Transactional
    public PartieInteresseeDto archiver(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        pi.setArchive(true);
        return PartieInteresseeDto.de(piRepo.save(pi));
    }

    private PartieInteressee trouver(UUID id, UUID directionId) {
        return piRepo.findById(id)
                .filter(pi -> directionId.equals(pi.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
    }
}
