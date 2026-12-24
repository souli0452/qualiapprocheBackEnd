package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.util.UUID;

/**
 * Un risque ou une opportunité, tel que le module des enjeux le montre.
 *
 * @param enjeuId et nature sont absents d'un élément lu seul
 */
public record LienPublie(UUID enjeuId, TypeElementRO type, UUID elementId, String reference, String intitule, String statut,
                         String niveau, boolean critique, boolean termine, String processus, NatureLienContexte nature) {

    public LienPublie vers(UUID enjeu, NatureLienContexte lien) {
        return new LienPublie(enjeu, type, elementId, reference, intitule, statut, niveau, critique, termine, processus, lien);
    }
}
