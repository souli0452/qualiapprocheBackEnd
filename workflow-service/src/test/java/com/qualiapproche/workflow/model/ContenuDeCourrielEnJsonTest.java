package com.qualiapproche.workflow.model;

import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Le contenu d'un modèle, rangé en JSON : aller-retour fidèle, et une colonne abîmée se lit comme absente. */
class ContenuDeCourrielEnJsonTest {

    private final ContenuDeCourrielEnJson convertisseur = new ContenuDeCourrielEnJson();

    @Test
    @DisplayName("Aller-retour fidèle")
    void allerRetour() {
        ContenuDeCourriel c = new ContenuDeCourriel(EmailTone.SUCCESS, "GED", "k", "t", List.of("p"),
                new ContenuDeCourriel.Encadre(EmailHighlight.Type.CALLOUT, "l", "{reference}", null),
                List.of(new ContenuDeCourriel.Ligne("a", "b")), "act", "bouton", "motif");

        assertThat(convertisseur.convertToEntityAttribute(convertisseur.convertToDatabaseColumn(c))).isEqualTo(c);
    }

    @Test
    @DisplayName("Vide ou illisible : absent, et le corps HTML servira")
    void illisible() {
        assertThat(convertisseur.convertToDatabaseColumn(null)).isNull();
        assertThat(convertisseur.convertToEntityAttribute(null)).isNull();
        assertThat(convertisseur.convertToEntityAttribute("{pas du json")).isNull();
        assertThat(convertisseur.convertToEntityAttribute("{\"titre\":\"t\",\"inconnu\":1}").titre()).isEqualTo("t");
    }
}
