package com.qualiapproche.planification.lien;

import com.qualiapproche.planification.surveillance.TypeElementRO;

import java.util.UUID;

public record LienSaisie(
        TypeElementRO elementType,
        UUID elementId,
        TypeContexte typeContexte,
        String idExterne,
        NatureLienContexte nature,
        String justification) {
}
