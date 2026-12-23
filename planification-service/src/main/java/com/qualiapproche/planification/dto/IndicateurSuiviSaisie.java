package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.FrequenceSuivi;
import com.qualiapproche.planification.enumeration.NatureIndicateur;
import com.qualiapproche.planification.enumeration.SensSeuil;

import java.math.BigDecimal;
import java.time.LocalDate;

public record IndicateurSuiviSaisie(
        NatureIndicateur nature,
        String libelle,
        String unite,
        BigDecimal seuilAlerte,
        BigDecimal seuilCritique,
        SensSeuil sensSeuil,
        FrequenceSuivi frequence,
        BigDecimal valeurBase,
        BigDecimal valeurCible,
        LocalDate datePremiereMesure) {
}
