package com.qualiapproche.planification.lien;

import com.qualiapproche.planification.risque.SourceIdentification;
import com.qualiapproche.planification.surveillance.TypeElementRO;

public record PreremplissageContexteDto(
        TypeElementRO elementType,
        TypeContexte typeContexte,
        String idExterne,
        String libelleContexte,
        NatureLienContexte nature,
        String justification,
        SourceIdentification sourceRisque) {
}
