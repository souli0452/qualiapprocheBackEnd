package com.qualiapproche.planification.surveillance;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MesureSaisie(LocalDate dateMesure, BigDecimal valeur, String commentaire) {
}
