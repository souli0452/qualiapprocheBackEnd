package com.qualiapproche.planification.lien;

import com.qualiapproche.planification.surveillance.TypeElementRO;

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
