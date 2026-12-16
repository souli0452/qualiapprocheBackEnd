package com.qualiapproche.planification.risque;

/**
 * Les permissions du module Risques et opportunités (dictionnaire de user-service, module « Risques »).
 *
 * <p>Les codes {@code RSK_*} des cas d'utilisation, écrits comme les autres permissions de la
 * plateforme : en minuscules, séparés par des tirets. {@code risque-read} existait déjà au
 * dictionnaire ; les autres entrent avec le module.</p>
 */
public final class PermissionsRisques {

    /** RSK_READ : consulter le registre. */
    public static final String LECTURE = "risque-read";

    /** RSK_SUBMIT : déclarer un risque et compléter sa fiche. */
    public static final String SOUMISSION = "risque-submit";

    /** RSK_ASSESS : coter un risque (brute, actuelle, cible). */
    public static final String COTATION = "risque-assess";

    /** RSK_TREAT : traiter un risque. */
    public static final String TRAITEMENT = "risque-treat";

    /** RSK_VALIDATE : valider la cotation et le traitement proposé. */
    public static final String VALIDATION = "risque-validate";

    /** RSK_ACCEPT : accepter un risque Faible ou Modéré. */
    public static final String ACCEPTATION = "risque-accept";

    /** RSK_ACCEPT_HIGH : accepter un risque Élevé ou Critique (arbitrage direction). */
    public static final String ACCEPTATION_ELEVE = "risque-accept-high";

    /** RSK_MANAGE : gérer le registre (le gestionnaire des risques). */
    public static final String GESTION = "risque-manage";

    /** RSK_REPORT : éditer les rapports. */
    public static final String RAPPORT = "risque-report";

    /** RSK_CONFIG : paramétrer le module. */
    public static final String PARAMETRAGE = "risque-config";

    private PermissionsRisques() {
    }
}
