package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;

import java.util.UUID;

/** Un enjeu validé, tel que les autres modules le citent. */
public record EnjeuPublie(UUID id, String libelle, TypeEnjeu type, SensInfluence sens, Priorite priorite,
                          boolean pertinent, boolean archive) {

    /** Le libellé d'un enjeu confidentiel ne quitte pas le module : seule sa référence le désigne (RG-ENJ-095). */
    public static EnjeuPublie de(Enjeu e, Revue enCours) {
        PertinenceValidee validee = PertinenceValidee.de(e, enCours);
        return new EnjeuPublie(e.getId(), e.getReference() + " — " + (e.isConfidentiel() ? "enjeu confidentiel" : e.getIntitule()),
                e.getType(), e.getSens(), validee.priorite(), validee.niveau() == NiveauPertinence.PERTINENT, e.isArchive());
    }
}
