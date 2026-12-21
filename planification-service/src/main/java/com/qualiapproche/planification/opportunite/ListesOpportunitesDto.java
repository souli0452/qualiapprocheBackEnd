package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.ValeurDto;

import java.util.List;

public record ListesOpportunitesDto(
        List<ValeurDto> statuts,
        List<ValeurDto> strategies,
        List<ValeurDto> priorites) {

    static ListesOpportunitesDto toutes() {
        return new ListesOpportunitesDto(ValeurDto.toutes(StatutOpportunite.values()),
                ValeurDto.toutes(StrategieOpportunite.values()), ValeurDto.toutes(PrioriteOpportunite.values()));
    }
}
