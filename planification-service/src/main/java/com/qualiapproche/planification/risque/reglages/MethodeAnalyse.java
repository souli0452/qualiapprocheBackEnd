package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.planification.risque.Libelle;

/**
 * Les méthodes d'analyse proposées à la cotation (UC-04), chacune à partir d'un niveau de
 * maturité. Probabilité × gravité est toujours active.
 */
public enum MethodeAnalyse implements Libelle {
    PROBABILITE_GRAVITE("Probabilité × gravité", 1, true),
    QUALITATIVE("Analyse qualitative (SWOT, PESTEL…)", 2, false),
    NOEUD_PAPILLON("Nœud papillon", 3, false),
    AMDEC("AMDEC", 4, false),
    FREQUENCE_IMPACT("Fréquence × impact", 4, false),
    VME("Valeur monétaire attendue", 5, false),
    MONTE_CARLO("Simulation de Monte-Carlo", 5, false);

    private final String libelle;
    private final int niveauMin;
    private final boolean verrouillee;

    MethodeAnalyse(String libelle, int niveauMin, boolean verrouillee) {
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
