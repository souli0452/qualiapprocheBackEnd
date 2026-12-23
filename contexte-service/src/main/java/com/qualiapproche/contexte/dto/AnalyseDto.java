package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.MethodeAnalyse;
import com.qualiapproche.contexte.enumeration.StatutAnalyse;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AnalyseDto(UUID id, String reference, MethodeAnalyse methode, String titre, String perimetre, LocalDate dateAnalyse,
                         String participants, StatutAnalyse statut, String auteurNom, boolean modifiable, List<CaseDto> cases) {
}
