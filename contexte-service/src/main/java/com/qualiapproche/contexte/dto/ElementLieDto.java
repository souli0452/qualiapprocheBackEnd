package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NatureDuLien;
import com.qualiapproche.contexte.enumeration.TypeElementLie;

import java.util.UUID;

/** Un risque ou une opportunité, tel que le module Risques le décrit. */
public record ElementLieDto(TypeElementLie type, UUID id, String reference, String intitule, String statut, String niveau,
                            boolean critique, boolean termine, String processus, NatureDuLien nature, String natureLibelle) {
}
