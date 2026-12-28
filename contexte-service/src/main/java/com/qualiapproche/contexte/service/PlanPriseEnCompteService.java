package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.contexte.dto.PlanPriseEnCompteDto;
import com.qualiapproche.contexte.dto.PlanPriseEnCompteSaisie;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.entities.PlanPriseEnCompte;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.repository.ExigencePIRepository;
import com.qualiapproche.contexte.repository.PlanPriseEnCompteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

/** Les lignes du plan qui répond aux exigences. */
@Service
@RequiredArgsConstructor
public class PlanPriseEnCompteService {

    private final PlanPriseEnCompteRepository planRepo;
    private final ExigencePIRepository exiRepo;
    private final AccesAuxPartiesInteressees acces;
    private final Organisme organisme;
    private final Journal journal;

    @Transactional(readOnly = true)
    public Page<PlanPriseEnCompteDto> lister(Pageable pageable) {
        UUID dir = DirectionCourante.exiger();
        return planRepo.findAll(Filtres.tous(Filtres.deLaDirection(dir), acces.desFichesVisibles()), pageable).map(PlanPriseEnCompteDto::de);
    }

    @Transactional
    public PlanPriseEnCompteDto creer(PlanPriseEnCompteSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ExigencePI exi = exiRepo.findById(saisie.exigenceId())
                .filter(e -> dir.equals(e.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Exigence introuvable", HttpStatus.NOT_FOUND));
        PartieInteressee pi = acces.exiger(exi.getPartieInteresseeId());
        PlanPriseEnCompte plan = PlanPriseEnCompte.builder()
                .exigenceId(exi.getId())
                .exigenceReference(exi.getReference())
                .partieInteresseeId(pi.getId())
                .partieInteresseeDenomination(pi.getDenomination())
                .action(saisie.action())
                .detail(saisie.detail())
                .responsableId(saisie.responsableId())
                .responsableNom(saisie.responsableId() == null ? saisie.responsableNom()
                        : organisme.exigerPersonne(saisie.responsableId().toString()))
                .dateEcheance(saisie.dateEcheance())
                .realise(false)
                .observations(saisie.observations())
                .build();
        PlanPriseEnCompte cree = planRepo.save(plan);
        journal.action(PartieInteresseeService.objet(pi), ActionJournal.CREATION, "plan", null,
                exi.getReference() + " — " + cree.getAction());
        return PlanPriseEnCompteDto.de(cree);
    }

    @Transactional
    public PlanPriseEnCompteDto marquerRealise(UUID id) {
        UUID dir = DirectionCourante.exiger();
        PlanPriseEnCompte plan = planRepo.findById(id)
                .filter(p -> dir.equals(p.getDirectionId())).filter(p -> acces.voit(p.getPartieInteresseeId()))
                .orElseThrow(() -> new BusinessException("Plan introuvable", HttpStatus.NOT_FOUND));
        plan.setRealise(true);
        plan.setDateRealisation(LocalDate.now());
        PlanPriseEnCompte realise = planRepo.save(plan);
        journal.action(acces.objetDe(realise.getPartieInteresseeId()), ActionJournal.MODIFICATION, "plan", null,
                realise.getExigenceReference() + " — réalisé : " + realise.getAction());
        return PlanPriseEnCompteDto.de(realise);
    }
}
