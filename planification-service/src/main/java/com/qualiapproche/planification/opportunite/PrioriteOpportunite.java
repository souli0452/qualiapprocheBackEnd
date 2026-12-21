package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.Libelle;

/** Priorité issue du score Attractivité × Faisabilité. */
public enum PrioriteOpportunite implements Libelle {
    FAIBLE("Faible"),
    A_ETUDIER("À étudier"),
    PRIORITAIRE("Prioritaire");

    private final String libelle;

    PrioriteOpportunite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public static PrioriteOpportunite de(int score) {
        if (score >= 15) {
            return PRIORITAIRE;
        }
        return score >= 8 ? A_ETUDIER : FAIBLE;
    }
}
