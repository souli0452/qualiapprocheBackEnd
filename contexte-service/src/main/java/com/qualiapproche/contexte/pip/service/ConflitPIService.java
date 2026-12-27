package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ArbitrageSaisie;
import com.qualiapproche.contexte.pip.dto.ConflitSaisie;
import com.qualiapproche.contexte.pip.entities.ConflitPI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.repository.ConflitPIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class ConflitPIService {

    private final ConflitPIRepository conflitRepo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;

    public ConflitPIService(ConflitPIRepository conflitRepo,
                            PartieInteresseeRepository piRepo,
                            NumerotationPI numerotation) {
        this.conflitRepo = conflitRepo;
        this.piRepo = piRepo;
        this.numerotation = numerotation;
    }

    @Transactional(readOnly = true)
    public Page<ConflitPI> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return conflitRepo.findByDirectionId(dir, pageable);
    }

    @Transactional
    public ConflitPI signaler(ConflitSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        PartieInteressee pi = piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        String ref = numerotation.prochainConflit(dir);
        ConflitPI conflit = ConflitPI.builder()
                .reference(ref)
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .objet(saisie.objet())
                .description(saisie.description())
                .dateSignalement(saisie.dateSignalement())
                .arbitrageDirectionRequis(saisie.arbitrageDirectionRequis())
                .cloture(false)
                .observations(saisie.observations())
                .build();
        return conflitRepo.save(conflit);
    }

    @Transactional
    public ConflitPI arbitrer(UUID id, ArbitrageSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ConflitPI conflit = trouver(id, dir);
        if (!conflit.isArbitrageDirectionRequis()) {
            throw new BusinessException("Ce conflit ne requiert pas d'arbitrage direction", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        conflit.setDecisionArbitrage(saisie.decisionArbitrage());
        conflit.setArbitreId(saisie.arbitreId());
        conflit.setArbitreNom(saisie.arbitreNom());
        conflit.setDateArbitrage(LocalDate.now());
        return conflitRepo.save(conflit);
    }

    @Transactional
    public ConflitPI cloturer(UUID id) {
        UUID dir = DirectionCourante.exiger();
        ConflitPI conflit = trouver(id, dir);
        conflit.setCloture(true);
        conflit.setDateCloture(LocalDate.now());
        return conflitRepo.save(conflit);
    }

    private ConflitPI trouver(UUID id, UUID directionId) {
        return conflitRepo.findById(id)
                .filter(c -> directionId.equals(c.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Conflit introuvable", HttpStatus.NOT_FOUND));
    }
}
