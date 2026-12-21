package com.qualiapproche.planification.opportunite;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Une mesure de l'indicateur à une date donnée. */
public record MesureBeneficeSaisie(LocalDate mesureLe, BigDecimal valeur, String commentaire) {
}
