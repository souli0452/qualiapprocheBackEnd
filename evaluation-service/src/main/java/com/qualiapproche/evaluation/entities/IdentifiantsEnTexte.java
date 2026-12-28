package com.qualiapproche.evaluation.entities;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.List;

/** Une liste d'identifiants d'utilisateur dans une seule colonne, séparés par des virgules. */
@Converter
public class IdentifiantsEnTexte implements AttributeConverter<List<String>, String> {

    @Override
    public String convertToDatabaseColumn(List<String> ids) {
        return ids == null || ids.isEmpty() ? null : String.join(",", ids);
    }

    @Override
    public List<String> convertToEntityAttribute(String texte) {
        return texte == null || texte.isBlank() ? List.of() : Arrays.asList(texte.split(","));
    }
}
