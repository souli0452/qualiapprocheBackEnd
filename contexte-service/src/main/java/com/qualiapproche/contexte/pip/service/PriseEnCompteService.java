package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.PriseEnCompteDto;
import com.qualiapproche.contexte.pip.dto.PriseEnCompteSaisie;
import com.qualiapproche.contexte.pip.entities.PriseEnCompte;
import com.qualiapproche.contexte.pip.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.pip.enumeration.StatutPriseEnCompte;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.PriseEnCompteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class PriseEnCompteService {

    private final PriseEnCompteRepository repo;
    private final PartieInteresseeRepository piRepo;

    public PriseEnCompteService(PriseEnCompteRepository repo, PartieInteresseeRepository piRepo) {
        this.repo = repo;
        this.piRepo = piRepo;
    }

    @Transactional(readOnly = true)
    public Page<PriseEnCompteDto> listerParPI(UUID partieInteresseeId, Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return repo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, dir, pageable)
                .map(PriseEnCompteDto::de);
    }

    @Transactional(readOnly = true)
    public PriseEnCompteDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return PriseEnCompteDto.de(trouver(id, dir));
    }

    @Transactional
    public PriseEnCompteDto creer(PriseEnCompteSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        // L11 — vérifier que la PI appartient bien à la direction courante
        piRepo.findById(saisie.partieInteresseeId())
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        if (repo.existsByExigenceIdAndDirectionId(saisie.exigenceId(), dir)) {
            throw new BusinessException("Une prise en compte existe déjà pour cette exigence", HttpStatus.CONFLICT);
        }
        PriseEnCompte pec = PriseEnCompte.builder()
                .exigenceId(saisie.exigenceId())
                .partieInteresseeId(saisie.partieInteresseeId())
                .processusPorteurId(saisie.processusPorteurId())
                .processusPorteurLibelle(saisie.processusPorteurLibelle())
                .responsableId(saisie.responsableId())
                .decisionTraitement(saisie.decisionTraitement())
                .motifNonTraitement(saisie.motifNonTraitement())
                .motifNonTraitementTexte(saisie.motifNonTraitementTexte())
                .dateEngagement(saisie.dateEngagement())
                .modePriseEnCompte(saisie.modePriseEnCompte())
                .methodeMesure(saisie.methodeMesure())
                .observations(saisie.observations())
                .statut(StatutPriseEnCompte.EN_ATTENTE)
                .build();
        return PriseEnCompteDto.de(repo.save(pec));
    }

    @Transactional
    public PriseEnCompteDto realiser(UUID id, LocalDate dateRealisation, NiveauSatisfaction satisfaction) {
        UUID dir = DirectionCourante.exiger();
        PriseEnCompte pec = trouver(id, dir);
        if (!pec.peutEtreModifiee()) {
            throw new BusinessException("La prise en compte ne peut plus être modifiée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        pec.realiser(dateRealisation != null ? dateRealisation : LocalDate.now(), satisfaction);
        return PriseEnCompteDto.de(repo.save(pec));
    }

    private PriseEnCompte trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(p -> directionId.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Prise en compte introuvable", HttpStatus.NOT_FOUND));
    }
}
