package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.util.UUID;

public record LienContexteDto(
        UUID id,
        TypeElementRO elementType,
        UUID elementId,
        TypeContexte typeContexte,
        String idExterne,
        String libelle,
        ImportanceContexte importance,
        Boolean satisfaite,
        NatureLienContexte nature,
        String justification,
        boolean obsolete,
        String motifObsolescence) {
}
