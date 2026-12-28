package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.pip.dto.SyntheseRDPIDto;
import com.qualiapproche.contexte.pip.dto.SyntheseRDPISaisie;
import com.qualiapproche.contexte.pip.entities.SyntheseRDPI;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.enumeration.StatutPriseEnCompte;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.pip.repository.PriseEnCompteRepository;
import com.qualiapproche.contexte.pip.repository.ReleveEcouteRepository;
import com.qualiapproche.contexte.pip.repository.SyntheseRDPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SyntheseRDPIService {

    private final SyntheseRDPIRepository repo;
    private final PartieInteresseeRepository parties;
    private final ExigencePIRepository exigences;
    private final PriseEnCompteRepository prisesEnCompte;
    private final ReleveEcouteRepository releves;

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

    /** Fige l'état du registre au jour de sa rédaction : les totaux se relèvent, ils ne se saisissent pas. */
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
                .redacteurId(saisie.redacteurId() == null ? utilisateur() : saisie.redacteurId())
                .totalPartiesActives((int) parties.countByDirectionIdAndArchiveFalse(dir))
                .totalPertinentes(fiches(dir, StatutPI.PERTINENTE))
                .totalAExaminer(fiches(dir, StatutPI.A_REEXAMINER))
                .totalNonPertinentes(fiches(dir, StatutPI.NON_PERTINENTE))
                .totalExigencesRetenues((int) exigences.compterParStatut(dir, StatutExigence.RETENUE))
                .totalExigencesTraitees((int) prisesEnCompte.compterParStatut(dir, StatutPriseEnCompte.REALISEE))
                .exigencesEnRetard((int) exigences.compterEnRetard(dir, StatutExigence.RETENUE, LocalDate.now()))
                .relevesPeriode((int) releves.countByDirectionIdAndDateReleveBetween(
                        dir, debutDePeriode(dir, saisie), saisie.dateRDPI()))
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
    public SyntheseRDPIDto valider(UUID id) {
        UUID dir = DirectionCourante.exiger();
        SyntheseRDPI synthese = trouver(id, dir);
        if (synthese.isValide()) {
            throw new BusinessException("La synthèse est déjà validée", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        synthese.valider(utilisateur());
        return SyntheseRDPIDto.de(repo.save(synthese));
    }

    private int fiches(UUID direction, StatutPI statut) {
        return (int) parties.countByDirectionIdAndStatutAndArchiveFalse(direction, statut);
    }

    /** Le lendemain de la synthèse précédente ; à défaut, le premier jour de l'année. */
    private LocalDate debutDePeriode(UUID direction, SyntheseRDPISaisie saisie) {
        return repo.findByDirectionIdOrderByAnneeDescCycleDesc(direction).stream().map(SyntheseRDPI::getDateRDPI)
                .filter(date -> date.isBefore(saisie.dateRDPI())).max(LocalDate::compareTo)
                .map(date -> date.plusDays(1)).orElse(LocalDate.of(saisie.dateRDPI().getYear(), 1, 1));
    }

    private static UUID utilisateur() {
        try {
            return UUID.fromString(String.valueOf(SecurityUtils.getAuteurId()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private SyntheseRDPI trouver(UUID id, UUID directionId) {
        return repo.findById(id)
                .filter(s -> directionId.equals(s.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Synthèse introuvable", HttpStatus.NOT_FOUND));
    }
}
