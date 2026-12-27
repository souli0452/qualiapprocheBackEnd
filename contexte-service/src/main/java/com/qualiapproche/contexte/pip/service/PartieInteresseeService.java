package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.enumeration.ActionJournal;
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
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.integration.PartieInteresseeModifieeEvent;
import com.qualiapproche.contexte.pip.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.pip.repository.EvaluationPertinenceRepository;
import com.qualiapproche.contexte.pip.repository.NoteCritereRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.service.Journal;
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
    private final NotificationPIService notifications;
    private final ConfigurationPIPService configService;
    private final Journal journal;
    private final ApplicationEventPublisher eventPublisher;

    public PartieInteresseeService(PartieInteresseeRepository piRepo,
                                   EvaluationPertinenceRepository evalRepo,
                                   NoteCritereRepository noteRepo,
                                   CriterePertinenceRepository critereRepo,
                                   NumerotationPI numerotation,
                                   CalculPertinence calcul,
                                   NotificationPIService notifications,
                                   ConfigurationPIPService configService,
                                   Journal journal,
                                   ApplicationEventPublisher eventPublisher) {
        this.piRepo = piRepo;
        this.evalRepo = evalRepo;
        this.noteRepo = noteRepo;
        this.critereRepo = critereRepo;
        this.numerotation = numerotation;
        this.calcul = calcul;
        this.notifications = notifications;
        this.configService = configService;
        this.journal = journal;
        this.eventPublisher = eventPublisher;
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
        String ref = numerotation.prochainPI(dir);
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
        PartieInteressee saved = piRepo.save(pi);
        journal.action(new Journal.Objet("PI", saved.getId(), saved.getReference(), dir),
                ActionJournal.CREATION, null, null, null);
        eventPublisher.publishEvent(new PartieInteresseeModifieeEvent(
                saved.getId(), dir, saved.getDenomination(), saved.getStatut().name()));
        return PartieInteresseeDto.de(saved);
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
        PartieInteressee saved = piRepo.save(pi);
        journal.action(new Journal.Objet("PI", saved.getId(), saved.getReference(), dir),
                ActionJournal.MODIFICATION, null, null, null);
        eventPublisher.publishEvent(new PartieInteresseeModifieeEvent(
                saved.getId(), dir, saved.getDenomination(), saved.getStatut().name()));
        return PartieInteresseeDto.de(saved);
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
        notifications.notifierChangementStatut(saved, StatutPI.EN_ANALYSE);
        return PartieInteresseeDto.de(saved);
    }

    @Transactional
    public EvaluationPertinenceDto evaluerPertinence(UUID id, EvalPertinenceSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        if (pi.getStatut() != StatutPI.EN_ANALYSE || pi.isArchive()) {
            throw new BusinessException("L'évaluation n'est possible que sur une fiche en cours d'analyse",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        List<CriterePertinence> criteres = critereRepo.findByDirectionIdAndActifTrueOrderByOrdre(dir);
        if (criteres.isEmpty()) {
            throw new BusinessException("Aucun critère de pertinence actif configuré", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        // L9 — tous les critères actifs doivent être notés
        List<UUID> critereIds = criteres.stream().map(CriterePertinence::getId).toList();
        List<UUID> notesIds = saisie.notes().stream().map(NoteSaisie::critereId).toList();
        if (!notesIds.containsAll(critereIds)) {
            throw new BusinessException("Tous les critères actifs doivent être notés", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        // L2 — seuils depuis la configuration de la direction
        ConfigurationPIPService.Reglages reglages = configService.reglages(dir);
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
        pi.qualifier(resultat.score(), resultat.pertinenteDeDroit(),
                reglages.seuilPertinente(), reglages.seuilAReexaminer());
        piRepo.save(pi);

        journal.action(new Journal.Objet("PI", pi.getId(), pi.getReference(), dir),
                ActionJournal.EVALUATION, "pertinence", null, pi.getPertinence());

        List<NoteCritereDto> noteDtos = notesEntites.stream().map(NoteCritereDto::de).collect(Collectors.toList());
        return EvaluationPertinenceDto.de(eval, noteDtos);
    }

    @Transactional
    public PartieInteresseeDto archiver(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = trouver(id, dir);
        pi.setArchive(true);
        PartieInteressee saved = piRepo.save(pi);
        journal.action(new Journal.Objet("PI", saved.getId(), saved.getReference(), dir),
                ActionJournal.ARCHIVAGE, null, null, null);
        eventPublisher.publishEvent(new PartieInteresseeModifieeEvent(
                saved.getId(), dir, saved.getDenomination(), saved.getStatut().name()));
        return PartieInteresseeDto.de(saved);
    }

    private PartieInteressee trouver(UUID id, UUID directionId) {
        return piRepo.findById(id)
                .filter(pi -> directionId.equals(pi.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
    }
}
