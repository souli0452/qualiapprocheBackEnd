package com.qualiapproche.amelioration.service;

import com.qualiapproche.amelioration.utils.ReglagesOrganisation;
import com.qualiapproche.common.utils.ClesReglages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
public class ParametreRemontee {
    private static final Set<String> VRAI = Set.of("true", "oui", "yes", "1");
    private static final Set<String> FAUX = Set.of("false", "non", "no", "0");

    private final ReglagesOrganisation reglages;

    /** Obligatoire par défaut : une clôture ne laisse pas la collecte sans réponse. */
    public boolean declarationObligatoire() {
        String valeur = reglages.valeur(ClesReglages.REMONTEE_NC_OBLIGATOIRE);
        if (valeur == null) {
            return true;
        }
        String normalisee = valeur.trim().toLowerCase(java.util.Locale.ROOT);
        if (VRAI.contains(normalisee)) {
            return true;
        }
        if (FAUX.contains(normalisee)) {
            return false;
        }
        return true;
    }
}
