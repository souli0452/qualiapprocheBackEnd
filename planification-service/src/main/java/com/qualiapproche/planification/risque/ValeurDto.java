package com.qualiapproche.planification.risque;

import java.util.Arrays;
import java.util.List;

/** Une valeur de liste, code et libellé. */
public record ValeurDto(String code, String libelle) {

    public static ValeurDto de(Libelle valeur) {
        return valeur == null ? null : new ValeurDto(valeur.name(), valeur.libelle());
    }

    public static List<ValeurDto> toutes(Libelle[] valeurs) {
        return Arrays.stream(valeurs).map(ValeurDto::de).toList();
    }
}
