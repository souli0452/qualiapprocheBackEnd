package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/**
 * Le statut métier d'un risque : la table unique des statuts (réponses de l'auteur, annexe A2).
 *
 * <p>Le statut est porté par la fiche ; l'étape courante l'est par l'instance du moteur de
 * circuits. {@code REOUVERT}, {@code ARCHIVE} et {@code ACCEPTE} ne sont pas des statuts : un
 * événement de l'historique, un indicateur, une option de traitement.</p>
 */
public enum StatutRisque implements Libelle {
    BROUILLON("Brouillon"),
    EN_ANALYSE("En analyse"),
    A_VALIDER("À valider"),
    EN_TRAITEMENT("En traitement"),
    EN_SUIVI("En suivi"),
    A_REEVALUER("À réévaluer"),
    A_CLOTURER("À clôturer"),
    SOUS_SURVEILLANCE("Sous surveillance"),
    CLOS("Clos"),
    REJETE("Rejeté");

    private final String libelle;

    StatutRisque(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Clos ou rejeté : la fiche ne se modifie plus, elle se lit. */
    public boolean termine() {
        return this == CLOS || this == REJETE;
    }
}
