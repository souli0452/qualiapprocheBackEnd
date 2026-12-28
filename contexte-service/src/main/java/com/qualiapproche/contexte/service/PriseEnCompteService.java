package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.dto.PriseEnCompteDto;
import com.qualiapproche.contexte.dto.PriseEnCompteSaisie;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.entities.PriseEnCompte;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.enumeration.StatutPriseEnCompte;
import com.qualiapproche.contexte.repository.PriseEnCompteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

/** Ce qui est décidé pour chaque exigence, et sa réalisation. */
@Service
@RequiredArgsConstructor
public class PriseEnCompteService {

    private final PriseEnCompteRepository repo;
    private final AccesAuxPartiesInteressees acces;
    private final ExigencePIService exigences;
    private final Organisme organisme;
    private final Journal journal;

    @Transactional(readOnly = true)
    public Page<PriseEnCompteDto> listerParPI(UUID partieInteresseeId, Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        acces.exiger(partieInteresseeId);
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
        PartieInteressee pi = acces.exiger(saisie.partieInteresseeId());
        ExigencePI exigence = exigences.exigerDe(saisie.exigenceId(), pi.getId());
        if (repo.existsByExigenceIdAndDirectionId(saisie.exigenceId(), dir)) {
            throw new BusinessException("Une prise en compte existe déjà pour cette exigence", HttpStatus.CONFLICT);
        }
        PriseEnCompte pec = PriseEnCompte.builder()
                .exigenceId(exigence.getId())
                .exigenceLibelle(exigence.getLibelle())
                .partieInteresseeId(saisie.partieInteresseeId())
                .processusPorteurId(saisie.processusPorteurId())
                .processusPorteurLibelle(saisie.processusPorteurLibelle())
                .responsableId(organisme.personneRetenue(saisie.responsableId(), null))
                .decisionTraitement(saisie.decisionTraitement())
                .motifNonTraitement(saisie.motifNonTraitement())
                .motifNonTraitementTexte(saisie.motifNonTraitementTexte())
                .dateEngagement(saisie.dateEngagement())
                .modePriseEnCompte(saisie.modePriseEnCompte())
                .methodeMesure(saisie.methodeMesure())
                .observations(saisie.observations())
                .statut(StatutPriseEnCompte.EN_ATTENTE)
                .build();
        PriseEnCompte creee = repo.save(pec);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.DECISION, "priseEnCompte", null,
                exigence.getReference() + " — " + creee.getDecisionTraitement().libelle());
        return PriseEnCompteDto.de(creee);
    }

    @Transactional
    public PriseEnCompteDto realiser(UUID id, LocalDate dateRealisation, NiveauSatisfaction satisfaction) {
        UUID dir = DirectionCourante.exiger();
        PriseEnCompte pec = trouver(id, dir);
        if (!pec.peutEtreModifiee()) {
            throw new BusinessException("La prise en compte ne peut plus être modifiée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        StatutPriseEnCompte avant = pec.getStatut();
        pec.realiser(dateRealisation != null ? dateRealisation : LocalDate.now(), satisfaction);
        PriseEnCompte realisee = repo.save(pec);
        journal.action(acces.objetDe(realisee.getPartieInteresseeId()), ActionJournal.MODIFICATION, "priseEnCompte",
                avant.libelle(),
                (realisee.getExigenceLibelle() == null ? "" : realisee.getExigenceLibelle() + " — ")
                        + realisee.getStatut().libelle());
        return PriseEnCompteDto.de(realisee);
    }

    private PriseEnCompte trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(p -> directionId.equals(p.getDirectionId())).filter(p -> acces.voit(p.getPartieInteresseeId()))
                .orElseThrow(() -> new BusinessException("Prise en compte introuvable", HttpStatus.NOT_FOUND));
    }
}
