package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.SyntheseRDPIDto;
import com.qualiapproche.contexte.pip.dto.SyntheseRDPISaisie;
import com.qualiapproche.contexte.pip.entities.SyntheseRDPI;
import com.qualiapproche.contexte.pip.repository.SyntheseRDPIRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SyntheseRDPIService {

    private final SyntheseRDPIRepository repo;

    public SyntheseRDPIService(SyntheseRDPIRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<SyntheseRDPIDto> lister() {
        UUID dir = DirectionCourante.exiger();
        return repo.findByDirectionIdOrderByAnneeDescCycleDesc(dir).stream()
                .map(SyntheseRDPIDto::de).toList();
    }

    @Transactional(readOnly = true)
    public SyntheseRDPIDto lire(UUID id) {
        UUID dir = DirectionCourante.exiger();
        return SyntheseRDPIDto.de(trouver(id, dir));
    }

    @Transactional
    public SyntheseRDPIDto creer(SyntheseRDPISaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        if (repo.findByDirectionIdAndAnneeAndCycle(dir, saisie.annee(), saisie.cycle()).isPresent()) {
            throw new BusinessException("Une synthèse existe déjà pour ce cycle", HttpStatus.CONFLICT);
        }
        SyntheseRDPI synthese = SyntheseRDPI.builder()
                .annee(saisie.annee())
                .cycle(saisie.cycle())
                .dateRDPI(saisie.dateRDPI())
                .redacteurId(saisie.redacteurId())
                .totalPartiesActives(saisie.totalPartiesActives())
                .totalPertinentes(saisie.totalPertinentes())
                .totalAExaminer(saisie.totalAExaminer())
                .totalNonPertinentes(saisie.totalNonPertinentes())
                .totalExigencesRetenues(saisie.totalExigencesRetenues())
                .totalExigencesTraitees(saisie.totalExigencesTraitees())
                .exigencesEnRetard(saisie.exigencesEnRetard())
                .relevesPeriode(saisie.relevesPeriode())
                .pointsPositifs(saisie.pointsPositifs())
                .pointsVigilance(saisie.pointsVigilance())
                .decisions(saisie.decisions())
                .prochainRevueObjectifs(saisie.prochainRevueObjectifs())
                .prochaineRevuePrevue(saisie.prochaineRevuePrevue())
                .valide(false)
                .build();
        return SyntheseRDPIDto.de(repo.save(synthese));
    }

    @Transactional
    public SyntheseRDPIDto valider(UUID id, UUID valideurId) {
        UUID dir = DirectionCourante.exiger();
        SyntheseRDPI synthese = trouver(id, dir);
        if (synthese.isValide()) {
            throw new BusinessException("La synthèse est déjà validée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        synthese.valider(valideurId);
        return SyntheseRDPIDto.de(repo.save(synthese));
    }

    private SyntheseRDPI trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(s -> directionId.equals(s.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Synthèse introuvable", HttpStatus.NOT_FOUND));
    }
}
