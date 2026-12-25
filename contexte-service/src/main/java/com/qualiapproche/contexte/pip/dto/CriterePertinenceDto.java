package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.CriterePertinence;

import java.util.UUID;

public record CriterePertinenceDto(
        UUID id,
        String code,
        String libelle,
        String aide,
        int poids,
        boolean determinant,
        boolean actif,
        int ordre) {

    public static CriterePertinenceDto de(CriterePertinence c) {
        return new CriterePertinenceDto(
                c.getId(), c.getCode(), c.getLibelle(), c.getAide(),
                c.getPoids(), c.isDeterminant(), c.isActif(), c.getOrdre());
    }
}
