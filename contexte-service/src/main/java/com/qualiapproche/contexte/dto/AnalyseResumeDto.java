package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Analyse;
import com.qualiapproche.contexte.enumeration.MethodeAnalyse;
import com.qualiapproche.contexte.enumeration.StatutAnalyse;

import java.time.LocalDate;
import java.util.UUID;

public record AnalyseResumeDto(UUID id, String reference, MethodeAnalyse methode, String titre, LocalDate dateAnalyse,
                               StatutAnalyse statut, String auteurNom) {

    public static AnalyseResumeDto de(Analyse a) {
        return new AnalyseResumeDto(a.getId(), a.getReference(), a.getMethode(), a.getTitre(), a.getDateAnalyse(),
                a.getStatut(), a.getCurrentUserfullName());
    }
}
