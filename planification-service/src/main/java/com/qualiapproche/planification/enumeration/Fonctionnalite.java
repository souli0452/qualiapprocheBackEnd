package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/**
 * Les fonctionnalités du module, chacune proposée à partir d'un niveau de maturité (UC-02). Le
 * niveau en active d'office celles qui lui sont inférieures ou égales ; l'administrateur peut
 * ensuite les basculer une à une. Le registre et la cartographie ne se désactivent pas.
 */
public enum Fonctionnalite implements Libelle {
    REGISTRE("Registre des risques", 1, true),
    CARTOGRAPHIE("Cartographie", 1, true),
    TABLEAU_DE_BORD("Tableau de bord", 1, false),
    RAPPORTS("Rapports et exports", 1, false),
    VALIDATIONS("Circuit de validation", 2, false),
    PLAN_TRAITEMENT("Plan de traitement", 2, false),
    OPPORTUNITES("Opportunités", 2, false),
    CONTEXTE("Contexte : enjeux et parties intéressées", 2, false),
    REMONTEES_NC("Remontées des non-conformités", 2, false),
    SURVEILLANCE("Surveillance et revues", 3, false),
    MOYENS_MAITRISE("Moyens de maîtrise", 3, false),
    PERIMETRE("Périmètres d'analyse", 3, false),
    APPETENCE("Appétence et arbitrage de la direction", 3, false),
    KRI("Indicateurs clés de risque", 4, false),
    COTATION_MAITRISE("Coefficients de maîtrise", 4, false),
    ANALYSE_QUANTITATIVE("Analyses quantitatives (VME, Monte-Carlo, coûts-bénéfices)", 5, false);

    private final String libelle;
    private final int niveauMin;
    private final boolean verrouillee;

    Fonctionnalite(String libelle, int niveauMin, boolean verrouillee) {
        this.libelle = libelle;
        this.niveauMin = niveauMin;
        this.verrouillee = verrouillee;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public int niveauMin() {
        return niveauMin;
    }

    public boolean verrouillee() {
        return verrouillee;
    }
}
