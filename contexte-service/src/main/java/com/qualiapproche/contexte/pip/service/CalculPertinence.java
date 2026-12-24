package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.dto.NoteSaisie;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class CalculPertinence {

    /**
     * Score = Σ(note_i × poids_i) / 5, résultat 0..100.
     * pertinenteDeDroit si note du critère C2 >= 3.
     */
    public ResultatCalcul calculer(List<CriterePertinence> criteres, List<NoteSaisie> notes) {
        Map<UUID, NoteSaisie> noteParCritere = notes.stream()
                .collect(Collectors.toMap(NoteSaisie::critereId, n -> n));

        int somme = 0;
        boolean pertinenteDeDroit = false;

        for (CriterePertinence c : criteres) {
            if (!c.isActif()) continue;
            NoteSaisie note = noteParCritere.get(c.getId());
            if (note == null) continue;
            somme += note.note() * c.getPoids();
            if ("C2".equals(c.getCode()) && note.note() >= 3) {
                pertinenteDeDroit = true;
            }
        }

        int score = somme / 5;
        return new ResultatCalcul(Math.min(100, score), pertinenteDeDroit);
    }

    public record ResultatCalcul(int score, boolean pertinenteDeDroit) {}
}
