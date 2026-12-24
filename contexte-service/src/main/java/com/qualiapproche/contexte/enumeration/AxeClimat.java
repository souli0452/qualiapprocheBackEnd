package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Les huit axes de l'examen du changement climatique (ISO 9001 §4.1). */
public enum AxeClimat implements Libelle {
    PHY_AIGU("Risques physiques aigus", "Inondations, vagues de chaleur, tempêtes, feux"),
    PHY_CHRO("Risques physiques chroniques", "Hausse des températures, raréfaction de l'eau, désertification"),
    TR_REG("Transition – réglementation", "Obligations de reporting, normes énergétiques, taxe carbone"),
    TR_MARCHE("Transition – marché et clients", "Exigences clients bas carbone, critères d'achats publics"),
    TR_TECH("Transition – technologie", "Substitution d'équipements, énergies renouvelables"),
    TR_REPUT("Transition – réputation", "Image, attentes de la société civile"),
    PI("Attentes des parties intéressées", "Demandes des clients, de l'État, des riverains ou des financeurs sur le climat"),
    CHAINE("Chaîne d'approvisionnement", "Ruptures, transport, matières premières");

    private final String libelle;
    private final String exemples;

    AxeClimat(String libelle, String exemples) {
        this.libelle = libelle;
        this.exemples = exemples;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public String exemples() {
        return exemples;
    }
}
