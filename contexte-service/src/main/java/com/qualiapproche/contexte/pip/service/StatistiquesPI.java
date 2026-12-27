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
import com.qualiapproche.contexte.pip.repository.ReleveEcouteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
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
    private final ReleveEcouteRepository releveRepo;

    public StatistiquesPI(PartieInteresseeRepository piRepo, ExigencePIRepository exiRepo,
                          ReleveEcouteRepository releveRepo) {
        this.piRepo = piRepo;
        this.exiRepo = exiRepo;
        this.releveRepo = releveRepo;
    }

    @Transactional(readOnly = true)
    public TableauBordPIDto calculerTableauBord() {
        UUID dir = DirectionCourante.exiger();

        // L13 — compteurs hors fiches archivées
        long totalPI              = piRepo.countByDirectionIdAndArchiveFalse(dir);
        long totalPertinentes     = piRepo.countByDirectionIdAndStatutAndArchiveFalse(dir, StatutPI.PERTINENTE);
        long totalAExaminer       = piRepo.countByDirectionIdAndStatutAndArchiveFalse(dir, StatutPI.A_REEXAMINER);
        long totalNonPertinentes  = piRepo.countByDirectionIdAndStatutAndArchiveFalse(dir, StatutPI.NON_PERTINENTE);
        long totalBrouillon       = piRepo.countByDirectionIdAndStatutAndArchiveFalse(dir, StatutPI.BROUILLON);
        long totalEnAnalyse       = piRepo.countByDirectionIdAndStatutAndArchiveFalse(dir, StatutPI.EN_ANALYSE);
        long totalRejetees        = piRepo.countByDirectionIdAndStatutAndArchiveFalse(dir, StatutPI.REJETEE);

        long piConfidentielles    = piRepo.countByDirectionIdAndConfidentielTrueAndArchiveFalse(dir);

        long totalExigences       = exiRepo.countByDirectionId(dir);
        long exigencesAAnalyser   = exiRepo.countByDirectionIdAndStatut(dir, StatutExigence.A_ANALYSER);
        long exigencesRetenues    = exiRepo.countByDirectionIdAndStatut(dir, StatutExigence.RETENUE);
        long exigencesNonTraitees = exiRepo.countByDirectionIdAndStatut(dir, StatutExigence.NON_TRAITEE);

        // L13 — délai par date_echeance (et non date_application)
        LocalDate today = LocalDate.now();
        long exigencesEnRetard = exiRepo
                .countByDirectionIdAndStatutAndDateEcheanceLessThanEqual(dir, StatutExigence.RETENUE, today);

        long relevesDerniersMoisCount = releveRepo
                .countByDirectionIdAndDateReleveGreaterThanEqual(dir, today.minusDays(30));

        // L13 — répartitions calculées sur une seule requête sans PageRequest(MAX_VALUE)
        List<PartieInteressee> piActives = piRepo.findByDirectionIdAndArchiveFalse(dir);

        Map<String, Long> piParNature = piActives.stream()
                .collect(Collectors.groupingBy(
                        p -> p.getNature() != null ? p.getNature().name() : NaturePI.AUTRE.name(),
                        Collectors.counting()));

        Map<String, Long> piParStrategie = piActives.stream()
                .filter(p -> p.getStrategieRelation() != null)
                .collect(Collectors.groupingBy(
                        p -> p.getStrategieRelation().name(),
                        Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(4)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));

        // L13 — comptage par type sans chargement de toutes les exigences
        Map<String, Long> exigencesParType = Arrays.stream(TypeExigence.values())
                .collect(Collectors.toMap(
                        TypeExigence::name,
                        t -> exiRepo.countByDirectionIdAndType(dir, t),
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
                .filter(p -> !p.isArchive())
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
        List<PartieInteressee> liste = new ArrayList<>(
                piRepo.findByDirectionIdAndStatutAndDateProchainerRevueLessThanEqual(
                        dir, StatutPI.PERTINENTE, LocalDate.now()));
        liste.addAll(piRepo.findByDirectionIdAndStatut(dir, StatutPI.A_REEXAMINER));
        return liste.stream()
                .distinct()
                .filter(p -> !p.isArchive())
                .map(p -> new StatPertinenceDto(
                        p.getId(), p.getDenomination(), p.getScore(),
                        p.getPertinence() != null ? p.getPertinence().name() : null,
                        p.getDerniereRevue()))
                .collect(Collectors.toList());
    }
}
