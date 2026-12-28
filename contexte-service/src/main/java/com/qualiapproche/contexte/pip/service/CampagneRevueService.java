package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.CampagneRevueDto;
import com.qualiapproche.contexte.pip.dto.CampagneRevueSaisie;
import com.qualiapproche.contexte.pip.entities.CampagneRevue;
import com.qualiapproche.contexte.pip.enumeration.StatutCampagneRevue;
import com.qualiapproche.contexte.pip.repository.CampagneRevueRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class CampagneRevueService {

    private final CampagneRevueRepository repo;
    private final NumerotationPI numerotation;

    public CampagneRevueService(CampagneRevueRepository repo, NumerotationPI numerotation) {
        this.repo = repo;
        this.numerotation = numerotation;
    }

    @Transactional(readOnly = true)
    public List<CampagneRevueDto> lister() {
        UUID dir = DirectionCourante.exiger();
        return repo.findByDirectionIdOrderByAnneeDescCycleDesc(dir).stream()
                .map(CampagneRevueDto::de).toList();
    }

    @Transactional(readOnly = true)
    public CampagneRevueDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return CampagneRevueDto.de(trouver(id, dir));
    }

    @Transactional
    public CampagneRevueDto creer(CampagneRevueSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        if (repo.findByDirectionIdAndAnneeAndCycle(dir, saisie.annee(), saisie.cycle()).isPresent()) {
            throw new BusinessException("Une campagne existe déjà pour ce cycle", HttpStatus.CONFLICT);
        }
        String partiesIds = saisie.partiesIds() != null ? saisie.partiesIds() : "";
        int totalParties = partiesIds.isBlank() ? 0
                : (int) Arrays.stream(partiesIds.split(",")).filter(s -> !s.isBlank()).count();
        CampagneRevue campagne = CampagneRevue.builder()
                .reference(numerotation.prochainCampagne(dir))
                .annee(saisie.annee())
                .cycle(saisie.cycle())
                .dateDebut(saisie.dateDebut())
                .dateFin(saisie.dateFin())
                .responsableId(saisie.responsableId())
                .partiesIds(partiesIds)
                .totalParties(totalParties)
                .partiesRevues(0)
                .statut(StatutCampagneRevue.EN_PREPARATION)
                .observations(saisie.observations())
                .build();
        return CampagneRevueDto.de(repo.save(campagne));
    }

    @Transactional
    public CampagneRevueDto demarrer(UUID id) {
        UUID dir = DirectionCourante.exiger();
        CampagneRevue c = trouver(id, dir);
        if (c.getStatut() != StatutCampagneRevue.EN_PREPARATION) {
            throw new BusinessException("La campagne ne peut être démarrée que depuis l'état EN_PREPARATION", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        c.demarrer();
        return CampagneRevueDto.de(repo.save(c));
    }

    @Transactional
    public CampagneRevueDto cloturer(UUID id) {
        UUID dir = DirectionCourante.exiger();
        CampagneRevue c = trouver(id, dir);
        if (c.getStatut() == StatutCampagneRevue.TERMINEE || c.getStatut() == StatutCampagneRevue.ANNULEE) {
            return CampagneRevueDto.de(c);
        }
        c.setStatut(StatutCampagneRevue.TERMINEE);
        c.setDateClotureEffective(LocalDate.now());
        return CampagneRevueDto.de(repo.save(c));
    }

    private CampagneRevue trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(c -> directionId.equals(c.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Campagne de revue introuvable", HttpStatus.NOT_FOUND));
    }
}
