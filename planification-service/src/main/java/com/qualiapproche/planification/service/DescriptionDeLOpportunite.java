package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.Opportunite;

import java.util.LinkedHashMap;
import java.util.Map;

/** Ce que les courriels du circuit disent d'une opportunité, et les personnes qu'ils peuvent prévenir. */
final class DescriptionDeLOpportunite {

    private DescriptionDeLOpportunite() {
    }

    static Map<String, String> de(Opportunite o) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        valeurs.put("reference", o.getReference());
        valeurs.put("intitule", o.getIntitule());
        valeurs.put("processus", o.getProcessusLibelle());
        valeurs.put("categorie", o.getCategorie());
        valeurs.put("priorite", o.getPriorite() == null ? null : o.getPriorite().libelle());
        valeurs.put("beneficeAttendu", o.getBeneficeAttendu());
        valeurs.put("createur", o.getCurrentUserfullName());
        valeurs.put("porteur", o.getPorteurNom());
        valeurs.put("responsable", o.getResponsableNom());
        valeurs.put("declarantId", o.getCreatedById());
        valeurs.put("porteurId", o.getPorteurId());
        valeurs.put("responsableId", o.getResponsableId());
        valeurs.values().removeIf(v -> v == null || v.isBlank());
        return valeurs;
    }
}
