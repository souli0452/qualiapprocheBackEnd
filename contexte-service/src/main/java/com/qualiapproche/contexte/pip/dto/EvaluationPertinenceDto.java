package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.EvaluationPertinence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record EvaluationPertinenceDto(
        UUID id,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        LocalDate dateEvaluation,
        int score,
        boolean pertinenteDeDroit,
        int noteInfluence,
        int noteInteret,
        String observations,
        LocalDateTime createdAt,
        List<NoteCritereDto> notes) {

    public static EvaluationPertinenceDto de(EvaluationPertinence e, List<NoteCritereDto> notes) {
        return new EvaluationPertinenceDto(
                e.getId(), e.getPartieInteresseeId(), e.getPartieInteresseeDenomination(),
                e.getDateEvaluation(), e.getScore(), e.isPertinenteDeDroit(),
                e.getNoteInfluence(), e.getNoteInteret(), e.getObservations(), e.getCreatedAt(), notes);
    }
}
