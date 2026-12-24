package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NatureDuLien;
import com.qualiapproche.contexte.enumeration.TypeElementLie;

import java.util.UUID;

/** De quoi pré-remplir l'assistant du module Risques ; rien n'est créé (RG-ENJ-072). */
public record PropositionRisqueDto(TypeElementLie type, String source, UUID enjeuId, String enjeuReference, String intitule,
                                   String description, UUID processusId, String processusLibelle, String categorie,
                                   NatureDuLien nature) {
}
