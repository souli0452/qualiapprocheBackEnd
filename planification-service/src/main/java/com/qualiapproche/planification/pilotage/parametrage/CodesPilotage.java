package com.qualiapproche.planification.pilotage.parametrage;

/**
 * Les codes des valeurs système que le programme lit : statuts et niveaux d'alerte. Leur libellé,
 * leur couleur et leurs points appartiennent à la direction ; leur code, au calcul.
 */
public final class CodesPilotage {

    public static final String ATTEINT = "ATTEINT";
    public static final String VIGILANCE = "VIGILANCE";
    public static final String NON_ATTEINT = "NON_ATTEINT";
    public static final String NON_RENSEIGNE = "NON_RENSEIGNE";

    public static final String CRITIQUE = "CRITIQUE";
    public static final String ELEVE = "ELEVE";
    public static final String MOYEN = "MOYEN";
    public static final String INFO = "INFO";

    private CodesPilotage() {
    }
}
