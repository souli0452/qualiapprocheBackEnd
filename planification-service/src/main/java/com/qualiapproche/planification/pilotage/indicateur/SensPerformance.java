package com.qualiapproche.planification.pilotage.indicateur;

/**
 * Le sens dans lequel un indicateur progresse. Le code en dépend — taux d'atteinte, place du seuil
 * critique, lecture de la tendance : c'est une énumération, pas une liste paramétrable.
 */
public enum SensPerformance {

    /** Plus haut vaut mieux : taux d'atteinte R / C, seuil critique sous la cible. */
    MAXIMISER("À maximiser", "↑"),
    /** Plus bas vaut mieux : taux d'atteinte C / R, seuil critique au-dessus de la cible. */
    MINIMISER("À minimiser", "↓");

    private final String libelle;
    private final String symbole;

    SensPerformance(String libelle, String symbole) {
        this.libelle = libelle;
        this.symbole = symbole;
    }

    public String libelle() {
        return libelle;
    }

    public String symbole() {
        return symbole;
    }
}
