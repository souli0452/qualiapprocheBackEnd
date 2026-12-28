package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum SourceInformation implements Libelle {
    TEXTE_REGLEMENTAIRE("Texte réglementaire"),
    CONTRAT("Contrat"),
    NORME("Norme"),
    DIRECTIVE_INTERNE("Directive interne"),
    RETOUR_EXPERIENCE("Retour d'expérience"),
    AUTRE("Autre");

    private final String libelle;

    SourceInformation(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
