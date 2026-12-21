package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.planification.risque.Libelle;
import com.qualiapproche.planification.risque.reglages.Fonctionnalite;

/**
 * Les éditions du module (UC-19 à UC-21), chacune disponible quand sa fonctionnalité est active.
 */
public enum TypeRapport implements Libelle {
    REGISTRE_RISQUES("Registre des risques", Fonctionnalite.REGISTRE),
    REGISTRE_OPPORTUNITES("Registre des opportunités", Fonctionnalite.OPPORTUNITES),
    CARTOGRAPHIE("Cartographie des risques", Fonctionnalite.CARTOGRAPHIE),
    PLAN_TRAITEMENT("Plan de traitement des risques", Fonctionnalite.PLAN_TRAITEMENT),
    EVALUATION("Évaluation des risques et moyens de maîtrise", Fonctionnalite.REGISTRE),
    PAR_PROCESSUS("Risques par processus", Fonctionnalite.REGISTRE),
    REVUE_DIRECTION("Rapport pour la revue de direction", Fonctionnalite.RAPPORTS);

    private final String libelle;
    private final Fonctionnalite fonctionnalite;

    TypeRapport(String libelle, Fonctionnalite fonctionnalite) {
        this.libelle = libelle;
        this.fonctionnalite = fonctionnalite;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** La fonctionnalité qui doit être active pour éditer ce rapport. */
    public Fonctionnalite fonctionnalite() {
        return fonctionnalite;
    }
}
