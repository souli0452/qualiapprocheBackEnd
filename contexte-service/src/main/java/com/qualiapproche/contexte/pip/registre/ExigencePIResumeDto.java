package com.qualiapproche.contexte.pip.registre;

import java.time.LocalDate;
import java.util.UUID;

public record ExigencePIResumeDto(
        UUID id,
        String reference,
        String libelle,
        NatureExigence nature,
        StatutExigence statut,
        LocalDate dateEcheance) {

    public static ExigencePIResumeDto de(ExigencePI e) {
        return new ExigencePIResumeDto(
                e.getId(), e.getReference(), e.getLibelle(), e.getNature(), e.getStatut(), e.getDateEcheance());
    }
}
