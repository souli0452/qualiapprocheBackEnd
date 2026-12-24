package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;

import java.util.LinkedHashMap;
import java.util.Map;

/** Ce que la dernière validation a retenu d'un enjeu ; vide s'il n'a jamais été validé. */
public record PertinenceValidee(NiveauPertinence niveau, Priorite priorite) {

    /** Pendant une revue, la fiche porte la nouvelle évaluation, pas encore validée : l'ancienne est sur la revue. */
    public static PertinenceValidee de(Enjeu e, Revue enCours) {
        if (e.getDateDerniereRevue() == null) {
            return new PertinenceValidee(null, null);
        }
        return enCours != null ? new PertinenceValidee(enCours.getPertinenceAvant(), enCours.getPrioriteAvant())
                : new PertinenceValidee(e.getNiveauPertinence(), e.getPriorite());
    }

    /** Pour le journal, d'où se relisent les versions et les tableaux de bord. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("pertinence", niveau);
        releve.put("priorite", priorite);
        return releve;
    }
}
