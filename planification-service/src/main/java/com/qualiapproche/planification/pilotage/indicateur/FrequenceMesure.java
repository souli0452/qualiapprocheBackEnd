package com.qualiapproche.planification.pilotage.indicateur;

/** Le rythme de mesure d'un indicateur : il découpe l'exercice en périodes de mesure. */
public enum FrequenceMesure {

    MENSUELLE("Mensuelle", 1),
    TRIMESTRIELLE("Trimestrielle", 3),
    SEMESTRIELLE("Semestrielle", 6),
    ANNUELLE("Annuelle (exercice)", 12);

    private final String libelle;
    private final int nbMois;

    FrequenceMesure(String libelle, int nbMois) {
        this.libelle = libelle;
        this.nbMois = nbMois;
    }

    public String libelle() {
        return libelle;
    }

    public int nbMois() {
        return nbMois;
    }
}
