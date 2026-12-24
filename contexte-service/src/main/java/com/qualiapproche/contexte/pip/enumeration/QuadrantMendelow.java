package com.qualiapproche.contexte.pip.enumeration;

public enum QuadrantMendelow implements Libelle {
    SURVEILLER("Surveiller"),
    TENIR_INFORME("Tenir informé"),
    TENIR_SATISFAIT("Tenir satisfait"),
    PARTENAIRE_CLEE("Partenaire clé");

    private final String libelle;

    QuadrantMendelow(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /**
     * Calcule le quadrant à partir du rang d'influence (1..4) et d'intérêt (1..4).
     * Seuil de partage : > 2.
     */
    public static QuadrantMendelow calculer(int influence, int interet) {
        boolean hauteInfluence = influence > 2;
        boolean hautInteret = interet > 2;
        if (hauteInfluence && hautInteret) {
            return PARTENAIRE_CLEE;
        }
        if (hauteInfluence) {
            return TENIR_SATISFAIT;
        }
        if (hautInteret) {
            return TENIR_INFORME;
        }
        return SURVEILLER;
    }
}
