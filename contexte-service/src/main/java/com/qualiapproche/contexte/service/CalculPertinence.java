package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.NoteSaisie;
import com.qualiapproche.contexte.entities.CriterePertinence;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Le score de pertinence d'une partie intéressée, d'après les notes données aux critères. */
@Component
public class CalculPertinence {

    /**
     * RG-PI-020 : score = Σ poids_i × (note_i - 1) / 3, résultat 0..100.
     * Notes : 1 à 4. pertinenteDeDroit si un critère déterminant a note >= 3.
     */
    public ResultatCalcul calculer(List<CriterePertinence> criteres, List<NoteSaisie> notes) {
        Map<UUID, NoteSaisie> noteParCritere = notes.stream()
                .collect(Collectors.toMap(NoteSaisie::critereId, n -> n));

        BigDecimal somme = BigDecimal.ZERO;
        boolean pertinenteDeDroit = false;

        for (CriterePertinence c : criteres) {
            if (!c.isActif()) {
                continue;
            }
            NoteSaisie note = noteParCritere.get(c.getId());
            if (note == null) {
                continue;
            }
            BigDecimal contribution = BigDecimal.valueOf(c.getPoids())
                    .multiply(BigDecimal.valueOf(note.note() - 1))
                    .divide(BigDecimal.valueOf(3), 4, RoundingMode.HALF_UP);
            somme = somme.add(contribution);
            if (c.isDeterminant() && note.note() >= 3) {
                pertinenteDeDroit = true;
            }
        }

        BigDecimal score = somme.min(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
        return new ResultatCalcul(score, pertinenteDeDroit);
    }

    public record ResultatCalcul(BigDecimal score, boolean pertinenteDeDroit) { }
}
