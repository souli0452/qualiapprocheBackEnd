package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.IndicateurSuivi;
import com.qualiapproche.planification.entities.MesureIndicateur;
import com.qualiapproche.planification.enumeration.NiveauMesure;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record MesureDto(
        UUID id,
        UUID indicateurId,
        LocalDate dateMesure,
        BigDecimal valeur,
        String commentaire,
        NiveauMesure niveau,
        BigDecimal jauge) {

    public static MesureDto de(MesureIndicateur mesure, IndicateurSuivi indicateur) {
        return new MesureDto(mesure.getId(), mesure.getIndicateurId(), mesure.getDateMesure(), mesure.getValeur(),
                mesure.getCommentaire(), mesure.getNiveau(), indicateur.jauge(mesure.getValeur()));
    }
}
