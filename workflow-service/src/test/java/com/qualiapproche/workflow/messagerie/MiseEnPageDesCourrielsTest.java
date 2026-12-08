package com.qualiapproche.workflow.messagerie;

import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Le gabarit maître, rendu à partir des scénarios du kit de design. */
class MiseEnPageDesCourrielsTest {

    private final MiseEnPageDesCourriels miseEnPage = new MiseEnPageDesCourriels();

    private static EmailTemplatePayload.EmailTemplatePayloadBuilder alertePilotage() {
        return EmailTemplatePayload.builder()
                .tone(EmailTone.DANGER)
                .module("Pilotage")
                .kicker("Alerte critique")
                .code("AL-06")
                .title("Un audit du processus est en retard")
                .preheader("Audit QS-2026-012 en retard de 1 jour")
                .recipientName("Joe Dav")
                .paragraphs(List.of("Le dispositif de pilotage a détecté une situation nécessitant votre attention."))
                .highlight(EmailHighlight.callout("Détail de l'alerte", "Audit QS-2026-012 en retard de 1 jour.",
                        "Détecté lors du contrôle automatique du 05/12/2026."))
                .metadata(List.of(new EmailMetaItem("Processus", "Gérer les Systèmes d'Information"),
                        new EmailMetaItem("Niveau", "Critique (AL-06)")))
                .recommendedAction("Ouvrir l'audit pour mettre à jour l'avancement.")
                .cta(new EmailCta("Ouvrir le tableau de bord du processus", "https://app.qualisira.test/pilotage"))
                .reason("Vous recevez ce message en tant que pilote du processus.");
    }

    @Test
    @DisplayName("Alerte critique : couleurs du ton DANGER, en-tête QualiSira, récapitulatif avant le bouton")
    void alerteCritique() {
        MiseEnPageDesCourriels.Rendu rendu = miseEnPage.rendre(alertePilotage().build());
        String html = rendu.html();

        assertThat(html).contains("QualiSira", "Pilotage", "Alerte critique", " · AL-06",
                "Un audit du processus est en retard", "Bonjour <span>Joe Dav</span>",
                "Détail de l&#39;alerte", "Gérer les Systèmes d&#39;Information", "Action proposée",
                "href=\"https://app.qualisira.test/pilotage\"",
                "Vous recevez ce message en tant que pilote du processus.");
        assertThat(html).contains("background-color:#dc2626").doesNotContain(" th:");
        assertThat(html.indexOf("Action proposée")).isLessThan(html.indexOf("Ouvrir le tableau de bord"));
        assertThat(rendu.avecLogo()).isTrue();
        assertThat(html).contains("cid:" + MiseEnPageDesCourriels.CID_LOGO);
    }

    @Test
    @DisplayName("Activation : secret en chasse fixe, lien de secours affiché, pas de récapitulatif vide")
    void activationDeCompte() {
        String html = miseEnPage.rendre(EmailTemplatePayload.builder()
                .tone(EmailTone.NEUTRAL)
                .module("Compte")
                .kicker("Création de compte")
                .title("Activez votre compte QualiSira")
                .highlight(EmailHighlight.secret("Mot de passe temporaire", "quXQ!OL6", "À usage unique."))
                .cta(new EmailCta("Activer mon compte", "https://app.qualisira.test/verify-email?token=abc"))
                .fallbackUrl("https://app.qualisira.test/verify-email?token=abc")
                .build()).html();

        assertThat(html).contains("quXQ!OL6", "monospace", "Si le bouton ne s'ouvre pas", "background-color:#0f294a");
        assertThat(html).doesNotContain("class=\"qs-meta-label\"");
    }

    @Test
    @DisplayName("Les saisies sont échappées, et un lien qui n'est pas web est retiré")
    void saisiesEchappeesEtLiensFiltres() {
        String html = miseEnPage.rendre(alertePilotage()
                .title("<script>alert(1)</script>")
                .cta(new EmailCta("Piège", "javascript:alert(1)"))
                .fallbackUrl("JAVASCRIPT:alert(2)")
                .build()).html();

        assertThat(html).doesNotContain("<script>alert(1)").contains("&lt;script&gt;");
        assertThat(html).doesNotContain("javascript:", "JAVASCRIPT:", "Piège");
    }

    @Test
    @DisplayName("La version texte reprend l'essentiel, lien compris")
    void versionTexte() {
        String texte = miseEnPage.rendre(alertePilotage().build()).texte();

        assertThat(texte).startsWith("ALERTE CRITIQUE · AL-06\nUn audit du processus est en retard\n")
                .contains("Bonjour Joe Dav,", "Détail de l'alerte : Audit QS-2026-012 en retard de 1 jour.",
                        "Processus : Gérer les Systèmes d'Information",
                        "Ouvrir le tableau de bord du processus : https://app.qualisira.test/pilotage",
                        "Message automatique émis par la plateforme QualiSira")
                .doesNotContain("<");
    }

    @Test
    @DisplayName("Le message de secours est échappé et garde le lien")
    void corpsDeSecours() {
        String html = MiseEnPageDesCourriels.corpsDeSecours(alertePilotage().title("<b>x</b>").build());

        assertThat(html).contains("&lt;b&gt;x&lt;/b&gt;", "href=\"https://app.qualisira.test/pilotage\"", "QualiSira");
    }

    @Test
    @DisplayName("La signature de l'organisation est reprise en pied de page, échappée ; réglages vides : aucune")
    void signatureDeLOrganisation() {
        com.qualiapproche.workflow.service.ReglagesOrganisation reglages =
                org.mockito.Mockito.mock(com.qualiapproche.workflow.service.ReglagesOrganisation.class);
        org.mockito.Mockito.when(reglages.valeurs()).thenReturn(java.util.Map.of(
                "ORGANISATION_NOM", "Agence <Qualité>", "CONTACT_TELEPHONE", "+226 25 00 00 00",
                "CONTACT_EMAIL", "qualite@exemple.bf"));

        MiseEnPageDesCourriels.Rendu rendu = new MiseEnPageDesCourriels(reglages).rendre(alertePilotage().build());

        assertThat(rendu.html()).contains("Agence &lt;Qualité&gt;", "+226 25 00 00 00  ·  qualite@exemple.bf");
        assertThat(rendu.texte()).contains("Agence <Qualité>\n+226 25 00 00 00  ·  qualite@exemple.bf\n");

        org.mockito.Mockito.when(reglages.valeurs()).thenReturn(java.util.Map.of());
        assertThat(new MiseEnPageDesCourriels(reglages).rendre(alertePilotage().build()).html())
                .doesNotContain("Signature de l'organisation, si renseignée -->\n              <div");
    }

    @Test
    @DisplayName("Réglages injoignables : le courriel part, sans signature")
    void reglagesInjoignables() {
        com.qualiapproche.workflow.service.ReglagesOrganisation reglages =
                org.mockito.Mockito.mock(com.qualiapproche.workflow.service.ReglagesOrganisation.class);
        org.mockito.Mockito.when(reglages.valeurs()).thenThrow(new IllegalStateException("503"));

        assertThat(new MiseEnPageDesCourriels(reglages).rendre(alertePilotage().build()).html())
                .contains("Un audit du processus est en retard");
    }

    @Test
    @DisplayName("Contenu minimal : titre seul, sans erreur de rendu")
    void contenuMinimal() {
        MiseEnPageDesCourriels.Rendu rendu = miseEnPage.rendre(EmailTemplatePayload.builder().title("Bonjour").build());

        assertThat(rendu.html()).contains("Bonjour", "background-color:#0084ca").doesNotContain("class=\"qs-meta-label\"");
    }
}
