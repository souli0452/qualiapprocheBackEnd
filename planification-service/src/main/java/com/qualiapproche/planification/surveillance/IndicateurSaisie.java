package com.qualiapproche.planification.surveillance;

import java.math.BigDecimal;
import java.time.LocalDate;

public record IndicateurSaisie(
        NatureIndicateur nature,
        String libelle,
        String unite,
        BigDecimal seuilAlerte,
        BigDecimal seuilCritique,
        SensSeuil sensSeuil,
        FrequenceMesure frequence,
        BigDecimal valeurBase,
        BigDecimal valeurCible,
        LocalDate datePremiereMesure) {
}
