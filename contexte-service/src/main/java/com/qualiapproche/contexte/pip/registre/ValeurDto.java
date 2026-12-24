package com.qualiapproche.contexte.pip.registre;

public record ValeurDto(String code, String libelle) {
    public static ValeurDto de(Libelle e) {
        return new ValeurDto(((Enum<?>) e).name(), e.libelle());
    }
}
