package com.qualiapproche.common.messagerie;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import jakarta.jms.TextMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Le dépôt d'un courriel à mettre en page dans le gabarit maître : ce qui part dans la file, et
 * ce que workflow-service en relit.
 */
class CourrielsTest {

    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<?> boite = mock(BoiteDEnvoi.class);
    private final Courriels courriels = new Courriels(boite);

    private static EmailTemplatePayload alerte() {
        return EmailTemplatePayload.builder()
                .tone(EmailTone.DANGER)
                .module("Pilotage")
                .kicker("Alerte critique")
                .code("AL-06")
                .title("Un audit du processus est en retard")
                .paragraphs(List.of("Le dispositif de pilotage a détecté une situation."))
                .highlight(EmailHighlight.callout("Détail de l'alerte", "Audit QS-2026-012 en retard de 1 jour.", null))
                .metadata(List.of(new EmailMetaItem("Processus", "Gérer les SI")))
                .cta(new EmailCta("Ouvrir le tableau de bord", "https://app.qualisira.test/pilotage"))
                .build();
    }

    private CourrielAEnvoyer depose(String type) {
        ArgumentCaptor<Object> contenu = ArgumentCaptor.forClass(Object.class);
        verify(boite).deposer(eq(AdressesMessagerie.COURRIELS), eq(type), contenu.capture());
        return (CourrielAEnvoyer) contenu.getValue();
    }

    @Test
    @DisplayName("Un contenu part sans corps rendu, avec la version du contrat")
    void contenuDepose() {
        courriels.envoyerGabarit(" joe@exemple.bf ", "  ", "Alerte AL-06", alerte(), "alerte-pilotage");

        CourrielAEnvoyer c = depose(AdressesMessagerie.TYPE_COURRIEL);
        assertThat(c.getDestinataire()).isEqualTo("joe@exemple.bf");
        assertThat(c.getCopie()).isNull();
        assertThat(c.getCorps()).isNull();
        assertThat(c.getContenu().title()).isEqualTo("Un audit du processus est en retard");
        assertThat(c.getVersionContenu()).isEqualTo(EmailTemplatePayload.VERSION);
    }

    @Test
    @DisplayName("Un contenu qui porte un secret part d'office en confidentiel")
    void secretConfidentiel() {
        EmailTemplatePayload compte = EmailTemplatePayload.builder()
                .tone(EmailTone.NEUTRAL)
                .title("Activez votre compte QualiSira")
                .highlight(EmailHighlight.secret("Mot de passe temporaire", "quXQ!OL6", null))
                .build();

        courriels.envoyerGabarit("joe@exemple.bf", null, "Activation", compte, "activation-compte");

        depose(AdressesMessagerie.TYPE_COURRIEL_CONFIDENTIEL);
    }

    @Test
    @DisplayName("Sans destinataire ou sans contenu, rien n'est déposé")
    void rienADeposer() {
        courriels.envoyerGabarit(" ", null, "s", alerte(), "o");
        courriels.envoyerGabarit("joe@exemple.bf", null, "s", null, "o");

        verify(boite, never()).deposer(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("Ton absent : INFO ; listes absentes ou trouées : vides, sans null")
    void valeursParDefaut() {
        EmailTemplatePayload c = EmailTemplatePayload.builder()
                .title("t").paragraphs(Arrays.asList("a", null)).build();

        assertThat(c.tone()).isEqualTo(EmailTone.INFO);
        assertThat(c.paragraphs()).containsExactly("a");
        assertThat(c.metadata()).isEmpty();
    }

    @Test
    @DisplayName("Le contenu traverse la file intact, et un champ inconnu d'une version plus récente est ignoré")
    void allerRetourJson() throws Exception {
        ObjectMapper json = new ObjectMapper();
        courriels.envoyerGabarit("joe@exemple.bf", null, "Alerte AL-06", alerte(), "alerte-pilotage");
        String texte = json.writeValueAsString(depose(AdressesMessagerie.TYPE_COURRIEL));
        texte = texte.replaceFirst("\\{", "{\"champFutur\":1,").replace("\"tone\":", "\"autreFutur\":true,\"tone\":");

        TextMessage message = mock(TextMessage.class);
        when(message.getStringProperty(AdressesMessagerie.PROPRIETE_TYPE)).thenReturn(AdressesMessagerie.TYPE_COURRIEL);
        when(message.getText()).thenReturn(texte);

        LecteurDeMessages lecteur = new LecteurDeMessages(new ConvertisseurDesMessages(json));
        assertThat(lecteur.lire(message, CourrielAEnvoyer.class)).hasValueSatisfying(c -> {
            assertThat(c.getContenu()).isEqualTo(alerte());
            assertThat(c.getContenu().highlight().type()).isEqualTo(EmailHighlight.Type.CALLOUT);
            assertThat(c.getVersionContenu()).isEqualTo(EmailTemplatePayload.VERSION);
        });
    }
}
