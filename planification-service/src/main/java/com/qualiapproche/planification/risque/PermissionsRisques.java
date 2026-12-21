package com.qualiapproche.planification.risque;

/**
 * Les permissions du module Risques et opportunités (dictionnaire de user-service, module « Risques »).
 *
 * <p>Les dix codes sont ceux arrêtés par les réponses de l'auteur, avec leur orthographe exacte.</p>
 */
public final class PermissionsRisques {

    /** RSK_READ : consulter le registre. */
    public static final String LECTURE = "RSK_READ";

    /** RSK_SUBMIT : déclarer un risque et compléter sa fiche. */
    public static final String SOUMISSION = "RSK_SUBMIT";

    /** RSK_ASSESS : coter un risque (brute, actuelle, cible). */
    public static final String COTATION = "RSK_ASSESS";

    /** RSK_TREAT : traiter un risque. */
    public static final String TRAITEMENT = "RSK_TREAT";

    /** RSK_VALIDATE : valider la cotation et le traitement proposé. */
    public static final String VALIDATION = "RSK_VALIDATE";

    /** RSK_ACCEPT : accepter un risque Faible ou Modéré. */
    public static final String ACCEPTATION = "RSK_ACCEPT";

    /** RSK_ACCEPT_HIGH : accepter un risque Élevé ou Critique (arbitrage direction). */
    public static final String ACCEPTATION_ELEVE = "RSK_ACCEPT_HIGH";

    /** RSK_MANAGE : gérer le registre (le gestionnaire des risques). */
    public static final String GESTION = "RSK_MANAGE";

    /** RSK_REPORT : éditer les rapports. */
    public static final String RAPPORT = "RSK_REPORT";

    /** RSK_CONFIG : paramétrer le module. */
    public static final String PARAMETRAGE = "RSK_CONFIG";

    private PermissionsRisques() {
    }
}
