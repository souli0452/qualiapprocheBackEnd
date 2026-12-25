package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ConclusionRevueSaisie;
import com.qualiapproche.contexte.pip.dto.RevuePIDto;
import com.qualiapproche.contexte.pip.dto.RevuePIResumeDto;
import com.qualiapproche.contexte.pip.dto.RevueSaisie;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.entities.RevuePI;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.RevuePIRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class RevuePIService {

    private final RevuePIRepository revueRepo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;

    public RevuePIService(RevuePIRepository revueRepo,
                          PartieInteresseeRepository piRepo,
                          NumerotationPI numerotation) {
        this.revueRepo = revueRepo;
        this.piRepo = piRepo;
        this.numerotation = numerotation;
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
        String ref = numerotation.prochainRevue();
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
            if (saisie.dateProchainerRevue() != null) {
                pi.setDateProchainerRevue(saisie.dateProchainerRevue());
            }
            pi.setDerniereRevue(LocalDate.now());
            piRepo.save(pi);
        });

        return RevuePIDto.de(revueRepo.save(revue));
    }

    private RevuePI trouver(UUID id, UUID directionId) {
        return revueRepo.findById(id)
                .filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Revue introuvable", HttpStatus.NOT_FOUND));
    }
}
