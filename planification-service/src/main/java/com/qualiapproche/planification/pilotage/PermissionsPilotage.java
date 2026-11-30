package com.qualiapproche.planification.pilotage;

/**
 * Les permissions du pilotage des processus (dictionnaire de user-service, module « Pilotage »).
 *
 * <p>Ce que chacune ouvre se borne ensuite au processus : un pilote ou un copilote n'agit que sur
 * les processus où il est nommé (habilitations, UC-20), sauf portée {@code portee-toutes-structures}.</p>
 */
public final class PermissionsPilotage {

    /** Consulter : tableau de bord, objectifs, indicateurs, alertes. */
    public static final String LECTURE = "pilotage-read";

    /** Saisir les résultats et les soumettre à validation. */
    public static final String SAISIE = "pilotage-write";

    /** Définir objectifs et indicateurs, valider ou rejeter les résultats : le pilote. */
    public static final String VALIDATION = "pilotage-validate";

    /** Paramétrer le module : exercices, listes, règles de calcul et d'alerte. */
    public static final String PARAMETRAGE = "pilotage-config";

    /** Équivalents hérités, comme sur les autres écrans de configuration. */
    public static final String CONFIG_LECTURE = "CONFIG_READ";
    public static final String CONFIG_GESTION = "CONFIG_GLOBAL_MANAGE";

    private PermissionsPilotage() {
    }
}
