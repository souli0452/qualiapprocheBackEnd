package com.qualiapproche.planification.pilotage.export;

import java.util.EnumSet;
import java.util.Set;

/** Le contenu d'un export (liste « Contenu » de la fenêtre d'export) : les zones du tableau de bord qu'il reprend. */
public enum ModeleRapport {

    COMPLET("Tableau de bord complet", EnumSet.allOf(Zone.class)),
    SYNTHESE("Synthèse", EnumSet.of(Zone.Z1, Zone.Z2, Zone.Z3, Zone.Z4)),
    INDICATEURS("Indicateurs", EnumSet.of(Zone.Z1, Zone.Z5, Zone.Z6));

    /** Les zones du tableau de bord. */
    public enum Zone { Z1, Z2, Z3, Z4, Z5, Z6, Z7 }

    private final String libelle;
    private final Set<Zone> zones;

    ModeleRapport(String libelle, Set<Zone> zones) {
        this.libelle = libelle;
        this.zones = zones;
    }

    public String libelle() {
        return libelle;
    }

    public boolean contient(Zone zone) {
        return zones.contains(zone);
    }
}
