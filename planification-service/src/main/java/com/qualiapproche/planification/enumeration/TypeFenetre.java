package com.qualiapproche.planification.enumeration;

/** La période de suivi du tableau de bord : mois, trimestre, semestre ou exercice. */
public enum TypeFenetre {
    MOIS(FrequenceMesure.MENSUELLE),
    TRIMESTRE(FrequenceMesure.TRIMESTRIELLE),
    SEMESTRE(FrequenceMesure.SEMESTRIELLE),
    EXERCICE(FrequenceMesure.ANNUELLE);

    private final FrequenceMesure decoupage;

    TypeFenetre(FrequenceMesure decoupage) {
        this.decoupage = decoupage;
    }

    public FrequenceMesure decoupage() {
        return decoupage;
    }
}
