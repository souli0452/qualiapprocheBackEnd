package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.FrequenceMesure;
import com.qualiapproche.planification.enumeration.OrigineDonnee;
import com.qualiapproche.planification.enumeration.SensPerformance;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Un indicateur, tel que la zone Z5 et la fiche indicateur (onglet Paramètres) le lisent. */
@Schema(description = "Indicateur de performance d'un processus.")
public record IndicateurDto(
        UUID id,
        @Schema(example = "IND-GSI-01")
        String code,
        String intitule,
        String definition,
        String modeCalcul,
        String sourceDonnees,
        UUID objectifId,
        String objectifCode,
        UUID structureId,
        UUID uniteMesureId,
        String uniteSymbole,
        SensPerformance sens,
        FrequenceMesure frequence,
        int poids,
        OrigineDonnee origine,
        BigDecimal cible,
        BigDecimal seuilCritique,
        Integer delaiSaisieJours,
        boolean preuveObligatoire,
        String responsableMesureId,
        boolean actif,
        LocalDate dateActivation,
        LocalDate dateDesactivation,
        String motifDesactivation,
        boolean doubleValidation,
        String autoriteValidationId) {
}
