package com.qualiapproche.planification.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MesureSaisie(LocalDate dateMesure, BigDecimal valeur, String commentaire) {
}
