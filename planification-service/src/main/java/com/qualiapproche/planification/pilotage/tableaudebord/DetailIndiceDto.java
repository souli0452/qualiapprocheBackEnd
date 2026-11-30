package com.qualiapproche.planification.pilotage.tableaudebord;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Le panneau « Calcul de l'indice » (UC-03) : chaque indicateur, son poids, son statut, ses points. */
@Schema(description = "Détail du calcul de l'indice de performance.")
public record DetailIndiceDto(
        FenetreDto fenetre,
        BigDecimal indice,
        BigDecimal couverturePct,
        int couvertureMinimalePct,
        @Schema(example = "Indice = Σ(poids × points) / Σ poids, sur les indicateurs mesurés") String formule,
        List<Ligne> lignes) {

    /** Un indicateur attendu ; « exclu » s'il n'est pas renseigné : il ne compte pas dans le calcul. */
    public record Ligne(UUID indicateurId, String code, String intitule, int poids, StatutDto statut,
                        Integer points, boolean exclu) {
    }
}
