package com.qualiapproche.planification.dto;

import java.util.List;

/** La fiche objectif : l'objectif et les indicateurs qui le mesurent. */
public record ObjectifDetailDto(ObjectifDto objectif, List<IndicateurDto> indicateurs) {
}
