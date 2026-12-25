package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.StatPertinenceDto;
import com.qualiapproche.contexte.pip.dto.TableauBordPIDto;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.NaturePI;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.enumeration.TypeExigence;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class StatistiquesPI {

    private final PartieInteresseeRepository piRepo;
    private final ExigencePIRepository exiRepo;
    // TODO Lot 2: inject ReleveEcouteRepository releveRepo when available

    public StatistiquesPI(PartieInteresseeRepository piRepo, ExigencePIRepository exiRepo) {
        this.piRepo = piRepo;
        this.exiRepo = exiRepo;
    }

    @Transactional(readOnly = true)
    public TableauBordPIDto calculerTableauBord() {
        UUID dir = DirectionCourante.exiger();

        long totalPI              = piRepo.countByDirectionId(dir);
        long totalPertinentes     = piRepo.countByDirectionIdAndStatut(dir, StatutPI.PERTINENTE);
        long totalAExaminer       = piRepo.countByDirectionIdAndStatut(dir, StatutPI.A_REEXAMINER);
        long totalNonPertinentes  = piRepo.countByDirectionIdAndStatut(dir, StatutPI.NON_PERTINENTE);
        long totalBrouillon       = piRepo.countByDirectionIdAndStatut(dir, StatutPI.BROUILLON);
        long totalEnAnalyse       = piRepo.countByDirectionIdAndStatut(dir, StatutPI.EN_ANALYSE);
        long totalRejetees        = piRepo.countByDirectionIdAndStatut(dir, StatutPI.REJETEE);

        long piConfidentielles = piRepo.findByDirectionId(dir, PageRequest.of(0, Integer.MAX_VALUE))
                .stream().filter(PartieInteressee::isConfidentiel).count();

        long totalExigences      = exiRepo.countByDirectionId(dir);
        long exigencesAAnalyser  = exiRepo.countByDirectionIdAndStatut(dir, StatutExigence.A_ANALYSER);
        long exigencesRetenues   = exiRepo.countByDirectionIdAndStatut(dir, StatutExigence.RETENUE);
        long exigencesNonTraitees = exiRepo.countByDirectionIdAndStatut(dir, StatutExigence.NON_TRAITEE);

        LocalDate today = LocalDate.now();
        long exigencesEnRetard = exiRepo
                .findByDirectionIdAndStatutAndDateApplicationLessThanEqual(dir, StatutExigence.RETENUE, today)
                .stream()
                .filter(e -> e.getDateApplication() != null && e.getDateApplication().isBefore(today))
                .count();

        // TODO Lot 2: long relevesDerniersMoisCount = releveRepo.countByDirectionIdAndDateReleve...
        long relevesDerniersMoisCount = 0L;

        Map<String, Long> piParNature = piRepo.findByDirectionId(dir, PageRequest.of(0, Integer.MAX_VALUE))
                .stream()
                .collect(Collectors.groupingBy(
                        p -> p.getNature() != null ? p.getNature().name() : NaturePI.EXTERNE.name(),
                        Collectors.counting()));

        Map<String, Long> piParStrategie = piRepo.findByDirectionId(dir, PageRequest.of(0, Integer.MAX_VALUE))
                .stream()
                .filter(p -> p.getStrategieRelation() != null)
                .collect(Collectors.groupingBy(
                        p -> p.getStrategieRelation().name(),
                        Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(4)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));

        Map<String, Long> exigencesParType = Arrays.stream(TypeExigence.values())
                .collect(Collectors.toMap(
                        TypeExigence::name,
                        t -> exiRepo.findByDirectionId(dir, PageRequest.of(0, Integer.MAX_VALUE))
                                .stream().filter(e -> t.equals(e.getType())).count(),
                        (a, b) -> a, LinkedHashMap::new));

        return new TableauBordPIDto(
                totalPI, totalPertinentes, totalAExaminer, totalNonPertinentes,
                totalBrouillon, totalEnAnalyse, totalRejetees, piConfidentielles,
                totalExigences, exigencesAAnalyser, exigencesRetenues, exigencesNonTraitees,
                exigencesEnRetard, relevesDerniersMoisCount,
                piParNature, piParStrategie, exigencesParType);
    }

    @Transactional(readOnly = true)
    public List<StatPertinenceDto> topPertinentes(int limit) {
        UUID dir = DirectionCourante.exiger();
        return piRepo.findByDirectionIdAndStatutOrderByScoreDesc(dir, StatutPI.PERTINENTE)
                .stream()
                .limit(limit)
                .map(p -> new StatPertinenceDto(
                        p.getId(), p.getDenomination(), p.getScore(),
                        p.getPertinence() != null ? p.getPertinence().name() : null,
                        p.getDerniereRevue()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<StatPertinenceDto> piAReexaminer() {
        UUID dir = DirectionCourante.exiger();
        List<PartieInteressee> liste = piRepo
                .findByDirectionIdAndStatutAndDateProchainerRevueLessThanEqual(
                        dir, StatutPI.PERTINENTE, LocalDate.now());
        liste.addAll(piRepo.findByDirectionIdAndStatut(dir, StatutPI.A_REEXAMINER));
        return liste.stream()
                .distinct()
                .map(p -> new StatPertinenceDto(
                        p.getId(), p.getDenomination(), p.getScore(),
                        p.getPertinence() != null ? p.getPertinence().name() : null,
                        p.getDerniereRevue()))
                .collect(Collectors.toList());
    }
}
