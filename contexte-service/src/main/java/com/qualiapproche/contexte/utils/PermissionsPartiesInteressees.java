package com.qualiapproche.contexte.utils;

/**
 * Les dix permissions du module Parties intéressées (dictionnaire de user-service), sur le modèle de
 * {@link PermissionsEnjeux}.
 *
 * <p>Elles ouvrent un écran ou un geste, jamais une étape : à une étape du circuit, le moteur
 * n'admet que son acteur.</p>
 */
public final class PermissionsPartiesInteressees {

    /** Consulter le registre, les fiches et ce qui s'y rattache. */
    public static final String LECTURE = "PI_READ";
    /** Créer une fiche ou une exigence, et soumettre. */
    public static final String SOUMISSION = "PI_SUBMIT";
    /** Évaluer la pertinence des fiches dont on répond. */
    public static final String EVALUATION = "PI_ASSESS";
    /** Archiver, réaffecter, reprendre la fiche d'un autre. */
    public static final String GESTION = "PI_MANAGE";
    /** Voir et traiter les fiches confidentielles. */
    public static final String CONFIDENTIEL = "PI_CONFIDENTIAL";
    /** Valider une qualification, et statuer sur une exigence. */
    public static final String VALIDATION = "PI_VALIDATE";
    /** Trancher pour la direction : conflits, exigences impératives qu'on écarte. */
    public static final String ARBITRAGE = "PI_ARBITRATE";
    /** Tenir les relevés d'écoute, les revues et les campagnes. */
    public static final String SUIVI = "PI_MONITOR";
    /** Établir les synthèses de revue de direction. */
    public static final String RESTITUTION = "PI_REPORT";
    /** Régler critères, poids, seuils et fréquences. */
    public static final String PARAMETRAGE = "PI_CONFIG";

    private PermissionsPartiesInteressees() {
    }
}
