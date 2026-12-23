package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.MethodeAnalyse;

import java.time.LocalDate;

/** @param methode ne se choisit qu'à la création : changer de grille viderait ses cases. */
public record AnalyseSaisie(MethodeAnalyse methode, String titre, String perimetre, LocalDate dateAnalyse, String participants) {
}
