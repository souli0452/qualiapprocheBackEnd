package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.PrioriteOpportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.enumeration.StrategieOpportunite;

import java.util.List;

public record ListesOpportunitesDto(
        List<ValeurDto> statuts,
        List<ValeurDto> strategies,
        List<ValeurDto> priorites) {

    public static ListesOpportunitesDto toutes() {
        return new ListesOpportunitesDto(ValeurDto.toutes(StatutOpportunite.values()),
                ValeurDto.toutes(StrategieOpportunite.values()), ValeurDto.toutes(PrioriteOpportunite.values()));
    }
}
