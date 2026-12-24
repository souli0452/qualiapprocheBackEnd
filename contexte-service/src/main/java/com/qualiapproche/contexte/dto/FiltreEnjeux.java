package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;

import java.util.List;
import java.util.UUID;

/** Les filtres du registre ; absents, ils ne filtrent pas, sauf les archivés, masqués par défaut (RG-ENJ-090). */
public record FiltreEnjeux(String texte, List<StatutEnjeu> statuts, TypeEnjeu type, UUID categorieId, SensInfluence sens,
                           Priorite priorite, UUID processusId, String responsableId, Boolean lieClimat,
                           Boolean revueEnRetard, boolean archives) {

    /** Tout ce qui porte sur ce type, cette catégorie, ce processus ; {@code null} ne restreint rien. */
    public static FiltreEnjeux portant(TypeEnjeu type, UUID categorieId, UUID processusId, boolean archives) {
        return new FiltreEnjeux(null, null, type, categorieId, null, null, processusId, null, null, null, archives);
    }
}
