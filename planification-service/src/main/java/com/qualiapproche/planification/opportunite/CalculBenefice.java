package com.qualiapproche.planification.opportunite;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** La jauge de réalisation du bénéfice, exprimée de 0 à 100 %. */
public final class CalculBenefice {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private CalculBenefice() {
    }

    public static BigDecimal jauge(BigDecimal base, BigDecimal cible, BigDecimal actuel) {
        if (base == null || cible == null || actuel == null || cible.compareTo(base) == 0) {
            return null;
        }
        BigDecimal progression = actuel.subtract(base)
                .divide(cible.subtract(base), 8, RoundingMode.HALF_UP)
                .multiply(CENT);
        return progression.max(BigDecimal.ZERO).min(CENT).setScale(2, RoundingMode.HALF_UP);
    }
}
