package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.TypeMethode;

import java.math.BigDecimal;

public record ReglagesSaisie(TypeMethode methodeDefaut, Integer frequenceHaute, Integer frequenceMoyenne,
                             Integer frequenceBasse, Integer frequenceNonPertinent, Boolean arbitrageHaute,
                             Boolean arbitrageConfidentiel, Boolean arbitrageClimat, BigDecimal seuilBudgetArbitrage) {
}
