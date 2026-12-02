package com.qualiapproche.planification.pilotage.resultat;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** L'état d'un résultat de mesure ; seul VALIDE entre dans les calculs. */
public enum StatutResultat {
    BROUILLON,
    SOUMIS,
    /** Validé par le pilote d'un indicateur à double validation : attend la confirmation de l'autorité, ne compte pas encore. */
    A_CONFIRMER,
    VALIDE,
    REJETE,
    /** Validé, une demande de rectification en cours : sa valeur compte encore. */
    EN_RECTIFICATION,
    /** Remplacé par une rectification acceptée : conservé, hors des calculs. */
    RECTIFIE,
    /** Une demande de rectification refusée : conservée au dossier, hors des calculs. */
    RECTIFICATION_REFUSEE;

    /** Les états dont la valeur entre dans les calculs : seul un résultat validé compte. */
    public static final Set<StatutResultat> COMPTES = Collections.unmodifiableSet(EnumSet.of(VALIDE, EN_RECTIFICATION));

    /** Les états qui attendent une décision : du pilote, ou de l'autorité de validation. */
    public static final Set<StatutResultat> EN_ATTENTE = Collections.unmodifiableSet(EnumSet.of(SOUMIS, A_CONFIRMER));
}
