package com.qualiapproche.contexte.dto;

import java.math.BigDecimal;

/** Le point de suivi du responsable d'une action. */
public record SuiviActionSaisie(Integer avancement, BigDecimal budgetConsomme) {
}
