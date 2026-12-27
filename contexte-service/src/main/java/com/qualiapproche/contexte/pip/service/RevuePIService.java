package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ConclusionRevueSaisie;
import com.qualiapproche.contexte.pip.dto.RevuePIDto;
import com.qualiapproche.contexte.pip.dto.RevuePIResumeDto;
import com.qualiapproche.contexte.pip.dto.RevueSaisie;
import com.qualiapproche.contexte.pip.entities.CampagneRevue;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.entities.RevuePI;
import com.qualiapproche.contexte.pip.enumeration.DecisionRevue;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.enumeration.StatutCampagneRevue;
import com.qualiapproche.contexte.pip.repository.CampagneRevueRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.RevuePIRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

@Service
public class RevuePIService {

    private final RevuePIRepository revueRepo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;
    private final ConfigurationPIPService configService;
    private final CampagneRevueRepository campagneRepo;

    public RevuePIService(RevuePIRepository revueRepo,
                          PartieInteresseeRepository piRepo,
                          NumerotationPI numerotation,
                          ConfigurationPIPService configService,
                          CampagneRevueRepository campagneRepo) {
        this.revueRepo = revueRepo;
        this.piRepo = piRepo;
        this.numerotation = numerotation;
        this.configService = configService;
        this.campagneRepo = campagneRepo;
    }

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
        return RevuePIDto.de(revueRepo.save(revue));
    }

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

        piRepo.findById(revue.getPartieInteresseeId()).ifPresent(pi -> {
            // L8 — mettre à jour la pertinence depuis la conclusion de la revue
            if (saisie.pertinenceNouvelle() != null) {
                pi.setPertinence(saisie.pertinenceNouvelle());
            }
            // L3 — date de prochaine revue depuis la config (si non saisie explicitement)
            LocalDate dateProchaine = saisie.dateProchainerRevue();
            if (dateProchaine == null && pi.getPertinence() != null) {
                ConfigurationPIPService.Reglages r = configService.reglages(pi.getDirectionId());
                dateProchaine = prochainerRevue(pi.getPertinence(), r);
            }
            if (dateProchaine != null) {
                pi.setDateProchainerRevue(dateProchaine);
            }
            pi.setDerniereRevue(LocalDate.now());
            // L8 — ARCHIVER : archiver la fiche directement (Q3 validée)
            if (saisie.decision() == DecisionRevue.ARCHIVER) {
                pi.setArchive(true);
            }
            piRepo.save(pi);
            // L12 — incrémenter la campagne en cours si cette PI en fait partie
            incrementerCampagne(pi.getDirectionId(), pi.getId());
        });

        return RevuePIDto.de(revueRepo.save(revue));
    }

    private static LocalDate prochainerRevue(Pertinence pertinence, ConfigurationPIPService.Reglages r) {
        return LocalDate.now().plusMonths(switch (pertinence) {
            case PERTINENTE -> r.freqHauteMois();
            case A_REEXAMINER -> r.freqStandardMois();
            case NON_PERTINENTE -> r.freqNonPertinenteMois();
        });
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
