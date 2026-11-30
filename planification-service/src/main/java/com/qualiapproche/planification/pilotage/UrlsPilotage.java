package com.qualiapproche.planification.pilotage;

/** Les chemins du pilotage des processus, sous {@code /planification-service} côté gateway. */
public final class UrlsPilotage {

    public static final String RACINE = "/api/v1/pilotage";
    public static final String PARAMETRAGE = RACINE + "/parametrage";

    public static final String TYPES_OBJECTIF = PARAMETRAGE + "/types-objectif";
    public static final String UNITES_MESURE = PARAMETRAGE + "/unites-mesure";
    public static final String NIVEAUX_QUALIFICATION = PARAMETRAGE + "/niveaux-qualification";
    public static final String NIVEAUX_ALERTE = PARAMETRAGE + "/niveaux-alerte";
    public static final String TYPES_ALERTE = PARAMETRAGE + "/types-alerte";

    public static final String EXERCICES = RACINE + "/exercices";
    public static final String REGLAGES = RACINE + "/reglages";
    public static final String PROCESSUS = RACINE + "/processus";
    public static final String HABILITATIONS = RACINE + "/habilitations";

    private UrlsPilotage() {
    }
}
