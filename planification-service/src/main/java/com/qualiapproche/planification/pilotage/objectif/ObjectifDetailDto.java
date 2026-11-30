package com.qualiapproche.planification.pilotage.objectif;

import com.qualiapproche.planification.pilotage.indicateur.IndicateurDto;

import java.util.List;

/** La fiche objectif : l'objectif et les indicateurs qui le mesurent. */
public record ObjectifDetailDto(ObjectifDto objectif, List<IndicateurDto> indicateurs) {
}
