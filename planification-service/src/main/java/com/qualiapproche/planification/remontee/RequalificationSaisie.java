package com.qualiapproche.planification.remontee;

import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.planification.risque.RisqueSaisie;

public record RequalificationSaisie(
        TypeRemontee typeRetenu,
        String motif,
        RisqueSaisie risque,
        OpportuniteRemonteeSaisie opportunite) {
}
