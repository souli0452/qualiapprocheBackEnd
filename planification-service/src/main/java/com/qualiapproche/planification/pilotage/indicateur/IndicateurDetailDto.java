package com.qualiapproche.planification.pilotage.indicateur;

import java.util.List;

/** La fiche indicateur : ses paramètres et ses périodes de mesure. */
public record IndicateurDetailDto(IndicateurDto indicateur, List<PeriodeMesureDto> periodes) {
}
