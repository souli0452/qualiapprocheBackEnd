package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;

public record PreremplissageContexteDto(
        TypeElementRO elementType,
        TypeContexte typeContexte,
        String idExterne,
        String libelleContexte,
        NatureLienContexte nature,
        String justification,
        SourceIdentification sourceRisque) {
}
