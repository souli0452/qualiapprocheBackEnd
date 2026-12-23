package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/**
 * Les quatre options de traitement d'un risque (réponse n° 15).
 *
 * <p>Réduire la probabilité ou la gravité n'est pas une option mais le levier de chaque action ;
 * supprimer la source relève d'éviter ou de réduire ; prendre un risque pour saisir une
 * opportunité passe par une opportunité liée.</p>
 */
public enum OptionTraitement implements Libelle {
    EVITER("Éviter"),
    REDUIRE("Réduire"),
    PARTAGER("Partager"),
    ACCEPTER("Accepter");

    private final String libelle;

    OptionTraitement(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
