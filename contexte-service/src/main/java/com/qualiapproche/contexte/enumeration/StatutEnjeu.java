package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

import java.util.Arrays;
import java.util.Set;

/**
 * Le statut d'un enjeu : l'état de traitement publié par l'étape du circuit (RG-ENJ-040).
 *
 * <p>Le réexamen appartient au cycle prévu ; aucun circuit livré n'y conduit encore. L'archivage n'est pas un statut mais un attribut.</p>
 */
public enum StatutEnjeu implements Libelle {
    BROUILLON("Brouillon"),
    EN_EVALUATION("En évaluation"),
    A_VALIDER("À valider"),
    EN_TRAITEMENT("En traitement"),
    A_EVALUER_EFFICACITE("Efficacité à évaluer"),
    PERTINENT("Pertinent"),
    NON_PERTINENT("Non pertinent"),
    A_REEXAMINER("À réexaminer"),
    REJETE("Rejeté");

    /** Le registre validé, celui qu'on montre en audit et que les autres modules lisent (RG-ENJ-043). */
    public static final Set<StatutEnjeu> VALIDES = Set.of(PERTINENT, NON_PERTINENT);

    private final String libelle;

    StatutEnjeu(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Le circuit n'attend plus rien de personne. */
    public boolean termine() {
        return this == REJETE || VALIDES.contains(this);
    }

    /** Le statut que publie une étape, ou {@code null} si ce n'en est pas un. */
    public static StatutEnjeu lire(String etat) {
        return etat == null ? null : Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(etat.strip())).findFirst().orElse(null);
    }
}
