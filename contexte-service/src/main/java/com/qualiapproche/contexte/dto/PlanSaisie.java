package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.StrategieReponse;

import java.math.BigDecimal;
import java.time.LocalDate;

/** La saisie du plan de traitement ; elle le remplace en entier. */
public record PlanSaisie(StrategieReponse strategie, String justificationStrategie, String objectif, String critereEfficacite,
                         BigDecimal valeurCible, String unite, LocalDate dateEvaluationPrevue) {
}
