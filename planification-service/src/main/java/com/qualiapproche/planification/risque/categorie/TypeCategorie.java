package com.qualiapproche.planification.risque.categorie;

import com.qualiapproche.planification.risque.Libelle;
import com.qualiapproche.planification.surveillance.TypeElementRO;

/** À quoi s'applique une catégorie : aux risques, aux opportunités, ou aux deux (diagramme de classes). */
public enum TypeCategorie implements Libelle {
    RISQUE("Risques"),
    OPPORTUNITE("Opportunités"),
    LES_DEUX("Risques et opportunités");

    private final String libelle;

    TypeCategorie(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** La catégorie peut-elle classer cet élément ? */
    public boolean pour(TypeElementRO element) {
        return this == LES_DEUX || element != null && name().equals(element.name());
    }

    /** Une sous-catégorie de type {@code enfant} peut-elle se ranger sous celle-ci ? */
    public boolean accueille(TypeCategorie enfant) {
        return this == LES_DEUX || this == enfant;
    }
}
