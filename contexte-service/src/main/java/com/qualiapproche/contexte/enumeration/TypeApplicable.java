package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Ce qu'une catégorie classe : les enjeux internes, externes, ou les deux (RG-ENJ-012). */
public enum TypeApplicable implements Libelle {
    INTERNE("Interne"),
    EXTERNE("Externe"),
    LES_DEUX("Interne et externe");

    private final String libelle;

    TypeApplicable(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public boolean classe(TypeEnjeu type) {
        return this == LES_DEUX || name().equals(type.name());
    }

    /** Une sous-catégorie ne classe rien que sa catégorie ne classe déjà. */
    public boolean accueille(TypeApplicable enfant) {
        return this == LES_DEUX || this == enfant;
    }
}
