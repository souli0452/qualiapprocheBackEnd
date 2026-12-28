package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum MotifNonTraitement implements Libelle {
    HORS_PERIMETRE("Hors périmètre"),
    NON_APPLICABLE("Non applicable"),
    ARBITRAGE_DIRECTION("Arbitrage de la direction"),
    COUT_DISPROPORTIONNE("Coût disproportionné"),
    RISQUE_ACCEPTABLE("Risque jugé acceptable"),
    AUTRE("Autre motif");

    private final String libelle;

    MotifNonTraitement(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
