package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.TypeMethode;

import java.math.BigDecimal;
import java.util.List;

/** Tout ce qu'il faut à l'écran de paramétrage, et aux listes du formulaire d'un enjeu. */
public record ParametrageDto(TypeMethode methodeDefaut, int frequenceHaute, int frequenceMoyenne, int frequenceBasse,
                             int frequenceNonPertinent, boolean arbitrageHaute, boolean arbitrageConfidentiel,
                             boolean arbitrageClimat, BigDecimal seuilBudgetArbitrage, boolean recapitulatifQuotidien,
                             MethodeDto methodePonderee, List<CategorieDto> categories,
                             List<RepereDto> orientations, List<RepereDto> resultatsAttendus) {
}
