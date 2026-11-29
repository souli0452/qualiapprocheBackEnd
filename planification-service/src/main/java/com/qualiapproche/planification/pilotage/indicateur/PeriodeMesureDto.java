package com.qualiapproche.planification.pilotage.indicateur;

import java.time.LocalDate;
import java.util.UUID;

/** Une période de mesure attendue, avec son échéance de saisie. */
public record PeriodeMesureDto(UUID id, String libelle, LocalDate dateDebut, LocalDate dateFin, LocalDate dateEcheance) {

    static PeriodeMesureDto de(PeriodeMesure p) {
        return new PeriodeMesureDto(p.getId(), p.getLibelle(), p.getDateDebut(), p.getDateFin(), p.getDateEcheance());
    }
}
