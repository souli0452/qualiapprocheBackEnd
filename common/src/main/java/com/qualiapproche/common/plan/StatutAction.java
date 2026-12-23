package com.qualiapproche.common.plan;

import java.util.Arrays;

/** Où en est une action de traitement : l'état publié par l'étape de son circuit, plus le brouillon et l'annulation. */
public enum StatutAction {
    /** Proposée dans la fiche : le traitement n'est pas encore validé. */
    BROUILLON("Brouillon"),
    A_REALISER("À réaliser"),
    /** Déclinée par son responsable : elle en attend un autre. */
    A_REAFFECTER("À réaffecter"),
    REALISATION_A_VERIFIER("Réalisation à vérifier"),
    EFFICACITE_A_MESURER("Efficacité à mesurer"),
    SOLDEE("Soldée"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutAction(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** Plus rien n'est attendu de personne. */
    public boolean terminee() {
        return this == SOLDEE || this == ANNULEE;
    }

    /** Confiée à quelqu'un et pas encore terminée. */
    public boolean enCours() {
        return this != BROUILLON && !terminee();
    }

    /** Le statut que publie une étape, ou {@code null} si ce n'en est pas un. */
    public static StatutAction lire(String etat) {
        return etat == null ? null : Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(etat.strip())).findFirst().orElse(null);
    }
}
