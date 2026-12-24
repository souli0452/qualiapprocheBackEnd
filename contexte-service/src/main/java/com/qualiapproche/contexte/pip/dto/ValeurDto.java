package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.Libelle;

public record ValeurDto(String code, String libelle) {
    public static ValeurDto de(Libelle e) {
        return new ValeurDto(((Enum<?>) e).name(), e.libelle());
    }
}
