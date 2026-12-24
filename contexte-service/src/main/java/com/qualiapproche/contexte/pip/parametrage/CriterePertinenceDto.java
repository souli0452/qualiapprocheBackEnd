package com.qualiapproche.contexte.pip.parametrage;

import java.util.UUID;

public record CriterePertinenceDto(
        UUID id,
        String code,
        String libelle,
        String description,
        int poids,
        boolean actif,
        int ordre) {

    public static CriterePertinenceDto de(CriterePertinence c) {
        return new CriterePertinenceDto(
                c.getId(), c.getCode(), c.getLibelle(), c.getDescription(),
                c.getPoids(), c.isActif(), c.getOrdre());
    }
}
