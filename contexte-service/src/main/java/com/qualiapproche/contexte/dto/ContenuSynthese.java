package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * L'état des enjeux à présenter en revue de direction (ISO 9001 §9.3.2 b et c), tel qu'il est figé : tout
 * y est recopié en clair, et rien n'y renvoie au registre, qui continuera de changer (RG-ENJ-101).
 *
 * <p>Un enjeu confidentiel n'y figure que par sa référence : la synthèse circule.</p>
 */
public record ContenuSynthese(LocalDate du, LocalDate au, List<Ligne> nouveaux, List<Changement> changements, List<Ligne> archives,
                              List<Ligne> revuesEnRetard, Climat climat, List<Prioritaire> prioritaires, boolean risquesDisponibles,
                              Plans plans, String commentaire) {

    public ContenuSynthese commentee(String texte) {
        return new ContenuSynthese(du, au, nouveaux, changements, archives, revuesEnRetard, climat, prioritaires, risquesDisponibles,
                plans, texte);
    }

    /** @param detail le motif d'un archivage, ou {@code null} */
    public record Ligne(String reference, String intitule, String type, String pertinence, String priorite, LocalDate date, String detail) {
    }

    public record Changement(String reference, String intitule, String objet, String avant, String apres, LocalDate date) {
    }

    /** Absente si l'organisme n'a encore rien déclaré. */
    public record Climat(String reference, String decision, String justification, LocalDate dateDecision, LocalDate dateReexamen) {
    }

    public record Prioritaire(String reference, String intitule, String statut, String responsable, List<String> elementsLies) {
    }

    public record Plans(long actions, long soldees, long enRetard, BigDecimal budgetEstime, BigDecimal budgetConsomme,
                        List<Efficacite> evaluations) {
    }

    @Schema(name = "EfficaciteDeSynthese")
    public record Efficacite(String reference, String resultat, String constat, LocalDate date) {
    }
}
