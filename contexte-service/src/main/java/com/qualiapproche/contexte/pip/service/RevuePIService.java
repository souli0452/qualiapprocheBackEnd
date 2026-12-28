package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.pip.dto.ConclusionRevueSaisie;
import com.qualiapproche.contexte.pip.dto.RevuePIDto;
import com.qualiapproche.contexte.pip.dto.RevuePIResumeDto;
import com.qualiapproche.contexte.pip.dto.RevueSaisie;
import com.qualiapproche.contexte.pip.entities.CampagneRevue;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.entities.RevuePI;
import com.qualiapproche.contexte.pip.enumeration.DecisionRevue;
import com.qualiapproche.contexte.pip.enumeration.StatutCampagneRevue;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.integration.PartieInteresseeModifieeEvent;
import com.qualiapproche.contexte.pip.repository.CampagneRevueRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.RevuePIRepository;
import com.qualiapproche.contexte.service.Journal;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RevuePIService {

    private final RevuePIRepository revueRepo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;
    private final ConfigurationPIPService configService;
    private final CampagneRevueRepository campagneRepo;
    private final Journal journal;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public Page<RevuePIResumeDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return revueRepo.findByDirectionId(dir, pageable).map(RevuePIResumeDto::de);
    }

    @Transactional(readOnly = true)
    public RevuePIDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return RevuePIDto.de(trouver(id, dir));
    }

    @Transactional
    public RevuePIDto creer(RevueSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        if (pi.isArchive()) {
            throw Saisie.conflit("Cette partie intéressée est archivée : elle ne se réexamine plus.");
        }
        String ref = numerotation.prochainRevue(dir);
        RevuePI revue = RevuePI.builder()
                .reference(ref)
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .dateRevue(saisie.dateRevue())
                .objet(saisie.objet())
                .contexte(saisie.contexte())
                .declencheur(saisie.declencheur())
                .scorePrecedent(pi.getScore())
                .pertinencePrecedente(pi.getPertinence())
                .cloturee(false)
                .build();
        RevuePI ouverte = revueRepo.save(revue);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.REVUE, ouverte.getReference(), null,
                Saisie.texte(ouverte.getObjet()));
        return RevuePIDto.de(ouverte);
    }

    /** Clôturer reporte sur la fiche ce que la revue a conclu : score, pertinence, statut, échéance. */
    @Transactional
    public RevuePIDto cloturer(UUID id, ConclusionRevueSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        RevuePI revue = trouver(id, dir);
        if (revue.isCloturee()) {
            throw new BusinessException("La revue est déjà clôturée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        revue.setConclusions(saisie.conclusions());
        revue.setDecision(saisie.decision());
        revue.setDateProchainerRevue(saisie.dateProchainerRevue());
        revue.setScoreNouveau(saisie.scoreNouveau());
        revue.setPertinenceNouvelle(saisie.pertinenceNouvelle());
        revue.setCloturee(true);
        revue.setDateCloture(LocalDate.now());

        piRepo.findById(revue.getPartieInteresseeId()).ifPresent(pi -> reporterSurLaFiche(pi, revue));
        return RevuePIDto.de(revueRepo.save(revue));
    }

    private void reporterSurLaFiche(PartieInteressee pi, RevuePI revue) {
        Map<String, Object> avant = pi.releve();
        if (revue.getScoreNouveau() != null) {
            pi.setScore(revue.getScoreNouveau());
        }
        if (revue.getPertinenceNouvelle() != null) {
            pi.setPertinence(revue.getPertinenceNouvelle());
        }
        // Une fiche encore dans son circuit de qualification attend la décision du valideur.
        if (pi.getPertinence() != null && pi.getStatut().qualifie()) {
            pi.setStatut(StatutPI.selon(pi.getPertinence()));
        }
        // La date de prochaine revue vient de la configuration si elle n'est pas saisie.
        if (revue.getDateProchainerRevue() != null) {
            pi.setDateProchainerRevue(revue.getDateProchainerRevue());
        } else if (pi.getPertinence() != null) {
            pi.setDateProchainerRevue(configService.reglages(pi.getDirectionId()).prochaineRevue(pi.getPertinence()));
        }
        pi.setDerniereRevue(LocalDate.now());
        Journal.Objet objet = PartieInteresseeService.objet(pi);
        journal.action(objet, ActionJournal.REVUE, revue.getReference(), null, revue.getDecision().libelle());
        journal.modifications(objet, avant, pi.releve());
        // Archiver : la revue est déjà une décision, la fiche l'est aussitôt.
        if (revue.getDecision() == DecisionRevue.ARCHIVER && !pi.isArchive()) {
            pi.setArchive(true);
            pi.setMotifArchivage(PartieInteresseeService.motif(revue.getConclusions()));
            journal.action(objet, ActionJournal.ARCHIVAGE, "archive", null, pi.getMotifArchivage());
        }
        PartieInteressee reportee = piRepo.save(pi);
        eventPublisher.publishEvent(new PartieInteresseeModifieeEvent(reportee.getId(), reportee.getDirectionId(),
                reportee.getDenomination(), reportee.getStatut().name()));
        // Incrémenter la campagne en cours si cette PI en fait partie
        incrementerCampagne(pi.getDirectionId(), pi.getId());
    }

    private void incrementerCampagne(UUID directionId, UUID piId) {
        String piIdStr = piId.toString();
        for (CampagneRevue campagne : campagneRepo.findByDirectionIdAndStatut(directionId, StatutCampagneRevue.EN_COURS)) {
            if (campagne.getPartiesIds() != null
                    && Arrays.stream(campagne.getPartiesIds().split(","))
                             .map(String::trim)
                             .anyMatch(piIdStr::equals)) {
                campagne.incrementerRevu();
                campagneRepo.save(campagne);
                break;
            }
        }
    }

    private RevuePI trouver(UUID id, UUID directionId) {
        return revueRepo.findById(id)
                .filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Revue introuvable", HttpStatus.NOT_FOUND));
    }
}
