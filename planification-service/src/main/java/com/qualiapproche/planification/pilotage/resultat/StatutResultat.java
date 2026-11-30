package com.qualiapproche.planification.pilotage.resultat;

/** L'état d'un résultat de mesure ; seul VALIDE entre dans les calculs. */
public enum StatutResultat {
    BROUILLON,
    SOUMIS,
    VALIDE,
    REJETE
}
