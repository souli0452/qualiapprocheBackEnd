package com.qualiapproche.workflow.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Le contenu d'un modèle de courriel, rangé en JSON dans une colonne texte.
 *
 * <p>Un contenu illisible en base — colonne retouchée à la main — se lit comme absent : le modèle
 * part alors avec son corps HTML, plutôt que d'empêcher tout le circuit d'avancer.</p>
 */
@Converter
public class ContenuDeCourrielEnJson implements AttributeConverter<ContenuDeCourriel, String> {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public String convertToDatabaseColumn(ContenuDeCourriel contenu) {
        if (contenu == null) {
            return null;
        }
        try {
            return JSON.writeValueAsString(contenu);
        } catch (Exception e) {
            throw new IllegalArgumentException("Contenu de courriel impossible à enregistrer : " + e.getMessage(), e);
        }
    }

    @Override
    public ContenuDeCourriel convertToEntityAttribute(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, ContenuDeCourriel.class);
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(ContenuDeCourrielEnJson.class)
                    .error("Contenu de courriel illisible en base, le corps HTML servira : {}", e.getMessage());
            return null;
        }
    }
}
