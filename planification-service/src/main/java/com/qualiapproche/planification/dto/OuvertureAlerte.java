package com.qualiapproche.planification.dto;

import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.util.UUID;

public record OuvertureAlerte(
        UUID directionId,
        NatureAlerte nature,
        TypeElementRO elementType,
        UUID elementId,
        String source,
        String detail,
        String cleUnicite,
        GraviteNotification gravite) {
}
