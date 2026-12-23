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
    /** Régler catégories, critères, seuils et fréquences. */
    public static final String PARAMETRAGE = "ENJ_CONFIG";

    private PermissionsEnjeux() {
    }
}
