package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.PeriodeMesure;

import java.time.LocalDate;
import java.util.UUID;

/** Une période de mesure attendue, avec son échéance de saisie. */
public record PeriodeMesureDto(UUID id, String libelle, LocalDate dateDebut, LocalDate dateFin, LocalDate dateEcheance) {

    public static PeriodeMesureDto de(PeriodeMesure p) {
        return new PeriodeMesureDto(p.getId(), p.getLibelle(), p.getDateDebut(), p.getDateFin(), p.getDateEcheance());
    }
}
