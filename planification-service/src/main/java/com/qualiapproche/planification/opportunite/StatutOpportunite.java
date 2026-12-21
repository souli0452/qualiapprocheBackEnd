package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.Libelle;

/** Les statuts métier du circuit propre à une opportunité (annexe A3). */
public enum StatutOpportunite implements Libelle {
    BROUILLON("Brouillon"),
    IDENTIFIEE("Identifiée"),
    EVALUEE("Évaluée"),
    EN_CONCRETISATION("En concrétisation"),
    EN_ATTENTE("En attente de réexamen"),
    REALISEE("Réalisée"),
    ABANDONNEE("Abandonnée");

    private final String libelle;

    StatutOpportunite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public boolean termine() {
        return this == REALISEE || this == ABANDONNEE;
    }
}
