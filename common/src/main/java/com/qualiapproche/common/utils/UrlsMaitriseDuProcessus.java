package com.qualiapproche.common.utils;

/**
 * Les lectures « par processus » que le pilotage (zone Actions et maîtrise, alertes AL-04 à AL-08)
 * fait dans les modules voisins. Chaque module sert les siennes sous ce même préfixe ; le client
 * du pilotage reprend ces constantes, pour qu'un chemin ne diverge pas d'un côté.
 */
public final class UrlsMaitriseDuProcessus {

    public static final String RACINE = "/api/v1/maitrise-du-processus/{structureId}";

    /** amelioration-service. */
    public static final String NON_CONFORMITES = RACINE + "/non-conformites";
    /** amelioration-service. */
    public static final String PLANS_ACTION = RACINE + "/plans-action";
    /** evaluation-service. */
    public static final String AUDITS = RACINE + "/audits";
    /** support-service. */
    public static final String DEMANDES_DOCUMENT = RACINE + "/demandes-document";

    private UrlsMaitriseDuProcessus() {
    }
}
