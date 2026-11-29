package com.qualiapproche.planification.pilotage.calcul;

/**
 * Le mouvement de la valeur depuis la mesure validée précédente. HAUSSE et BAISSE disent le sens
 * du chiffre ; c'est le sens de l'indicateur qui dit s'il s'agit d'une progression.
 */
public enum Tendance {
    HAUSSE,
    BAISSE,
    STABLE
}
