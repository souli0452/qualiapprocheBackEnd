package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPertinence;

/** Un exemple sectoriel, à copier dans une déclaration puis à adapter. */
public record ExempleClimatDto(String secteur, NiveauPertinence decision, String justification, String processus,
                               String risquesEtOpportunites, String surveillance) {
}
