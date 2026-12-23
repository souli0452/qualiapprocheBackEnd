package com.qualiapproche.workflow.model;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.LinkedHashMap;
import java.util.Map;

/** Des valeurs nommées, gardées en JSON dans une colonne de texte : on ne les interroge jamais une à une. */
@Converter
public class ValeursEnJson implements AttributeConverter<Map<String, String>, String> {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public String convertToDatabaseColumn(Map<String, String> valeurs) {
        try {
            return JSON.writeValueAsString(valeurs == null ? Map.of() : valeurs);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Valeurs du dossier impossibles à écrire.", e);
        }
    }

    @Override
    public Map<String, String> convertToEntityAttribute(String colonne) {
        if (colonne == null || colonne.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return JSON.readValue(colonne, new TypeReference<LinkedHashMap<String, String>>() { });
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Valeurs du dossier illisibles.", e);
        }
    }
}
