package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.SyntheseRDPI;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record SyntheseRDPIDto(
        UUID id,
        int annee,
        int cycle,
        LocalDate dateRDPI,
        UUID redacteurId,
        int totalPartiesActives,
        int totalPertinentes,
        int totalAExaminer,
        int totalNonPertinentes,
        int totalExigencesRetenues,
        int totalExigencesTraitees,
        int exigencesEnRetard,
        int relevesPeriode,
        String pointsPositifs,
        String pointsVigilance,
        String decisions,
        String prochainRevueObjectifs,
        LocalDate prochaineRevuePrevue,
        boolean valide,
        LocalDateTime valideLe,
        UUID valideParId,
        LocalDateTime createdAt) {

    public static SyntheseRDPIDto de(SyntheseRDPI s) {
        return new SyntheseRDPIDto(
                s.getId(), s.getAnnee(), s.getCycle(), s.getDateRDPI(), s.getRedacteurId(),
                s.getTotalPartiesActives(), s.getTotalPertinentes(), s.getTotalAExaminer(),
                s.getTotalNonPertinentes(), s.getTotalExigencesRetenues(), s.getTotalExigencesTraitees(),
                s.getExigencesEnRetard(), s.getRelevesPeriode(),
                s.getPointsPositifs(), s.getPointsVigilance(), s.getDecisions(),
                s.getProchainRevueObjectifs(), s.getProchaineRevuePrevue(),
                s.isValide(), s.getValideLe(), s.getValideParId(), s.getCreatedAt());
    }
}
