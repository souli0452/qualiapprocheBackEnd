package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Synthese;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record SyntheseResumeDto(UUID id, String reference, LocalDate periodeDebut, LocalDate periodeFin, String auteurNom,
                                LocalDateTime creeeLe) {

    public static SyntheseResumeDto de(Synthese s) {
        return new SyntheseResumeDto(s.getId(), s.getReference(), s.getPeriodeDebut(), s.getPeriodeFin(), s.getCurrentUserfullName(),
                s.getCreatedAt());
    }
}
