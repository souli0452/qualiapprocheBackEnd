package com.qualiapproche.planification.surveillance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record IndicateurDto(
        UUID id,
        UUID risqueId,
        NatureIndicateur nature,
        String libelle,
        String unite,
        BigDecimal seuilAlerte,
        BigDecimal seuilCritique,
        SensSeuil sensSeuil,
        FrequenceMesure frequence,
        BigDecimal valeurBase,
        BigDecimal valeurCible,
        LocalDate prochaineMesureDue,
        boolean actif,
        BigDecimal derniereValeur,
        LocalDate derniereMesure,
        NiveauMesure dernierNiveau,
        BigDecimal jaugeActuelle) {

    public static IndicateurDto de(IndicateurSuivi indicateur, MesureIndicateur mesure) {
        return new IndicateurDto(indicateur.getId(), indicateur.getRisqueId(), indicateur.getNature(),
                indicateur.getLibelle(), indicateur.getUnite(), indicateur.getSeuilAlerte(),
                indicateur.getSeuilCritique(), indicateur.getSensSeuil(), indicateur.getFrequence(),
                indicateur.getValeurBase(), indicateur.getValeurCible(), indicateur.getProchaineMesureDue(),
                indicateur.isActif(), mesure == null ? null : mesure.getValeur(),
                mesure == null ? null : mesure.getDateMesure(), mesure == null ? null : mesure.getNiveau(),
                mesure == null ? null : indicateur.jauge(mesure.getValeur()));
    }
}
