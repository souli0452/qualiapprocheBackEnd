package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Dimension;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;

import java.util.List;

/** Une case de la grille et ses facteurs ; le type est celui proposé aux enjeux qu'on en tire. */
public record CaseDto(Dimension dimension, String libelle, TypeEnjeu typePropose, List<FacteurDto> facteurs) {
}
