package com.qualiapproche.workflow.service;

import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Le contenu rédigé par un administrateur, rempli avec les variables d'un courriel d'étape. */
class RemplissageDuContenuTest {

    private static Map<String, String> variables() {
        Map<String, String> v = new HashMap<>();
        v.put("fullName", "Awa Traoré");
        v.put("numeroNc", "NFQT-001");
        v.put("auteur", "Issa Kaboré");
        v.put("observation", "Pièces manquantes.");
        v.put("link", "https://app/nc/1");
        return v;
    }

    private static ContenuDeCourriel contenu() {
        return new ContenuDeCourriel(EmailTone.WARNING, "Non-Conformité", "Dossier renvoyé",
                "La non-conformité[ {numeroNc}] vous est renvoyée",
                List.of("Renvoyée[ par {auteur}] pour correction.", "[{observation}]"),
                new ContenuDeCourriel.Encadre(EmailHighlight.Type.REFERENCE, "Référence", "{numeroNc}", null),
                List.of(new ContenuDeCourriel.Ligne("Motif invoqué", "{observation}")),
                null, "Corriger", "Vous recevez ce message en tant que déclarant.");
    }

    @Test
    @DisplayName("Toutes les variables présentes : textes remplis, passages facultatifs gardés sans crochets")
    void variablesPresentes() {
        EmailTemplatePayload c = RemplissageDuContenu.remplir(contenu(), variables());

        assertThat(c.tone()).isEqualTo(EmailTone.WARNING);
        assertThat(c.title()).isEqualTo("La non-conformité NFQT-001 vous est renvoyée");
        assertThat(c.paragraphs()).containsExactly("Renvoyée par Issa Kaboré pour correction.", "Pièces manquantes.");
        assertThat(c.recipientName()).isEqualTo("Awa Traoré");
        assertThat(c.code()).isEqualTo("NFQT-001");
        assertThat(c.highlight().value()).isEqualTo("NFQT-001");
        assertThat(c.metadata()).containsExactly(new EmailMetaItem("Motif invoqué", "Pièces manquantes."));
        assertThat(c.cta().label()).isEqualTo("Corriger");
        assertThat(c.cta().url()).isEqualTo("https://app/nc/1");
    }

    @Test
    @DisplayName("Variables vides : passages facultatifs retirés, paragraphe, ligne, encadré et bouton omis")
    void variablesVides() {
        EmailTemplatePayload c = RemplissageDuContenu.remplir(contenu(), Map.of("auteur", " "));

        assertThat(c.title()).isEqualTo("La non-conformité vous est renvoyée");
        assertThat(c.paragraphs()).containsExactly("Renvoyée pour correction.");
        assertThat(c.highlight()).isNull();
        assertThat(c.metadata()).isEmpty();
        assertThat(c.cta()).isNull();
        assertThat(c.recipientName()).isNull();
        assertThat(c.code()).isNull();
    }

    @Test
    @DisplayName("Une variable inconnue reste visible ; des crochets sans variable restent du texte ; « : » garde son espace")
    void casParticuliers() {
        assertThat(RemplissageDuContenu.texte("Dossier {numeroNC} [à revoir] : urgent", variables()))
                .isEqualTo("Dossier {numeroNC} [à revoir] : urgent");
    }

    @Test
    @DisplayName("Un retour à la ligne dans une valeur ne casse pas la phrase")
    void valeurSurUneLigne() {
        Map<String, String> v = variables();
        v.put("observation", "Ligne 1\r\n  Ligne 2");

        assertThat(RemplissageDuContenu.texte("Motif : {observation}", v)).isEqualTo("Motif : Ligne 1 Ligne 2");
    }

    @Test
    @DisplayName("Titre vide après remplissage : un titre générique, jamais un courriel sans titre")
    void titreVide() {
        ContenuDeCourriel c = new ContenuDeCourriel(null, null, null, "[{numeroNc}]", null, null, null, null, null, null);

        assertThat(RemplissageDuContenu.remplir(c, Map.of()).title()).isEqualTo("Notification QualiSira");
        assertThat(RemplissageDuContenu.remplir(c, Map.of()).tone()).isEqualTo(EmailTone.INFO);
    }
}
