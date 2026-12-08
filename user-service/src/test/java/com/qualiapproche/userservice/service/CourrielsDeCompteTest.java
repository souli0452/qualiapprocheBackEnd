package com.qualiapproche.userservice.service;

import com.qualiapproche.common.config.ThymeleafConfig;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.userservice.service.impl.SendMailServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.thymeleaf.TemplateEngine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Courriels de compte : vérification, réinitialisation, mot de passe temporaire.
 *
 * <p>Ils sont déposés en contenu, toujours en confidentiel : ils portent un mot de passe ou un lien
 * à jeton, qui ne doit pas rester dans la boîte d'envoi. Leur mise en page dans le gabarit maître,
 * l'expéditeur et la remise au serveur relèvent de workflow-service, qui les teste de son côté.</p>
 */
class CourrielsDeCompteTest {

    private Courriels courriels;
    private SendMailServiceImpl service;

    @BeforeEach
    void setUp() {
        courriels = mock(Courriels.class);
        TemplateEngine moteur = ThymeleafConfig.getTemplateEngine();
        service = new SendMailServiceImpl(moteur, courriels);
    }

    /** Le contenu d'un courriel confidentiel déposé pour ce destinataire et cet objet. */
    private EmailTemplatePayload contenuConfidentiel(String destinataire, String sujet) {
        ArgumentCaptor<EmailTemplatePayload> contenu = ArgumentCaptor.forClass(EmailTemplatePayload.class);
        verify(courriels).envoyerGabaritConfidentiel(eq(destinataire), eq(sujet), contenu.capture(), anyString());
        return contenu.getValue();
    }

    /** Le corps déposé pour ce destinataire et cet objet. */
    private String corpsDepose(String destinataire, String sujet) {
        ArgumentCaptor<String> corps = ArgumentCaptor.forClass(String.class);
        verify(courriels).envoyer(eq(destinataire), isNull(), eq(sujet), corps.capture(), anyString());
        return corps.getValue();
    }

    @Test
    @DisplayName("La vérification de compte porte le mot de passe temporaire et le lien, en confidentiel")
    void verificationDeCompte() {
        service.sendVerificationEmail("claire@exemple.fr", "Claire", "Martin",
                "MotDePasse1!", "https://qualisira.com/verifier?jeton=abc");

        EmailTemplatePayload contenu = contenuConfidentiel("claire@exemple.fr", "Vérification de votre compte");
        assertThat(contenu.recipientName()).isEqualTo("Claire Martin");
        assertThat(contenu.highlight().type()).isEqualTo(EmailHighlight.Type.SECRET);
        assertThat(contenu.highlight().value()).isEqualTo("MotDePasse1!");
        assertThat(contenu.cta().url()).isEqualTo("https://qualisira.com/verifier?jeton=abc");
        assertThat(contenu.fallbackUrl()).isEqualTo("https://qualisira.com/verifier?jeton=abc");
    }

    @Test
    @DisplayName("La demande de réinitialisation porte son lien")
    void reinitialisation() {
        service.sendReinitializePasswordEmail("claire@exemple.fr", "https://qualisira.com/reinitialiser?jeton=xyz");

        assertThat(contenuConfidentiel("claire@exemple.fr", "Réinitialisation de votre mot de passe").cta().url())
                .isEqualTo("https://qualisira.com/reinitialiser?jeton=xyz");
    }

    @Test
    @DisplayName("Le mot de passe temporaire et le lien de connexion figurent dans le courriel")
    void motDePasseTemporaire() {
        service.sendResetPasswordEmail("claire@exemple.fr", "Provisoire9!", "https://qualisira.com/connexion");

        EmailTemplatePayload contenu = contenuConfidentiel("claire@exemple.fr", "Votre nouveau mot de passe temporaire");
        assertThat(contenu.highlight().value()).isEqualTo("Provisoire9!");
        assertThat(contenu.cta().url()).isEqualTo("https://qualisira.com/connexion");
    }

    @Test
    @DisplayName("Un message HTML part tel quel ; un texte brut est échappé, ses lignes préservées")
    void courrielLibre() {
        service.sendMail("claire@exemple.fr", "Information", "<p>Bonjour</p>", true);
        assertThat(corpsDepose("claire@exemple.fr", "Information")).isEqualTo("<p>Bonjour</p>");

        Courriels autres = mock(Courriels.class);
        new SendMailServiceImpl(ThymeleafConfig.getTemplateEngine(), autres)
                .sendMail("claire@exemple.fr", "Texte", "a < b\nligne 2", false);
        verify(autres).envoyer(eq("claire@exemple.fr"), isNull(), eq("Texte"), eq("a &lt; b<br>ligne 2"), anyString());
    }
}
