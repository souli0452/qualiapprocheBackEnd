package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.Opportunite;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Les quatre faits lus par les conditions du circuit OPPORTUNITE. */
public enum FaitsDeLOpportunite {
    OPPORTUNITE_FICHE_COMPLETE,
    OPPORTUNITE_COTATION_COMPLETE,
    OPPORTUNITE_PLANS_ACTION_SOLDES,
    OPPORTUNITE_BENEFICES_MESURES;

    public static Map<FaitsDeLOpportunite, Boolean> etablir(Opportunite opportunite) {
        boolean fiche = OpportuniteService.manquants(opportunite).isEmpty();
        Map<FaitsDeLOpportunite, Boolean> faits = new LinkedHashMap<>();
        faits.put(OPPORTUNITE_FICHE_COMPLETE, fiche);
        faits.put(OPPORTUNITE_COTATION_COMPLETE,
                fiche && opportunite.getScore() != null && opportunite.getBeneficeAttendu() != null);
        faits.put(OPPORTUNITE_PLANS_ACTION_SOLDES, opportunite.plansSoldes());
        faits.put(OPPORTUNITE_BENEFICES_MESURES, opportunite.isBeneficesMesures());
        return faits;
    }

    static String ecrire(Map<FaitsDeLOpportunite, Boolean> faits) {
        Set<String> etablis = new TreeSet<>();
        faits.forEach((fait, etabli) -> {
            if (Boolean.TRUE.equals(etabli)) {
                etablis.add(fait.name());
            }
        });
        return String.join(",", etablis);
    }

    static Set<String> lire(String ecrits) {
        Set<String> faits = new TreeSet<>();
        if (ecrits != null && !ecrits.isBlank()) {
            faits.addAll(Arrays.asList(ecrits.split(",")));
        }
        return faits;
    }
}
