package com.qualiapproche.planification.surveillance;

import com.qualiapproche.common.enumeration.GraviteNotification;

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
