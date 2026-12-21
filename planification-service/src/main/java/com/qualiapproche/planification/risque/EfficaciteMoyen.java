package com.qualiapproche.planification.risque;

/** L'efficacité jugée d'un moyen de maîtrise existant. */
public enum EfficaciteMoyen implements Libelle {
    NON_EVALUEE("Non évaluée"),
    INSUFFISANTE("Insuffisante"),
    PARTIELLE("Partielle"),
    EFFICACE("Efficace");

    private final String libelle;

    EfficaciteMoyen(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
