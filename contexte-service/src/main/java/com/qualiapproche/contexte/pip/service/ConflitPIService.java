package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.pip.dto.ArbitrageSaisie;
import com.qualiapproche.contexte.pip.dto.ConflitPIDto;
import com.qualiapproche.contexte.pip.dto.ConflitSaisie;
import com.qualiapproche.contexte.pip.entities.ConflitPI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.repository.ConflitPIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.service.Journal;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConflitPIService {

    private final ConflitPIRepository conflitRepo;
    private final PartieInteresseeRepository piRepo;
    private final NumerotationPI numerotation;
    private final Journal journal;

    @Transactional(readOnly = true)
    public Page<ConflitPIDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return conflitRepo.findByDirectionId(dir, pageable).map(ConflitPIDto::de);
    }

    @Transactional
    public ConflitPIDto signaler(ConflitSaisie saisie) {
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
        ConflitPI signale = conflitRepo.save(conflit);
        journal.action(objet(signale), ActionJournal.CREATION, "objet", null, signale.getObjet());
        return ConflitPIDto.de(signale);
    }

    @Transactional
    public ConflitPIDto arbitrer(UUID id, ArbitrageSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ConflitPI conflit = trouver(id, dir);
        if (!conflit.isArbitrageDirectionRequis()) {
            throw new BusinessException("Ce conflit ne requiert pas d'arbitrage direction", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        exigerOuvert(conflit);
        String ancienne = conflit.getDecisionArbitrage();
        conflit.setDecisionArbitrage(saisie.decisionArbitrage().strip());
        conflit.setArbitreId(arbitre());
        conflit.setArbitreNom(SecurityUtils.getAuteurNom());
        conflit.setDateArbitrage(LocalDate.now());
        ConflitPI arbitre = conflitRepo.save(conflit);
        journal.action(objet(arbitre), ActionJournal.DECISION, "decisionArbitrage", ancienne, arbitre.getDecisionArbitrage());
        return ConflitPIDto.de(arbitre);
    }

    @Transactional
    public ConflitPIDto cloturer(UUID id) {
        UUID dir = DirectionCourante.exiger();
        ConflitPI conflit = trouver(id, dir);
        exigerOuvert(conflit);
        if (conflit.isArbitrageDirectionRequis() && Saisie.texte(conflit.getDecisionArbitrage()) == null) {
            throw Saisie.conflit("Ce conflit attend l'arbitrage de la direction : il se clôture une fois la décision rendue.");
        }
        conflit.setCloture(true);
        conflit.setDateCloture(LocalDate.now());
        ConflitPI clos = conflitRepo.save(conflit);
        journal.action(objet(clos), ActionJournal.DECISION, "cloture", false, true);
        return ConflitPIDto.de(clos);
    }

    private static void exigerOuvert(ConflitPI conflit) {
        if (conflit.isCloture()) {
            throw Saisie.conflit("Ce conflit est déjà clôturé.");
        }
    }

    private static Journal.Objet objet(ConflitPI conflit) {
        return new Journal.Objet("CONFLIT_PI", conflit.getId(), conflit.getReference(), conflit.getDirectionId());
    }

    /** Une décision d'arbitrage est au nom de qui la rend, jamais d'une personne saisie. */
    private static UUID arbitre() {
        try {
            return UUID.fromString(String.valueOf(SecurityUtils.getAuteurId()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private ConflitPI trouver(UUID id, UUID directionId) {
        return conflitRepo.findById(id)
                .filter(c -> directionId.equals(c.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Conflit introuvable", HttpStatus.NOT_FOUND));
    }
}
