package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.Critere;
import com.qualiapproche.contexte.entities.MethodeEvaluation;
import com.qualiapproche.contexte.entities.NoteCritere;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatPropose;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.utils.Saisie;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * La cotation pondérée de la pertinence : l'influence d'un enjeu sur l'aptitude à atteindre les
 * résultats attendus. Elle propose ; elle ne décide jamais (RG-ENJ-020), et n'est pas une criticité.
 */
public final class Cotation {

    public static final int NOTE_MAX = 4;

    private static final int CENT = 100;

    private Cotation() {
    }

    /** Chaque critère de la version, noté ; un critère oublié ou inconnu est refusé. */
    public static List<NoteCritere> noter(MethodeEvaluation methode, Map<String, Integer> saisies) {
        Map<String, Integer> notes = saisies == null ? Map.of() : saisies;
        Set<String> connus = methode.getCriteres().stream().map(Critere::code).collect(Collectors.toSet());
        notes.keySet().stream().filter(code -> !connus.contains(code)).findFirst().ifPresent(code -> {
            throw Saisie.refus("Le critère « " + code + " » n'existe pas dans la cotation en vigueur.");
        });
        return methode.getCriteres().stream().map(c -> {
            Integer note = notes.get(c.code());
            if (note == null || note < 0 || note > NOTE_MAX) {
                throw Saisie.refus("Notez de 0 à 4 le critère « " + c.libelle() + " ».");
            }
            return new NoteCritere(c.code(), c.libelle(), c.poids(), note);
        }).toList();
    }

    /** Σ(poids × note) ÷ (4 × Σ poids) × 100, à deux décimales. */
    public static BigDecimal score(List<NoteCritere> notes) {
        long obtenu = notes.stream().mapToLong(n -> (long) n.poids() * n.note()).sum();
        long maximum = notes.stream().mapToLong(n -> (long) n.poids() * NOTE_MAX).sum();
        return BigDecimal.valueOf(obtenu * CENT).divide(BigDecimal.valueOf(maximum), 2, RoundingMode.HALF_UP);
    }

    public static ResultatPropose resultat(MethodeEvaluation methode, BigDecimal score) {
        if (score.compareTo(methode.getSeuilPertinent()) >= 0) {
            return ResultatPropose.PERTINENT;
        }
        return score.compareTo(methode.getSeuilAExaminer()) >= 0 ? ResultatPropose.A_EXAMINER : ResultatPropose.NON_PERTINENT;
    }

    /** La priorité proposée d'un enjeu jugé pertinent (RG-ENJ-025) ; un enjeu écarté n'en a pas. */
    public static Priorite priorite(MethodeEvaluation methode, BigDecimal score, NiveauPertinence decision, Tendance tendance) {
        if (decision != NiveauPertinence.PERTINENT) {
            return null;
        }
        ResultatPropose resultat = resultat(methode, score);
        if (score.compareTo(methode.getSeuilPrioriteHaute()) >= 0
                || resultat == ResultatPropose.PERTINENT && tendance == Tendance.EN_HAUSSE) {
            return Priorite.HAUTE;
        }
        return resultat == ResultatPropose.NON_PERTINENT ? Priorite.BASSE : Priorite.MOYENNE;
    }

    /** La décision contredit-elle ce que la cotation propose ? « À examiner » laisse libre (RG-ENJ-023). */
    public static boolean ecart(ResultatPropose propose, NiveauPertinence decision) {
        return propose != ResultatPropose.A_EXAMINER && !propose.name().equals(decision.name());
    }
}
