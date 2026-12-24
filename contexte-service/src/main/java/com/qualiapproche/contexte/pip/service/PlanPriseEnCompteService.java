package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.PlanSaisie;
import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.entities.PlanPriseEnCompte;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.PlanPriseEnCompteRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class PlanPriseEnCompteService {

    private final PlanPriseEnCompteRepository planRepo;
    private final ExigencePIRepository exiRepo;
    private final PartieInteresseeRepository piRepo;

    public PlanPriseEnCompteService(PlanPriseEnCompteRepository planRepo,
                                    ExigencePIRepository exiRepo,
                                    PartieInteresseeRepository piRepo) {
        this.planRepo = planRepo;
        this.exiRepo = exiRepo;
        this.piRepo = piRepo;
    }

    @Transactional(readOnly = true)
    public Page<PlanPriseEnCompte> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return planRepo.findByDirectionId(dir, pageable);
    }

    @Transactional
    public PlanPriseEnCompte creer(PlanSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ExigencePI exi = exiRepo.findById(saisie.exigenceId())
                .filter(e -> dir.equals(e.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Exigence introuvable", HttpStatus.NOT_FOUND));
        PartieInteressee pi = piRepo.findById(exi.getPartieInteresseeId())
                .orElseThrow(() -> new BusinessException("Partie intéressée introuvable", HttpStatus.NOT_FOUND));
        PlanPriseEnCompte plan = PlanPriseEnCompte.builder()
                .exigenceId(exi.getId())
                .exigenceReference(exi.getReference())
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .action(saisie.action())
                .detail(saisie.detail())
                .responsableId(saisie.responsableId())
                .responsableNom(saisie.responsableNom())
                .dateEcheance(saisie.dateEcheance())
                .realise(false)
                .observations(saisie.observations())
                .build();
        return planRepo.save(plan);
    }

    @Transactional
    public PlanPriseEnCompte marquerRealise(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PlanPriseEnCompte plan = planRepo.findById(id)
                .filter(p -> dir.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Plan introuvable", HttpStatus.NOT_FOUND));
        plan.setRealise(true);
        plan.setDateRealisation(LocalDate.now());
        return planRepo.save(plan);
    }
}
