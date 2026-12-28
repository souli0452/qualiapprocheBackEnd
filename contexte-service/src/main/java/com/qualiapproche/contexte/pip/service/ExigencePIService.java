package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.pip.dto.ExigenceCreationSaisie;
import com.qualiapproche.contexte.pip.dto.ExigenceModificationSaisie;
import com.qualiapproche.contexte.pip.dto.ExigencePIDto;
import com.qualiapproche.contexte.pip.dto.ExigencePIResumeDto;
import com.qualiapproche.contexte.pip.dto.ExigenceStatutSaisie;
import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.integration.ExigencePIModifieeEvent;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.service.Journal;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ExigencePIService {

    private final ExigencePIRepository exiRepo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;
    private final Journal journal;
    private final ApplicationEventPublisher eventPublisher;

    public ExigencePIService(ExigencePIRepository exiRepo,
                             PartieInteresseeRepository piRepo,
                             NumerotationPI numerotation,
                             Journal journal,
                             ApplicationEventPublisher eventPublisher) {
        this.exiRepo = exiRepo;
        this.piRepo = piRepo;
        this.numerotation = numerotation;
        this.journal = journal;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<ExigencePIResumeDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return exiRepo.findByDirectionId(dir, pageable).map(ExigencePIResumeDto::de);
    }

    @Transactional(readOnly = true)
    public ExigencePIDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return ExigencePIDto.de(trouver(id, dir));
    }

    @Transactional
    public ExigencePIDto creer(ExigenceCreationSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        String ref = numerotation.prochainExigence(dir);
        ExigencePI exi = ExigencePI.builder()
                .reference(ref)
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .libelle(saisie.libelle())
                .description(saisie.description())
                .type(saisie.type())
                .domaine(saisie.domaine())
                .referenceTexte(saisie.referenceTexte())
                .statut(StatutExigence.A_ANALYSER)
                .dateEcheance(saisie.dateEcheance())
                .priorite(saisie.priorite())
                .arbitrageDirectionRequis(saisie.type().imperativeArbitrage())
                .pertinente(true)
                .lieClimat(false)
                .observations(saisie.observations())
                .build();
        ExigencePI saved = exiRepo.save(exi);
        journal.action(new Journal.Objet("EXI", saved.getId(), saved.getReference(), dir),
                ActionJournal.CREATION, null, null, null);
        eventPublisher.publishEvent(new ExigencePIModifieeEvent(
                saved.getId(), pi.getId(), dir, saved.getReference(), saved.getStatut().name()));
        return ExigencePIDto.de(saved);
    }

    @Transactional
    public ExigencePIDto modifier(UUID id, ExigenceModificationSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ExigencePI exi = trouver(id, dir);
        if (!exi.peutEtreModifiee()) {
            throw new BusinessException("L'exigence ne peut plus être modifiée dans son statut actuel", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        exi.setLibelle(saisie.libelle());
        exi.setDescription(saisie.description());
        exi.setDateEcheance(saisie.dateEcheance());
        exi.setObservations(saisie.observations());
        return ExigencePIDto.de(exiRepo.save(exi));
    }

    @Transactional
    public ExigencePIDto changerStatut(UUID id, ExigenceStatutSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ExigencePI exi = trouver(id, dir);
        StatutExigence ancienStatut = exi.getStatut();
        if (saisie.statut() == StatutExigence.OBSOLETE) {
            // L10 — un motif est requis pour déclarer une exigence obsolète
            if (saisie.motif() == null || saisie.motif().isBlank()) {
                throw new BusinessException("Un motif est requis pour déclarer une exigence obsolète",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            exi.setMotifObsolescence(saisie.motif());
        }
        exi.setStatut(saisie.statut());
        ExigencePI saved = exiRepo.save(exi);
        journal.action(new Journal.Objet("EXI", saved.getId(), saved.getReference(), dir),
                ActionJournal.DECISION, "statut", ancienStatut, saisie.statut());
        eventPublisher.publishEvent(new ExigencePIModifieeEvent(
                saved.getId(), saved.getPartieInteresseeId(), dir, saved.getReference(), saved.getStatut().name()));
        return ExigencePIDto.de(saved);
    }

    private ExigencePI trouver(UUID id, UUID directionId) {
        return exiRepo.findById(id)
                .filter(e -> directionId.equals(e.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Exigence introuvable", HttpStatus.NOT_FOUND));
    }
}
