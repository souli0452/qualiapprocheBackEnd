package com.qualiapproche.planification.dto;

import com.qualiapproche.common.enumeration.TypeRemontee;

public record RequalificationSaisie(
        TypeRemontee typeRetenu,
        String motif,
        RisqueSaisie risque,
        OpportuniteRemonteeSaisie opportunite) {
}
