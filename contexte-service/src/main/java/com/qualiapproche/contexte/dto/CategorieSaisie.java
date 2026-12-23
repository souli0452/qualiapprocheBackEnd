package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.TypeApplicable;

import java.util.UUID;

public record CategorieSaisie(String code, String libelle, TypeApplicable typeApplicable, UUID parentId, Boolean actif,
                              Integer ordre) {
}
