package com.qualiapproche.planification.pilotage.tableaudebord;

import com.qualiapproche.planification.pilotage.calcul.Tendance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Le calcul d'une période validée d'un indicateur : les tuiles et la courbe de la fiche indicateur (UC-05). */
public record EvaluationDto(UUID periodeId, LocalDate debut, LocalDate fin, BigDecimal valeur, BigDecimal ecart,
                            BigDecimal tauxAtteinte, Tendance tendance, Boolean progression, StatutDto statut,
                            int periodesSousSeuil, int degradationsConsecutives) {
}
