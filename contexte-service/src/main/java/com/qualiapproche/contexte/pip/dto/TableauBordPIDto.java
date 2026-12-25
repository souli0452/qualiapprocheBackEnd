package com.qualiapproche.contexte.pip.dto;

import java.util.Map;

public record TableauBordPIDto(
        long totalPI,
        long totalPertinentes,
        long totalAExaminer,
        long totalNonPertinentes,
        long totalBrouillon,
        long totalEnAnalyse,
        long totalRejetees,
        long piConfidentielles,
        long totalExigences,
        long exigencesAAnalyser,
        long exigencesRetenues,
        long exigencesNonTraitees,
        long exigencesEnRetard,
        long relevesDerniersMoisCount,
        Map<String, Long> piParNature,
        Map<String, Long> piParStrategie,
        Map<String, Long> exigencesParType
) { }
