package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Categorie;
import com.qualiapproche.contexte.enumeration.TypeApplicable;

import java.util.UUID;

public record CategorieDto(UUID id, String code, String libelle, TypeApplicable typeApplicable, UUID parentId,
                           boolean actif, int ordre) {

    public static CategorieDto de(Categorie c) {
        return c == null ? null : new CategorieDto(c.getId(), c.getCode(), c.getLibelle(), c.getTypeApplicable(),
                c.getParentId(), c.isActif(), c.getOrdre());
    }
}
