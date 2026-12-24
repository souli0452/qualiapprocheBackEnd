package com.qualiapproche.contexte.utils;

/**
 * Les dix permissions du module Enjeux (dictionnaire de user-service, module « Enjeux »).
 *
 * <p>Elles ouvrent un écran ou un geste, jamais une étape : à une étape du circuit, le moteur
 * n'admet que son acteur (RG-ENJ-130).</p>
 */
public final class PermissionsEnjeux {

    /** Consulter le registre, les fiches et les analyses. */
    public static final String LECTURE = "ENJ_READ";
    /** Créer un enjeu ou une analyse, et soumettre. */
    public static final String SOUMISSION = "ENJ_SUBMIT";
    /** Évaluer la pertinence, quand l'étape est attribuée. */
    public static final String EVALUATION = "ENJ_ASSESS";
    /** Archiver, réaffecter, reprendre la fiche d'un autre. */
    public static final String GESTION = "ENJ_MANAGE";
    /** Voir et traiter les enjeux confidentiels. */
    public static final String CONFIDENTIEL = "ENJ_CONFIDENTIAL";
    /** Valider un enjeu, ou une revue. */
    public static final String VALIDATION = "ENJ_VALIDATE";
    /** Trancher pour la direction, et valider la déclaration sur le climat. */
    public static final String ARBITRAGE = "ENJ_ARBITRATE";
    /** Relever l'évolution d'un enjeu et en ouvrir la revue. */
    public static final String SUIVI = "ENJ_MONITOR";
    /** Exporter, et figer les synthèses de revue de direction. */
    public static final String RESTITUTION = "ENJ_REPORT";
    /** Régler catégories, critères, seuils et fréquences. */
    public static final String PARAMETRAGE = "ENJ_CONFIG";

    private PermissionsEnjeux() {
    }
}
