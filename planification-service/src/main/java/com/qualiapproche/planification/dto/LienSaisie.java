package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.util.UUID;

public record LienSaisie(
        TypeElementRO elementType,
        UUID elementId,
        TypeContexte typeContexte,
        String idExterne,
        NatureLienContexte nature,
        String justification) {
}
