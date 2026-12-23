package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.IndicateurSuivi;
import com.qualiapproche.planification.entities.MesureIndicateur;
import com.qualiapproche.planification.enumeration.FrequenceSuivi;
import com.qualiapproche.planification.enumeration.NatureIndicateur;
import com.qualiapproche.planification.enumeration.NiveauMesure;
import com.qualiapproche.planification.enumeration.SensSeuil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record IndicateurSuiviDto(
        UUID id,
        UUID risqueId,
        NatureIndicateur nature,
        String libelle,
        String unite,
        BigDecimal seuilAlerte,
        BigDecimal seuilCritique,
        SensSeuil sensSeuil,
        FrequenceSuivi frequence,
        BigDecimal valeurBase,
        BigDecimal valeurCible,
        LocalDate prochaineMesureDue,
        boolean actif,
        BigDecimal derniereValeur,
        LocalDate derniereMesure,
        NiveauMesure dernierNiveau,
        BigDecimal jaugeActuelle) {

    public static IndicateurSuiviDto de(IndicateurSuivi indicateur, MesureIndicateur mesure) {
        return new IndicateurSuiviDto(indicateur.getId(), indicateur.getRisqueId(), indicateur.getNature(),
                indicateur.getLibelle(), indicateur.getUnite(), indicateur.getSeuilAlerte(),
                indicateur.getSeuilCritique(), indicateur.getSensSeuil(), indicateur.getFrequence(),
                indicateur.getValeurBase(), indicateur.getValeurCible(), indicateur.getProchaineMesureDue(),
                indicateur.isActif(), mesure == null ? null : mesure.getValeur(),
                mesure == null ? null : mesure.getDateMesure(), mesure == null ? null : mesure.getNiveau(),
                mesure == null ? null : indicateur.jauge(mesure.getValeur()));
    }
}
