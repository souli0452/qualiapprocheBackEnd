package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.planification.risque.Libelle;

/**
 * La règle qui classe une cotation (US-03) : un score lu sur les seuils, ou la case d'une matrice
 * colorée par l'administrateur (diagramme de classes, RegleScore).
 */
public enum RegleCalcul implements Libelle {
    /** P × G. */
    PRODUIT("Probabilité × gravité"),
    /** P × G × (1 − coefficient de maîtrise), arrondi à l'entier. */
    PRODUIT_MAITRISE("Probabilité × gravité × (1 − maîtrise)"),
    /** P + G. */
    SOMME("Probabilité + gravité"),
    /** Le niveau est celui de la case ; le score, P × G, ne sert qu'à ordonner. */
    MATRICE_PERSONNALISEE("Matrice personnalisée");

    private final String libelle;

    RegleCalcul(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
