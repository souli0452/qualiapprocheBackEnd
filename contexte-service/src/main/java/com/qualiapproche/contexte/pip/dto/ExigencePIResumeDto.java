package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.enumeration.PrioriteExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.TypeExigence;

import java.time.LocalDate;
import java.util.UUID;

public record ExigencePIResumeDto(
        UUID id,
        String reference,
        String libelle,
        TypeExigence type,
        StatutExigence statut,
        PrioriteExigence priorite,
        LocalDate dateEcheance) {

    public static ExigencePIResumeDto de(ExigencePI e) {
        return new ExigencePIResumeDto(
                e.getId(), e.getReference(), e.getLibelle(), e.getType(),
                e.getStatut(), e.getPriorite(), e.getDateEcheance());
    }
}
